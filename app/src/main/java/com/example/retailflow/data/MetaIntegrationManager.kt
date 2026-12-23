package com.example.retailflow.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder

private val Context.metaHealthDataStore by preferencesDataStore(name = "retailflow_meta_health")

enum class ConnectionHealthStatus(val label: String) {
    CONNECTED("CONNECTED"),
    ACTION_REQUIRED("ACTION REQUIRED"),
    PERMISSION_MISSING("PERMISSION MISSING"),
    TOKEN_EXPIRED("TOKEN EXPIRED"),
    WEBHOOK_NOT_VERIFIED("WEBHOOK NOT VERIFIED"),
    MESSAGE_DELIVERY_FAILED("MESSAGE DELIVERY FAILED"),
    DISCONNECTED("DISCONNECTED")
}

data class DiagnosticCheckItem(
    val name: String,
    val passed: Boolean,
    val detail: String,
    val recommendation: String = ""
)

data class PlatformHealthSnapshot(
    val platform: String,
    val status: ConnectionHealthStatus = ConnectionHealthStatus.DISCONNECTED,
    val accountIdentity: String = "",
    val permissionsStatus: String = "Not checked",
    val tokenValidity: String = "Not checked",
    val webhookStatus: String = "Not verified",
    val lastCheckedAt: String = "",
    val lastIncomingAt: String = "",
    val lastOutgoingAt: String = "",
    val lastWebhookEventAt: String = "",
    val lastError: String = "",
    val checks: List<DiagnosticCheckItem> = emptyList()
)

object MetaIntegrationConstants {
    const val DEV_APP_URL = "https://ais-dev-ytxdaie5w47xdxa5umjg5e-147073829348.asia-southeast1.run.app"
    const val SHARED_APP_URL = "https://ais-pre-ytxdaie5w47xdxa5umjg5e-147073829348.asia-southeast1.run.app"

    val WHATSAPP_PERMISSIONS = listOf("whatsapp_business_messaging", "whatsapp_business_management")
    val INSTAGRAM_PERMISSIONS = listOf("instagram_basic", "instagram_manage_messages", "pages_show_list", "pages_manage_metadata")
    val FACEBOOK_PERMISSIONS = listOf("pages_messaging", "pages_show_list", "pages_manage_metadata", "pages_read_engagement")

    fun requiredPermissionsFor(platform: String): List<String> = when (platform.lowercase()) {
        "whatsapp" -> WHATSAPP_PERMISSIONS
        "instagram" -> INSTAGRAM_PERMISSIONS
        "facebook" -> FACEBOOK_PERMISSIONS
        else -> emptyList()
    }

    fun webhookPathFor(platform: String): String = when (platform.lowercase()) {
        "whatsapp" -> "/webhooks/whatsapp"
        "instagram" -> "/webhooks/instagram"
        "facebook" -> "/webhooks/facebook"
        else -> "/webhooks/meta"
    }
}

class MetaHealthStore(private val context: Context) {

    private fun keyFor(retailerId: String, platform: String) =
        stringPreferencesKey("health_${retailerId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_${platform.lowercase()}")

