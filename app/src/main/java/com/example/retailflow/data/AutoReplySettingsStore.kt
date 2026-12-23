package com.example.retailflow.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.autoReplyDataStore by preferencesDataStore(name = "retailflow_auto_reply")

data class AutoReplySettings(
    val masterEnabled: Boolean = false,
    val notificationAccessDisclosureAccepted: Boolean = false,
    val whatsappEnabled: Boolean = true,
    val facebookEnabled: Boolean = true,
    val instagramEnabled: Boolean = true,
    val ignoreGroupChats: Boolean = true,
    val cooldownSeconds: Int = 15,
    val metaAccessToken: String = "",
    val metaGraphVersion: String = "v21.0",
    val whatsappPhoneNumberId: String = "",
    val instagramPageId: String = "",
    val facebookPageId: String = "",
    val publicBaseUrl: String = ""
) {
    fun isChannelEnabled(channel: String): Boolean {
        if (!masterEnabled || !notificationAccessDisclosureAccepted) return false
        return when (channel.lowercase()) {
            "whatsapp" -> whatsappEnabled
            "facebook" -> facebookEnabled
            "instagram" -> instagramEnabled
            else -> false
        }
    }

    val isWhatsappApiConfigured: Boolean
        get() = metaAccessToken.isNotBlank() && whatsappPhoneNumberId.isNotBlank()

    val isInstagramApiConfigured: Boolean
        get() = metaAccessToken.isNotBlank() && instagramPageId.isNotBlank()

    val isFacebookApiConfigured: Boolean
        get() = metaAccessToken.isNotBlank() && facebookPageId.isNotBlank()
}

class AutoReplySettingsStore(private val context: Context) {
    private val keyMasterEnabled = booleanPreferencesKey("master_enabled")
    private val keyNotificationAccessDisclosureAccepted =
        booleanPreferencesKey("notification_access_disclosure_accepted")
    private val keyWhatsappEnabled = booleanPreferencesKey("whatsapp_enabled")
    private val keyFacebookEnabled = booleanPreferencesKey("facebook_enabled")
    private val keyInstagramEnabled = booleanPreferencesKey("instagram_enabled")
    private val keyIgnoreGroups = booleanPreferencesKey("ignore_group_chats")
    private val keyCooldownSeconds = intPreferencesKey("cooldown_seconds")
    private val keyMetaAccessToken = stringPreferencesKey("meta_access_token")
    private val keyMetaGraphVersion = stringPreferencesKey("meta_graph_version")
    private val keyWhatsappPhoneNumberId = stringPreferencesKey("whatsapp_phone_number_id")
    private val keyInstagramPageId = stringPreferencesKey("instagram_page_id")
    private val keyFacebookPageId = stringPreferencesKey("facebook_page_id")
    private val keyPublicBaseUrl = stringPreferencesKey("public_base_url")

    val settingsFlow: Flow<AutoReplySettings> = context.autoReplyDataStore.data.map { prefs ->
        val notificationAccessDisclosureAccepted =
            prefs[keyNotificationAccessDisclosureAccepted] ?: false
        AutoReplySettings(
            masterEnabled = notificationAccessDisclosureAccepted && (prefs[keyMasterEnabled] ?: false),
            notificationAccessDisclosureAccepted = notificationAccessDisclosureAccepted,
            whatsappEnabled = prefs[keyWhatsappEnabled] ?: true,
            facebookEnabled = prefs[keyFacebookEnabled] ?: true,
            instagramEnabled = prefs[keyInstagramEnabled] ?: true,
            ignoreGroupChats = prefs[keyIgnoreGroups] ?: true,
            cooldownSeconds = prefs[keyCooldownSeconds] ?: 15,
            metaAccessToken = prefs[keyMetaAccessToken].orEmpty(),
            metaGraphVersion = prefs[keyMetaGraphVersion]?.ifBlank { "v21.0" } ?: "v21.0",
            whatsappPhoneNumberId = prefs[keyWhatsappPhoneNumberId].orEmpty(),
            instagramPageId = prefs[keyInstagramPageId].orEmpty(),
            facebookPageId = prefs[keyFacebookPageId].orEmpty(),
            publicBaseUrl = prefs[keyPublicBaseUrl].orEmpty()
        )
    }

    suspend fun getSnapshot(): AutoReplySettings = settingsFlow.first()

    suspend fun updateMasterEnabled(enabled: Boolean) {
        context.autoReplyDataStore.edit { prefs ->
            prefs[keyMasterEnabled] = enabled
            if (enabled) {
                prefs[keyNotificationAccessDisclosureAccepted] = true
            }
        }
    }

    suspend fun updateChannelEnabled(channel: String, enabled: Boolean) {
        context.autoReplyDataStore.edit { prefs ->
            when (channel.lowercase()) {
                "whatsapp" -> prefs[keyWhatsappEnabled] = enabled
                "facebook" -> prefs[keyFacebookEnabled] = enabled
                "instagram" -> prefs[keyInstagramEnabled] = enabled
            }
        }
    }

    suspend fun updateIgnoreGroupChats(ignore: Boolean) {
        context.autoReplyDataStore.edit { it[keyIgnoreGroups] = ignore }
    }

    suspend fun updateCooldownSeconds(seconds: Int) {
        context.autoReplyDataStore.edit { it[keyCooldownSeconds] = seconds.coerceIn(5, 300) }
    }

    suspend fun saveMetaCredentials(
        accessToken: String,
        graphVersion: String,
        whatsappPhoneNumberId: String,
        instagramPageId: String,
        facebookPageId: String,
        publicBaseUrl: String
    ) {
        context.autoReplyDataStore.edit { prefs ->
            prefs[keyMetaAccessToken] = accessToken.trim()
            prefs[keyMetaGraphVersion] = graphVersion.trim().ifBlank { "v21.0" }
            prefs[keyWhatsappPhoneNumberId] = whatsappPhoneNumberId.trim()
            prefs[keyInstagramPageId] = instagramPageId.trim()
            prefs[keyFacebookPageId] = facebookPageId.trim()
            prefs[keyPublicBaseUrl] = publicBaseUrl.trim().trimEnd('/')
        }
    }
}
