package com.example.retailflow.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "MetaGraphApiClient"

enum class MetaErrorKind {
    NONE,
    TOKEN_EXPIRED,
    PERMISSION_MISSING,
    INVALID_ASSET_ID,
    RATE_LIMITED,
    NETWORK_ERROR,
    API_ERROR,
    MISSING_CREDENTIALS
}

data class MetaApiResult(
    val ok: Boolean,
    val httpCode: Int = 0,
    val body: String = "",
    val errorKind: MetaErrorKind = MetaErrorKind.NONE,
    val errorCode: Int = 0,
    val errorMessage: String = "",
    val recommendation: String = ""
)

data class MetaDispatchResult(
    val sent: Boolean,
    val messageId: String = "",
    val detail: String,
    val errorKind: MetaErrorKind = MetaErrorKind.NONE,
    val recommendation: String = ""
)

object MetaGraphApiClient {

    /**
     * Classifies official Meta Graph API error codes into actionable categories
     * without ever logging or returning access tokens.
     */
    fun classifyError(httpCode: Int, rawErrorBody: String): Triple<MetaErrorKind, Int, Pair<String, String>> {
        val errObj = runCatching {
            Json.parseToJsonElement(rawErrorBody).jsonObject["error"]?.jsonObject
        }.getOrNull()
        val code = errObj?.get("code")?.jsonPrimitive?.intOrNull ?: 0
        val subcode = errObj?.get("error_subcode")?.jsonPrimitive?.intOrNull ?: 0
        val msg = errObj?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty()
            .ifBlank { "Meta Graph API returned HTTP $httpCode." }

        val kind = when {
            code == 190 || httpCode == 401 -> MetaErrorKind.TOKEN_EXPIRED
            code in listOf(10, 200, 294) || httpCode == 403 -> MetaErrorKind.PERMISSION_MISSING
            code in listOf(4, 17, 32, 613) || httpCode == 429 -> MetaErrorKind.RATE_LIMITED
            code in listOf(100, 803) || subcode == 33 -> MetaErrorKind.INVALID_ASSET_ID
            else -> MetaErrorKind.API_ERROR
        }

        val recommendation = when (kind) {
            MetaErrorKind.TOKEN_EXPIRED -> "Generate a new long-lived or System User token in Meta Business Settings and reconnect."
            MetaErrorKind.PERMISSION_MISSING -> "Grant the required messaging permission in Meta Developer Dashboard and re-authorize."
            MetaErrorKind.RATE_LIMITED -> "Meta API rate limit reached. Wait a few minutes before retrying."
            MetaErrorKind.INVALID_ASSET_ID -> "Verify the exact Phone Number ID, Instagram Account ID, or Facebook Page ID in Meta Dashboard."
            MetaErrorKind.API_ERROR -> "Inspect the Meta App status and retry the diagnostic test."
            else -> ""
        }

        return Triple(kind, code, msg to recommendation)
    }