    private fun toJson(s: PlatformHealthSnapshot): String {
        val arr = JSONArray()
        s.checks.forEach { c ->
            arr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("passed", c.passed)
                    .put("detail", c.detail)
                    .put("recommendation", c.recommendation)
            )
        }
        return JSONObject()
            .put("platform", s.platform)
            .put("status", s.status.name)
            .put("accountIdentity", s.accountIdentity)
            .put("permissionsStatus", s.permissionsStatus)
            .put("tokenValidity", s.tokenValidity)
            .put("webhookStatus", s.webhookStatus)
            .put("lastCheckedAt", s.lastCheckedAt)
            .put("lastIncomingAt", s.lastIncomingAt)
            .put("lastOutgoingAt", s.lastOutgoingAt)
            .put("lastWebhookEventAt", s.lastWebhookEventAt)
            .put("lastError", s.lastError)
            .put("checks", arr)
            .toString()
    }

    private fun fromJson(platform: String, raw: String): PlatformHealthSnapshot {
        val o = JSONObject(raw)
        val checksArr = o.optJSONArray("checks") ?: JSONArray()
        val checks = (0 until checksArr.length()).mapNotNull { i ->
            checksArr.optJSONObject(i)?.let { c ->
                DiagnosticCheckItem(
                    name = c.optString("name"),
                    passed = c.optBoolean("passed"),
                    detail = c.optString("detail"),
                    recommendation = c.optString("recommendation")
                )
            }
        }
        val status = runCatching {
            ConnectionHealthStatus.valueOf(o.optString("status", ConnectionHealthStatus.DISCONNECTED.name))
        }.getOrDefault(ConnectionHealthStatus.DISCONNECTED)
        return PlatformHealthSnapshot(
            platform = platform,
            status = status,
            accountIdentity = o.optString("accountIdentity"),
            permissionsStatus = o.optString("permissionsStatus", "Not checked"),
            tokenValidity = o.optString("tokenValidity", "Not checked"),
            webhookStatus = o.optString("webhookStatus", "Not verified"),
            lastCheckedAt = o.optString("lastCheckedAt"),
            lastIncomingAt = o.optString("lastIncomingAt"),
            lastOutgoingAt = o.optString("lastOutgoingAt"),
            lastWebhookEventAt = o.optString("lastWebhookEventAt"),
            lastError = o.optString("lastError"),
            checks = checks
        )
    }

    fun observeAll(retailerId: String): Flow<Map<String, PlatformHealthSnapshot>> =
        context.metaHealthDataStore.data.map { prefs ->
            listOf("whatsapp", "instagram", "facebook").associateWith { plat ->
                val raw = prefs[keyFor(retailerId, plat)]
                if (raw == null) PlatformHealthSnapshot(plat)
                else runCatching { fromJson(plat, raw) }.getOrDefault(PlatformHealthSnapshot(plat))
            }
        }

    suspend fun get(retailerId: String, platform: String): PlatformHealthSnapshot =
        observeAll(retailerId).first()[platform.lowercase()] ?: PlatformHealthSnapshot(platform)

    suspend fun save(retailerId: String, snapshot: PlatformHealthSnapshot) {
        context.metaHealthDataStore.edit { prefs ->
            prefs[keyFor(retailerId, snapshot.platform)] = toJson(snapshot)
        }
    }

    suspend fun recordIncoming(retailerId: String, platform: String) {
        val current = get(retailerId, platform)
        val now = DateTimeUtils.nowIso()
        save(retailerId, current.copy(lastIncomingAt = now, lastWebhookEventAt = now))
    }

    suspend fun recordOutgoing(retailerId: String, platform: String, ok: Boolean, error: String = "") {
        val current = get(retailerId, platform)
        val now = DateTimeUtils.nowIso()
        save(
            retailerId,
            if (ok) current.copy(lastOutgoingAt = now, lastError = "")
            else current.copy(
                status = ConnectionHealthStatus.MESSAGE_DELIVERY_FAILED,
                lastError = error
            )
        )
    }

    suspend fun clearPlatform(retailerId: String, platform: String) {
        save(retailerId, PlatformHealthSnapshot(platform = platform.lowercase()))
    }
}

