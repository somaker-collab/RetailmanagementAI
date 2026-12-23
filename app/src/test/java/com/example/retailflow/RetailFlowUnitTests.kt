package com.example.retailflow

import com.example.retailflow.data.AiAgentAction
import com.example.retailflow.data.AutoReplySettings
import com.example.retailflow.data.ConnectionHealthStatus
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.MetaErrorKind
import com.example.retailflow.data.MetaGraphApiClient
import com.example.retailflow.data.MetaIntegrationConstants
import com.example.retailflow.data.MetaWebhookVerifier
import com.example.retailflow.data.ProductEntity
import com.example.retailflow.data.RetailerMetaCredentials
import com.example.retailflow.ui.model.ORDER_STATUSES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class RetailFlowUnitTests {

    @Test
    fun `notification auto-reply stays off until disclosure is accepted`() {
        val defaults = AutoReplySettings()
        assertFalse(defaults.masterEnabled)
        assertFalse(defaults.isChannelEnabled("whatsapp"))

        val withoutDisclosure = AutoReplySettings(masterEnabled = true)
        assertFalse(withoutDisclosure.isChannelEnabled("whatsapp"))

        val consented = AutoReplySettings(
            masterEnabled = true,
            notificationAccessDisclosureAccepted = true
        )
        assertTrue(consented.isChannelEnabled("whatsapp"))
        assertFalse(consented.isChannelEnabled("unknown"))
    }

    private fun hmacSha256(body: ByteArray, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return "sha256=" + mac.doFinal(body).joinToString("") { "%02x".format(it) }
    }

    // --- Webhook Verification Tests ---

    @Test
    fun `webhook challenge passes when mode token and challenge match`() {
        val res = MetaWebhookVerifier.verifySubscriptionChallenge(
            mode = "subscribe",
            token = "my_secret_token",
            challenge = "123456789",
            expectedVerifyToken = "my_secret_token"
        )
        assertTrue(res.verified)
        assertEquals("123456789", res.challengeResponse)
    }

    @Test
    fun `webhook challenge fails on mismatched token or wrong mode`() {
        val badToken = MetaWebhookVerifier.verifySubscriptionChallenge("subscribe", "wrong", "123", "expected")
        assertFalse(badToken.verified)
        val badMode = MetaWebhookVerifier.verifySubscriptionChallenge("unsubscribe", "expected", "123", "expected")
        assertFalse(badMode.verified)
        val blankExpected = MetaWebhookVerifier.verifySubscriptionChallenge("subscribe", "expected", "123", "")
        assertFalse(blankExpected.verified)
    }

    @Test
    fun `webhook HMAC-SHA256 signature verification accepts valid and rejects tampered payloads`() {
        val secret = "test_meta_app_secret"
        val body = """{"object":"whatsapp_business_account","entry":[]}""".toByteArray(Charsets.UTF_8)
        val validSig = hmacSha256(body, secret)

        assertTrue(MetaWebhookVerifier.verifyPayloadSignature(body, validSig, secret))
        assertFalse(MetaWebhookVerifier.verifyPayloadSignature(body + "x".toByteArray(), validSig, secret))
        assertFalse(MetaWebhookVerifier.verifyPayloadSignature(body, validSig, "wrong_secret"))
        assertFalse(MetaWebhookVerifier.verifyPayloadSignature(body, "invalid-header", secret))
        assertFalse(MetaWebhookVerifier.verifyPayloadSignature(body, validSig, ""))
    }

    @Test
    fun `webhook object maps to correct platform`() {
        assertEquals("whatsapp", MetaWebhookVerifier.extractPlatformFromWebhookObject("whatsapp_business_account"))
        assertEquals("instagram", MetaWebhookVerifier.extractPlatformFromWebhookObject("instagram"))
        assertEquals("facebook", MetaWebhookVerifier.extractPlatformFromWebhookObject("page"))
        assertEquals("unknown", MetaWebhookVerifier.extractPlatformFromWebhookObject("other"))
    }

    // --- Meta Error Classification Tests ---

    @Test
    fun `classifyError identifies token expired permission missing rate limited and invalid asset ID`() {
        val expired = MetaGraphApiClient.classifyError(401, """{"error":{"code":190,"message":"Session expired"}}""")
        assertEquals(MetaErrorKind.TOKEN_EXPIRED, expired.first)
        assertEquals(190, expired.second)
        assertEquals("Session expired", expired.third.first)

        val perm = MetaGraphApiClient.classifyError(403, """{"error":{"code":200,"message":"Permissions error"}}""")
        assertEquals(MetaErrorKind.PERMISSION_MISSING, perm.first)
        assertEquals(200, perm.second)

        val rate = MetaGraphApiClient.classifyError(429, """{"error":{"code":613,"message":"Calls exceeded"}}""")
        assertEquals(MetaErrorKind.RATE_LIMITED, rate.first)
        assertEquals(613, rate.second)

        val badId = MetaGraphApiClient.classifyError(400, """{"error":{"code":100,"message":"Invalid parameter"}}""")
        assertEquals(MetaErrorKind.INVALID_ASSET_ID, badId.first)
        assertEquals(100, badId.second)

        val malformed = MetaGraphApiClient.classifyError(502, "not-json")
        assertEquals(MetaErrorKind.API_ERROR, malformed.first)
        assertEquals(0, malformed.second)
    }

    @Test
    fun `required permissions and webhook paths cover all three Meta platforms`() {
        assertTrue(MetaIntegrationConstants.WHATSAPP_PERMISSIONS.contains("whatsapp_business_messaging"))
        assertTrue(MetaIntegrationConstants.INSTAGRAM_PERMISSIONS.contains("instagram_manage_messages"))
        assertTrue(MetaIntegrationConstants.FACEBOOK_PERMISSIONS.contains("pages_messaging"))
        assertEquals("/webhooks/whatsapp", MetaIntegrationConstants.webhookPathFor("whatsapp"))
        assertEquals("/webhooks/instagram", MetaIntegrationConstants.webhookPathFor("instagram"))
        assertEquals("/webhooks/facebook", MetaIntegrationConstants.webhookPathFor("facebook"))
    }

    // --- Retailer Credential Isolation Tests ---

    @Test
    fun `credentials respect per-channel override over shared token and isolate flags`() {
        val creds = RetailerMetaCredentials(
            retailerId = "ret-a",
            whatsappPhoneNumberId = "12345",
            whatsappAccessToken = "wa_specific",
            sharedAccessToken = "shared_tok",
            instagramAccountId = "98765"
        )
        assertEquals("wa_specific", creds.effectiveWhatsappToken())
        assertEquals("shared_tok", creds.effectiveInstagramToken())
        assertTrue(creds.isWhatsappConfigured)
        assertTrue(creds.isInstagramConfigured)
        assertFalse(creds.isFacebookConfigured)
    }

    // --- Product Pricing & Order Statuses ---

    @Test
    fun `product effectivePrice only applies valid positive discount below selling price`() {
        val noDiscount = ProductEntity(retailerId = "r", name = "Shoes", sellingPrice = 3500.0, createdAt = "", updatedAt = "")
        assertEquals(3500.0, noDiscount.effectivePrice, 0.001)

        val validDiscount = noDiscount.copy(discountPrice = 2999.0)
        assertEquals(2999.0, validDiscount.effectivePrice, 0.001)

        val badHigherDiscount = noDiscount.copy(discountPrice = 4000.0)
        assertEquals(3500.0, badHigherDiscount.effectivePrice, 0.001)

        val zeroDiscount = noDiscount.copy(discountPrice = 0.0)
        assertEquals(3500.0, zeroDiscount.effectivePrice, 0.001)
    }

    @Test
    fun `all 9 order statuses and 7 health statuses are defined`() {
        assertEquals(9, ORDER_STATUSES.size)
        assertTrue(ORDER_STATUSES.contains("Pending confirmation"))
        assertTrue(ORDER_STATUSES.contains("Accepted"))
        assertTrue(ORDER_STATUSES.contains("Rejected"))
        assertTrue(ORDER_STATUSES.contains("Delivered"))
        assertTrue(ORDER_STATUSES.contains("Cancelled"))
        assertEquals(7, ConnectionHealthStatus.entries.size)
    }

    // --- Currency, Dates & AI Action Parsing ---

    @Test
    fun `currency formatter handles NPR USD INR and compact formatting`() {
        assertEquals("NPR 3,500", CurrencyFormatter.format(3500.0, "NPR"))
        assertEquals("USD 29.50", CurrencyFormatter.format(29.5, "USD"))
        assertEquals("INR 1,200", CurrencyFormatter.format(1200.0, "INR"))
        assertEquals("NPR 3.5k", CurrencyFormatter.formatCompact(3500.0, "NPR"))
        assertEquals("NPR 1.2M", CurrencyFormatter.formatCompact(1_200_000.0, "NPR"))
    }

    @Test
    fun `date utils generate unique retailer IDs and round-trip ISO timestamps`() {
        val id1 = DateTimeUtils.generateRetailerId()
        val id2 = DateTimeUtils.generateRetailerId()
        assertNotEquals(id1, id2)
        assertTrue(id1.startsWith("ret-"))
        val iso = DateTimeUtils.nowIso()
        assertTrue(DateTimeUtils.parseEpochMillis(iso) != null)
        assertTrue(DateTimeUtils.isToday(iso))
    }

    @Test
    fun `AiAgentAction parses valid names and falls back safely to REPLY_ONLY`() {
        assertEquals(AiAgentAction.CREATE_CUSTOMER_ORDER, AiAgentAction.fromRaw("create_customer_order"))
        assertEquals(AiAgentAction.GET_ORDER_STATUS, AiAgentAction.fromRaw("GET_ORDER_STATUS"))
        assertEquals(AiAgentAction.REPLY_ONLY, AiAgentAction.fromRaw("UNKNOWN_ACTION"))
    }
}
