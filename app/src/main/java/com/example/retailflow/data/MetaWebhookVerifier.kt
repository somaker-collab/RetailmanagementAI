package com.example.retailflow.data

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Implements Meta webhook verification challenge matching and constant-time
 * HMAC-SHA256 signature verification (`X-Hub-Signature-256`).
 */
object MetaWebhookVerifier {

    data class ChallengeResult(
        val verified: Boolean,
        val challengeResponse: String? = null,
        val error: String? = null
    )

    fun verifySubscriptionChallenge(
        mode: String?,
        token: String?,
        challenge: String?,
        expectedVerifyToken: String
    ): ChallengeResult {
        if (expectedVerifyToken.isBlank()) {
            return ChallengeResult(verified = false, error = "META_VERIFY_TOKEN is not configured.")
        }
        if (mode != "subscribe") {
            return ChallengeResult(verified = false, error = "Invalid hub.mode (expected 'subscribe').")
        }
        val actual = token?.toByteArray(Charsets.UTF_8) ?: return ChallengeResult(
            verified = false,
            error = "Missing hub.verify_token."
        )
        val expected = expectedVerifyToken.toByteArray(Charsets.UTF_8)
        if (!MessageDigest.isEqual(actual, expected)) {
            return ChallengeResult(verified = false, error = "Webhook verify token mismatch.")
        }
        if (challenge.isNullOrBlank()) {
            return ChallengeResult(verified = false, error = "Missing hub.challenge value.")
        }
        return ChallengeResult(verified = true, challengeResponse = challenge)
    }

    fun verifyPayloadSignature(
        rawBody: ByteArray,
        signatureHeader: String?,
        appSecret: String
    ): Boolean {
        if (appSecret.isBlank() || signatureHeader.isNullOrBlank()) return false
        if (!signatureHeader.startsWith("sha256=", ignoreCase = true)) return false
        val expectedHex = signatureHeader.substring(7).trim().lowercase()
        if (expectedHex.length != 64) return false

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(appSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val actualHex = mac.doFinal(rawBody).joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.US_ASCII),
            expectedHex.toByteArray(Charsets.US_ASCII)
        )
    }

    fun extractPlatformFromWebhookObject(objectType: String): String = when (objectType.lowercase()) {
        "whatsapp_business_account" -> "whatsapp"
        "instagram" -> "instagram"
        "page" -> "facebook"
        else -> "unknown"
    }
}