    suspend fun getJson(
        graphVersion: String,
        path: String,
        accessToken: String
    ): MetaApiResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val version = graphVersion.trim().ifBlank { "v21.0" }
        val cleanPath = path.trimStart('/')
        if (cleanToken.isEmpty()) {
            return@withContext MetaApiResult(
                ok = false,
                errorKind = MetaErrorKind.MISSING_CREDENTIALS,
                errorMessage = "Access token is missing.",
                recommendation = "Enter a valid Meta access token in Social Accounts."
            )
        }
        val endpoint = "https://graph.facebook.com/$version/$cleanPath"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $cleanToken")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                MetaApiResult(ok = true, httpCode = code, body = text)
            } else {
                val (kind, errCode, msgRec) = classifyError(code, text)
                Log.w(TAG, "GET /$cleanPath failed with HTTP $code (code=$errCode, kind=$kind)")
                MetaApiResult(
                    ok = false,
                    httpCode = code,
                    errorKind = kind,
                    errorCode = errCode,
                    errorMessage = msgRec.first,
                    recommendation = msgRec.second
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Network error calling Meta Graph GET /$cleanPath", e)
            MetaApiResult(
                ok = false,
                errorKind = MetaErrorKind.NETWORK_ERROR,
                errorMessage = e.localizedMessage ?: "Network request failed.",
                recommendation = "Check internet connectivity and confirm graph.facebook.com is reachable."
            )
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Sends an outbound message using Authorization: Bearer header (never puts token in URL).
     */
    suspend fun sendMessageWithCredentials(
        channel: String,
        recipient: String,
        message: String,
        credentials: RetailerMetaCredentials
    ): MetaDispatchResult = withContext(Dispatchers.IO) {
        val cleanChannel = channel.lowercase()
        val cleanRecipient = recipient.trim()
        val version = credentials.graphVersion.trim().ifBlank { "v21.0" }

        val (senderId, token) = when (cleanChannel) {
            "whatsapp" -> credentials.whatsappPhoneNumberId.trim() to credentials.effectiveWhatsappToken()
            "instagram" -> credentials.instagramAccountId.trim() to credentials.effectiveInstagramToken()
            "facebook" -> credentials.facebookPageId.trim() to credentials.effectiveFacebookToken()
            else -> "" to ""
        }

        if (token.isEmpty() || senderId.isEmpty() || cleanRecipient.isEmpty()) {
            return@withContext MetaDispatchResult(
                sent = false,
                detail = "Missing $cleanChannel credentials or recipient.",
                errorKind = MetaErrorKind.MISSING_CREDENTIALS,
                recommendation = "Configure the $cleanChannel ID and access token in Social Accounts."
            )
        }

        val endpoint = "https://graph.facebook.com/$version/$senderId/messages"
        val payload = if (cleanChannel == "whatsapp") {
            JSONObject()
                .put("messaging_product", "whatsapp")
                .put("recipient_type", "individual")
                .put("to", cleanRecipient)
                .put("type", "text")
                .put("text", JSONObject().put("preview_url", false).put("body", message))
        } else {
            JSONObject()
                .put("messaging_type", "RESPONSE")
                .put("recipient", JSONObject().put("id", cleanRecipient))
                .put("message", JSONObject().put("text", message))
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val json = runCatching { JSONObject(text) }.getOrNull()
                val msgId = json?.optJSONArray("messages")?.optJSONObject(0)?.optString("id")
                    ?: json?.optString("message_id").orEmpty()
                MetaDispatchResult(
                    sent = true,
                    messageId = msgId,
                    detail = "Sent via Meta Graph API ($cleanChannel)."
                )
            } else {
                val (kind, errCode, msgRec) = classifyError(code, text)
                Log.w(TAG, "POST $cleanChannel message failed HTTP $code (code=$errCode, kind=$kind)")
                MetaDispatchResult(
                    sent = false,
                    detail = msgRec.first,
                    errorKind = kind,
                    recommendation = msgRec.second
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send $cleanChannel message via Meta Graph API", e)
            MetaDispatchResult(
                sent = false,
                detail = e.localizedMessage ?: "Meta Graph API request failed.",
                errorKind = MetaErrorKind.NETWORK_ERROR,
                recommendation = "Check internet connectivity and try again."
            )
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Backward-compatible helper used by AutoReplySettings callers.
     */
    suspend fun sendMessage(
        channel: String,
        recipient: String,
        message: String,
        settings: AutoReplySettings
    ): MetaDispatchResult {
        val creds = RetailerMetaCredentials(
            retailerId = "legacy",
            graphVersion = settings.metaGraphVersion,
            whatsappPhoneNumberId = settings.whatsappPhoneNumberId,
            instagramAccountId = settings.instagramPageId,
            facebookPageId = settings.facebookPageId,
            sharedAccessToken = settings.metaAccessToken
        )
        return sendMessageWithCredentials(channel, recipient, message, creds)
    }
}
