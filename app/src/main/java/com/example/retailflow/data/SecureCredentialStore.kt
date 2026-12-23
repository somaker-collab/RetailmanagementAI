package com.example.retailflow.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.metaSecretsDataStore by preferencesDataStore(name = "retailflow_meta_secrets")

data class RetailerMetaCredentials(
    val retailerId: String,
    val metaAppId: String = "",
    val metaAppSecret: String = "",
    val verifyToken: String = "",
    val graphVersion: String = "v21.0",
    val webhookBaseUrl: String = "",
    // WhatsApp Business
    val whatsappWabaId: String = "",
    val whatsappPhoneNumberId: String = "",
    val whatsappAccessToken: String = "",
    val whatsappDisplayPhone: String = "",
    val whatsappVerifiedName: String = "",
    // Instagram Business
    val instagramAccountId: String = "",
    val instagramAccessToken: String = "",
    val instagramUsername: String = "",
    val instagramAccountType: String = "",
    // Facebook Messenger
    val facebookPageId: String = "",
    val facebookPageName: String = "",
    val facebookPageAccessToken: String = "",
    // Shared fallback token (if retailer uses a single System User token)
    val sharedAccessToken: String = ""
) {
    fun effectiveWhatsappToken(): String = whatsappAccessToken.ifBlank { sharedAccessToken }.trim()
    fun effectiveInstagramToken(): String = instagramAccessToken.ifBlank { sharedAccessToken }.trim()
    fun effectiveFacebookToken(): String = facebookPageAccessToken.ifBlank { sharedAccessToken }.trim()

    val isWhatsappConfigured: Boolean
        get() = whatsappPhoneNumberId.isNotBlank() && effectiveWhatsappToken().isNotBlank()
    val isInstagramConfigured: Boolean
        get() = instagramAccountId.isNotBlank() && effectiveInstagramToken().isNotBlank()
    val isFacebookConfigured: Boolean
        get() = facebookPageId.isNotBlank() && effectiveFacebookToken().isNotBlank()
}

/**
 * Per-retailer encrypted credential store backed by Android Keystore (AES-256-GCM).
 * Ensures strict cross-retailer isolation and never persists plaintext tokens.
 */
class SecureCredentialStore(private val context: Context) {

    private val keyAlias = "retailflow_meta_aes_key_v1"
    private val gcmTagBits = 128

    private fun prefKeyFor(retailerId: String) =
        stringPreferencesKey("meta_creds_enc_${retailerId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}")

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decrypt(encoded: String): String? {
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(gcmTagBits, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun serialize(c: RetailerMetaCredentials): String = JSONObject()
        .put("metaAppId", c.metaAppId.trim())
        .put("metaAppSecret", c.metaAppSecret.trim())
        .put("verifyToken", c.verifyToken.trim())
        .put("graphVersion", c.graphVersion.trim().ifBlank { "v21.0" })
        .put("webhookBaseUrl", c.webhookBaseUrl.trim().trimEnd('/'))
        .put("whatsappWabaId", c.whatsappWabaId.trim())
        .put("whatsappPhoneNumberId", c.whatsappPhoneNumberId.trim())
        .put("whatsappAccessToken", c.whatsappAccessToken.trim())
        .put("whatsappDisplayPhone", c.whatsappDisplayPhone.trim())
        .put("whatsappVerifiedName", c.whatsappVerifiedName.trim())
        .put("instagramAccountId", c.instagramAccountId.trim())
        .put("instagramAccessToken", c.instagramAccessToken.trim())
        .put("instagramUsername", c.instagramUsername.trim())
        .put("instagramAccountType", c.instagramAccountType.trim())
        .put("facebookPageId", c.facebookPageId.trim())
        .put("facebookPageName", c.facebookPageName.trim())
        .put("facebookPageAccessToken", c.facebookPageAccessToken.trim())
        .put("sharedAccessToken", c.sharedAccessToken.trim())
        .toString()

    private fun deserialize(retailerId: String, json: String): RetailerMetaCredentials {
        val o = JSONObject(json)
        return RetailerMetaCredentials(
            retailerId = retailerId,
            metaAppId = o.optString("metaAppId"),
            metaAppSecret = o.optString("metaAppSecret"),
            verifyToken = o.optString("verifyToken"),
            graphVersion = o.optString("graphVersion", "v21.0").ifBlank { "v21.0" },
            webhookBaseUrl = o.optString("webhookBaseUrl"),
            whatsappWabaId = o.optString("whatsappWabaId"),
            whatsappPhoneNumberId = o.optString("whatsappPhoneNumberId"),
            whatsappAccessToken = o.optString("whatsappAccessToken"),
            whatsappDisplayPhone = o.optString("whatsappDisplayPhone"),
            whatsappVerifiedName = o.optString("whatsappVerifiedName"),
            instagramAccountId = o.optString("instagramAccountId"),
            instagramAccessToken = o.optString("instagramAccessToken"),
            instagramUsername = o.optString("instagramUsername"),
            instagramAccountType = o.optString("instagramAccountType"),
            facebookPageId = o.optString("facebookPageId"),
            facebookPageName = o.optString("facebookPageName"),
            facebookPageAccessToken = o.optString("facebookPageAccessToken"),
            sharedAccessToken = o.optString("sharedAccessToken")
        )
    }

    fun observeCredentials(retailerId: String): Flow<RetailerMetaCredentials> =
        context.metaSecretsDataStore.data.map { prefs ->
            val enc = prefs[prefKeyFor(retailerId)] ?: return@map RetailerMetaCredentials(retailerId)
            val dec = decrypt(enc) ?: return@map RetailerMetaCredentials(retailerId)
            runCatching { deserialize(retailerId, dec) }.getOrDefault(RetailerMetaCredentials(retailerId))
        }

    suspend fun getCredentials(retailerId: String): RetailerMetaCredentials =
        observeCredentials(retailerId).first()

    suspend fun saveCredentials(credentials: RetailerMetaCredentials) {
        val enc = encrypt(serialize(credentials))
        context.metaSecretsDataStore.edit { prefs ->
            prefs[prefKeyFor(credentials.retailerId)] = enc
        }
    }

    suspend fun disconnectPlatform(retailerId: String, platform: String) {
        val current = getCredentials(retailerId)
        val updated = when (platform.lowercase()) {
            "whatsapp" -> current.copy(
                whatsappWabaId = "",
                whatsappPhoneNumberId = "",
                whatsappAccessToken = "",
                whatsappDisplayPhone = "",
                whatsappVerifiedName = ""
            )
            "instagram" -> current.copy(
                instagramAccountId = "",
                instagramAccessToken = "",
                instagramUsername = "",
                instagramAccountType = ""
            )
            "facebook" -> current.copy(
                facebookPageId = "",
                facebookPageName = "",
                facebookPageAccessToken = ""
            )
            else -> current
        }
        saveCredentials(updated)
    }

    suspend fun wipeAllForRetailer(retailerId: String) {
        context.metaSecretsDataStore.edit { prefs ->
            prefs.remove(prefKeyFor(retailerId))
        }
    }
}