class MetaIntegrationManager(
    private val credentialStore: SecureCredentialStore,
    private val healthStore: MetaHealthStore,
    private val database: RetailFlowDatabase
) {

    /**
     * Runs real, safe diagnostic checks against Meta Graph API, webhook HTTPS reachability,
     * local database connectivity, and AI configuration. Never sends unwanted messages to customers.
     */
    suspend fun runDiagnostics(
        retailerId: String,
        platform: String
    ): PlatformHealthSnapshot {
        val cleanPlat = platform.lowercase()
        val creds = credentialStore.getCredentials(retailerId)
        val previous = healthStore.get(retailerId, cleanPlat)
        val now = DateTimeUtils.nowIso()
        val checks = mutableListOf<DiagnosticCheckItem>()

        val (assetId, token) = when (cleanPlat) {
            "whatsapp" -> creds.whatsappPhoneNumberId to creds.effectiveWhatsappToken()
            "instagram" -> creds.instagramAccountId to creds.effectiveInstagramToken()
            "facebook" -> creds.facebookPageId to creds.effectiveFacebookToken()
            else -> "" to ""
        }

        // 1. Credential availability
        val hasCreds = assetId.isNotBlank() && token.isNotBlank()
        checks += DiagnosticCheckItem(
            name = "Credential Availability",
            passed = hasCreds,
            detail = if (hasCreds) "Encrypted ID and access token found for $cleanPlat." else "Missing $cleanPlat ID or access token.",
            recommendation = if (hasCreds) "" else "Enter your $cleanPlat asset ID and Meta access token, then save."
        )
        if (!hasCreds) {
            val snap = previous.copy(
                platform = cleanPlat,
                status = ConnectionHealthStatus.DISCONNECTED,
                accountIdentity = "",
                tokenValidity = "Missing",
                permissionsStatus = "Not checked",
                webhookStatus = "Not verified",
                lastCheckedAt = now,
                lastError = "Missing $cleanPlat credentials.",
                checks = checks
            )
            healthStore.save(retailerId, snap)
            return snap
        }

        var tokenExpired = false
        var permMissing = false
        var identityOk = false
        var identityLabel = ""
        var lastError = ""
        var webhookVerified = false
        var webhookDetail = "Webhook URL not configured."

        // 2. Real Meta Account Identity & Token Validity check
        val fieldsQuery = when (cleanPlat) {
            "whatsapp" -> "$assetId?fields=id,display_phone_number,verified_name,quality_rating,code_verification_status"
            "instagram" -> "$assetId?fields=id,username,name,account_type"
            else -> "$assetId?fields=id,name,category,verification_status"
        }
        val identityRes = MetaGraphApiClient.getJson(creds.graphVersion, fieldsQuery, token)
        if (identityRes.ok) {
            val json = runCatching { JSONObject(identityRes.body) }.getOrNull()
            identityOk = true
            identityLabel = when (cleanPlat) {
                "whatsapp" -> listOf(
                    json?.optString("verified_name").orEmpty(),
                    json?.optString("display_phone_number").orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { assetId }
                "instagram" -> {
                    val user = json?.optString("username").orEmpty()
                    val type = json?.optString("account_type").orEmpty()
                    listOf(if (user.isNotBlank()) "@$user" else assetId, type).filter { it.isNotBlank() }.joinToString(" · ")
                }
                else -> json?.optString("name").orEmpty().ifBlank { assetId }
            }
            checks += DiagnosticCheckItem(
                name = "Token & Account Identity",
                passed = true,
                detail = "Verified: $identityLabel"
            )
        } else {
            lastError = identityRes.errorMessage
            if (identityRes.errorKind == MetaErrorKind.TOKEN_EXPIRED) tokenExpired = true
            if (identityRes.errorKind == MetaErrorKind.PERMISSION_MISSING) permMissing = true
            checks += DiagnosticCheckItem(
                name = "Token & Account Identity",
                passed = false,
                detail = identityRes.errorMessage,
                recommendation = identityRes.recommendation
            )
        }

        // 3. Required Permissions check via /me/permissions
        val permRes = MetaGraphApiClient.getJson(creds.graphVersion, "me/permissions", token)
        val requiredPerms = MetaIntegrationConstants.requiredPermissionsFor(cleanPlat)
        var permissionsLabel = "Not verified"
        if (permRes.ok) {
            val data = runCatching { JSONObject(permRes.body).optJSONArray("data") }.getOrNull()
            val granted = mutableSetOf<String>()
            if (data != null) {
                for (i in 0 until data.length()) {
                    val row = data.optJSONObject(i) ?: continue
                    if (row.optString("status") == "granted") {
                        granted += row.optString("permission")
                    }
                }
            }
            val missing = requiredPerms.filterNot { it in granted }
            if (missing.isEmpty()) {
                permissionsLabel = "All required granted"
                checks += DiagnosticCheckItem(
                    name = "Required Permissions",
                    passed = true,
                    detail = "Granted: ${requiredPerms.joinToString(", ")}"
                )
            } else {
                permMissing = true
                permissionsLabel = "Missing: ${missing.joinToString(", ")}"
                checks += DiagnosticCheckItem(
                    name = "Required Permissions",
                    passed = false,
                    detail = permissionsLabel,
                    recommendation = "Approve ${missing.joinToString(", ")} in Meta Developer Dashboard (may require App Review)."
                )
            }
        } else {
            if (permRes.errorKind == MetaErrorKind.TOKEN_EXPIRED) tokenExpired = true
            permissionsLabel = "Could not inspect"
            checks += DiagnosticCheckItem(
                name = "Required Permissions",
                passed = false,
                detail = permRes.errorMessage,
                recommendation = "Note: System User tokens may require checking permissions in Meta Business Settings."
            )
        }

        // 4. Meta App Webhook Subscription check (WABA / Page)
        val subPath = when (cleanPlat) {
            "whatsapp" -> creds.whatsappWabaId.takeIf { it.isNotBlank() }?.let { "$it/subscribed_apps" }
            "facebook" -> "$assetId/subscribed_apps"
            else -> null
        }
        if (subPath != null && identityOk) {
            val subRes = MetaGraphApiClient.getJson(creds.graphVersion, subPath, token)
            val hasSub = subRes.ok && (runCatching { JSONObject(subRes.body).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0) > 0)
            checks += DiagnosticCheckItem(
                name = "Meta Webhook Subscription",
                passed = hasSub,
                detail = if (hasSub) "App is subscribed to $cleanPlat webhook events." else (subRes.errorMessage.ifBlank { "No active webhook app subscription found." }),
                recommendation = if (hasSub) "" else "Subscribe your Meta App webhook fields for $cleanPlat in the Meta Developer Dashboard."
            )
        }

        // 5. Public HTTPS Webhook Challenge Probe (safe SSRF-guarded check)
        if (creds.webhookBaseUrl.isNotBlank() && creds.verifyToken.isNotBlank()) {
            val urlStr = creds.webhookBaseUrl.trimEnd('/') + MetaIntegrationConstants.webhookPathFor(cleanPlat)
            val probe = probeWebhookEndpoint(urlStr, creds.verifyToken)
            webhookVerified = probe.passed
            webhookDetail = probe.detail
            checks += probe
        } else {
            checks += DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = false,
                detail = "Webhook backend URL or Verify Token not set.",
                recommendation = "Deploy your HTTPS webhook server and configure both Webhook Base URL and Verify Token."
            )
        }

        // 6. Local Database Connectivity
        val dbOk = runCatching { database.retailerDao().findById(retailerId) != null }.getOrDefault(false)
        checks += DiagnosticCheckItem(
            name = "Retailer Database Isolation",
            passed = dbOk,
            detail = if (dbOk) "Verified isolated store record for $retailerId." else "Active retailer record not found."
        )

        // 7. Save updated identity info into encrypted store if verified
        if (identityOk) {
            val updatedCreds = when (cleanPlat) {
                "whatsapp" -> creds.copy(whatsappVerifiedName = identityLabel)
                "instagram" -> creds.copy(instagramUsername = identityLabel)
                "facebook" -> creds.copy(facebookPageName = identityLabel)
                else -> creds
            }
            credentialStore.saveCredentials(updatedCreds)
        }

        // Strictly never display CONNECTED unless identity + permissions + webhook verification all succeeded!
        val finalStatus = when {
            tokenExpired -> ConnectionHealthStatus.TOKEN_EXPIRED
            !identityOk -> ConnectionHealthStatus.ACTION_REQUIRED
            permMissing -> ConnectionHealthStatus.PERMISSION_MISSING
            !webhookVerified -> ConnectionHealthStatus.WEBHOOK_NOT_VERIFIED
            else -> ConnectionHealthStatus.CONNECTED
        }

        val snap = previous.copy(
            platform = cleanPlat,
            status = finalStatus,
            accountIdentity = identityLabel,
            permissionsStatus = permissionsLabel,
            tokenValidity = if (tokenExpired) "Expired / Invalid" else if (identityOk) "Valid" else "Unverified",
            webhookStatus = if (webhookVerified) "Verified" else webhookDetail,
            lastCheckedAt = now,
            lastError = lastError,
            checks = checks
        )
        healthStore.save(retailerId, snap)
        return snap
    }

    /**
     * Controlled outbound test message — only triggered manually by the retailer.
     */
    suspend fun sendControlledTestMessage(
        retailerId: String,
        platform: String,
        testRecipient: String,
        message: String
    ): MetaDispatchResult {
        val creds = credentialStore.getCredentials(retailerId)
        val result = MetaGraphApiClient.sendMessageWithCredentials(platform, testRecipient, message, creds)
        healthStore.recordOutgoing(retailerId, platform, result.sent, if (result.sent) "" else result.detail)
        return result
    }

    /**
     * SSRF-guarded HTTPS webhook challenge probe matching Meta's real verification GET format.
     */
    private suspend fun probeWebhookEndpoint(
        endpointUrl: String,
        verifyToken: String
    ): DiagnosticCheckItem = withContext(Dispatchers.IO) {
        val parsed = runCatching { URL(endpointUrl) }.getOrNull()
            ?: return@withContext DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = false,
                detail = "Invalid webhook URL format.",
                recommendation = "Use a valid https:// URL."
            )
        if (!parsed.protocol.equals("https", ignoreCase = true)) {
            return@withContext DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = false,
                detail = "Webhook URL must use HTTPS (Meta rejects HTTP callbacks).",
                recommendation = "Deploy your webhook endpoint behind valid TLS/HTTPS."
            )
        }
        val hostBlocked = runCatching {
            val addr = InetAddress.getByName(parsed.host)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress
        }.getOrDefault(true)
        if (hostBlocked) {
            return@withContext DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = false,
                detail = "Private or loopback webhook host is not reachable by Meta.",
                recommendation = "Use a publicly accessible HTTPS domain."
            )
        }

        val challenge = "rf_diag_${System.currentTimeMillis()}"
        val encodedToken = URLEncoder.encode(verifyToken, "UTF-8")
        val fullUrl = "$endpointUrl?hub.mode=subscribe&hub.verify_token=$encodedToken&hub.challenge=$challenge"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            val code = conn.responseCode
            val body = conn.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
            val ok = code == 200 && body == challenge
            DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = ok,
                detail = if (ok) "Challenge verified at $endpointUrl" else "HTTP $code — endpoint did not echo hub.challenge.",
                recommendation = if (ok) "" else "Ensure GET $endpointUrl verifies hub.verify_token and returns hub.challenge as plain text HTTP 200."
            )
        } catch (e: Exception) {
            DiagnosticCheckItem(
                name = "HTTPS Webhook Endpoint",
                passed = false,
                detail = "Unreachable: ${e.localizedMessage ?: "connection failed"}",
                recommendation = "Deploy your webhook backend so Meta can reach this HTTPS endpoint."
            )
        } finally {
            conn?.disconnect()
        }
    }
}
