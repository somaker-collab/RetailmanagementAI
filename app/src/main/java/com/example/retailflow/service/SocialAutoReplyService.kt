package com.example.retailflow.service

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.retailflow.data.AiAgentService
import com.example.retailflow.data.AutoReplySettingsStore
import com.example.retailflow.data.MetaHealthStore
import com.example.retailflow.data.RetailFlowAiEngine
import com.example.retailflow.data.RetailFlowDatabase
import com.example.retailflow.data.RetailFlowRepository
import com.example.retailflow.data.SecureCredentialStore
import com.example.retailflow.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "SocialAutoReplyService"

class SocialAutoReplyService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lastReplyBySender = ConcurrentHashMap<String, Long>()
    private val recentProcessedFingerprints = ConcurrentHashMap<String, Long>()
    private val recentOutgoingReplies = ConcurrentHashMap<String, Long>()

    private val settingsStore by lazy { AutoReplySettingsStore(applicationContext) }
    private val sessionStore by lazy { SessionStore(applicationContext) }
    private val credentialStore by lazy { SecureCredentialStore(applicationContext) }
    private val healthStore by lazy { MetaHealthStore(applicationContext) }
    private val repository by lazy {
        val db = RetailFlowDatabase.getInstance(applicationContext)
        RetailFlowRepository(
            database = db,
            sessionStore = sessionStore,
            aiEngine = RetailFlowAiEngine(db, AiAgentService()),
            settingsStore = settingsStore,
            credentialStore = credentialStore,
            healthStore = healthStore
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return
        val channel = mapPackageToChannel(packageName) ?: return

        val notification = sbn.notification ?: return
        if (sbn.isOngoing) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val replyAction = findDirectReplyAction(notification) ?: return

        val sender = extractSender(extras)
        val messageText = extractLatestMessage(notification, extras)
        if (sender.isBlank() || messageText.isBlank()) return
        if (sender.equals("You", ignoreCase = true) || isRecentOutgoingEcho(messageText)) return

        val isGroup = isGroupConversation(extras)
        val fingerprint = "$channel|${sbn.key}|$sender|${messageText.hashCode()}"
        val now = System.currentTimeMillis()
        pruneCaches(now)
        if (recentProcessedFingerprints.containsKey(fingerprint)) return
        recentProcessedFingerprints[fingerprint] = now

        serviceScope.launch {
            try {
                val retailerId = sessionStore.getActiveRetailerId() ?: run {
                    Log.d(TAG, "No signed-in retailer; skipping auto-reply.")
                    return@launch
                }
                val settings = settingsStore.getSnapshot()
                if (!settings.isChannelEnabled(channel)) return@launch
                if (settings.ignoreGroupChats && isGroup) return@launch

                val senderKey = "$retailerId|$channel|$sender"
                val cooldownMs = settings.cooldownSeconds * 1000L
                val lastSent = lastReplyBySender[senderKey] ?: 0L
                if (now - lastSent < cooldownMs) return@launch

                val externalId = "notif-${sbn.id}-${messageText.hashCode()}-${sbn.postTime}"
                healthStore.recordIncoming(retailerId, channel)
                val result = repository.handleIncomingCustomerMessage(
                    retailerId = retailerId,
                    platform = channel,
                    senderName = sender,
                    senderContact = sender,
                    text = messageText,
                    externalId = externalId,
                    deliveryMode = "Notification auto-reply"
                )

                if (result.duplicate || result.skippedBecausePaused) return@launch

                val replyText = result.reply.trim()
                if (result.error != null || replyText.isEmpty()) {
                    result.eventId?.let { id ->
                        repository.updateEventDeliveryStatus(
                            eventId = id,
                            processed = false,
                            deliveryStatus = "AI error: ${result.error ?: "Empty reply"}"
                        )
                    }
                    return@launch
                }

                val sent = sendDirectReply(applicationContext, replyAction, replyText)
                if (sent) {
                    lastReplyBySender[senderKey] = System.currentTimeMillis()
                    recentOutgoingReplies[replyText.lowercase()] = System.currentTimeMillis()
                    val statusLabel = when {
                        result.createdOrderNumber != null -> "Auto-replied · ${result.createdOrderNumber}"
                        result.usedGeminiAi -> "Auto-replied · Gemini AI"
                        else -> "Auto-replied"
                    }
                    result.eventId?.let { id ->
                        repository.updateEventDeliveryStatus(id, processed = true, deliveryStatus = statusLabel)
                    }
                } else {
                    result.eventId?.let { id ->
                        repository.updateEventDeliveryStatus(id, processed = false, deliveryStatus = "Reply failed (PendingIntent error)")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-reply failed for $channel/$sender", e)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun extractSender(extras: Bundle): String {
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val titleBig = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()
        return when {
            !conversationTitle.isNullOrEmpty() -> conversationTitle
            !title.isNullOrEmpty() -> title
            !titleBig.isNullOrEmpty() -> titleBig
            else -> ""
        }
    }

    private fun extractLatestMessage(notification: Notification, extras: Bundle): String {
        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        val latestFromStyle = messagingStyle?.messages?.lastOrNull()
        if (latestFromStyle != null) {
            val senderPerson = latestFromStyle.person?.name?.toString()?.trim()
            if (senderPerson.equals("You", ignoreCase = true)) return ""
            val text = latestFromStyle.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        if (!bigText.isNullOrEmpty()) return bigText
        return extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    }

    private fun isGroupConversation(extras: Bundle): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) {
                return true
            }
        }
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
        return !convTitle.isNullOrBlank()
    }

    private fun findDirectReplyAction(notification: Notification): Notification.Action? {
        val actions = notification.actions ?: return null
        return actions.firstOrNull { action ->
            val inputs = action.remoteInputs
            !inputs.isNullOrEmpty() && inputs.any { it.allowFreeFormInput }
        }
    }

    private fun sendDirectReply(
        context: Context,
        action: Notification.Action,
        replyText: String
    ): Boolean {
        val remoteInputs = action.remoteInputs ?: return false
        val intent = Intent()
        val bundle = Bundle()
        remoteInputs.forEach { input ->
            if (input.allowFreeFormInput) {
                bundle.putCharSequence(input.resultKey, replyText)
            }
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
        return try {
            action.actionIntent.send(context, 0, intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fire RemoteInput PendingIntent", e)
            false
        }
    }

    private fun isRecentOutgoingEcho(text: String): Boolean {
        val key = text.trim().lowercase()
        val ts = recentOutgoingReplies[key] ?: return false
        return (System.currentTimeMillis() - ts) < 60_000L
    }

    private fun pruneCaches(now: Long) {
        recentProcessedFingerprints.entries.removeIf { (_, ts) -> now - ts > 120_000L }
        recentOutgoingReplies.entries.removeIf { (_, ts) -> now - ts > 120_000L }
        lastReplyBySender.entries.removeIf { (_, ts) -> now - ts > 600_000L }
    }

    companion object {
        val SUPPORTED_PACKAGES = mapOf(
            "com.whatsapp" to "whatsapp",
            "com.whatsapp.w4b" to "whatsapp",
            "com.facebook.orca" to "facebook",
            "com.facebook.mlite" to "facebook",
            "com.instagram.android" to "instagram"
        )

        fun mapPackageToChannel(packageName: String): String? = SUPPORTED_PACKAGES[packageName]

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val componentName = ComponentName(context, SocialAutoReplyService::class.java)
            return enabledListeners.split(":").any { flattened ->
                val parsed = ComponentName.unflattenFromString(flattened)
                parsed != null && parsed == componentName
            }
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
