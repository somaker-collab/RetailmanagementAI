package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.retailflow.data.AutoReplySettings
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.PlatformHealthSnapshot
import com.example.retailflow.data.RetailerAccountEntity
import com.example.retailflow.data.RetailerMetaCredentials
import com.example.retailflow.service.SocialAutoReplyService
import com.example.retailflow.ui.components.MetaHealthCard
import com.example.retailflow.ui.components.MetaSetupChecklistCard
import com.example.retailflow.ui.components.NotificationAccessDisclosureDialog
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.WarningAmberText

@Composable
fun SettingsChannelsScreen(
    account: RetailerAccountEntity,
    credentials: RetailerMetaCredentials,
    healthMap: Map<String, PlatformHealthSnapshot>,
    runningDiagnosticPlatform: String?,
    settings: AutoReplySettings,
    onSetMasterAutoReply: (Boolean) -> Unit,
    onSetChannelAutoReply: (String, Boolean) -> Unit,
    onSetIgnoreGroups: (Boolean) -> Unit,
    onSetCooldown: (Int) -> Unit,
    onSaveCredentials: (RetailerMetaCredentials) -> Unit,
    onRunDiagnostics: (String) -> Unit,
    onSendTestMessage: (String, String, String) -> Unit,
    onDisconnectChannel: (String) -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onReopenOnboarding: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotifAccess by remember { mutableStateOf(SocialAutoReplyService.isNotificationAccessEnabled(context)) }
    var showNotificationAccessDisclosure by remember { mutableStateOf(false) }
    var enableAutoReplyAfterDisclosure by remember { mutableStateOf(false) }
    var pendingAutoReplyEnable by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, pendingAutoReplyEnable) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val accessGranted = SocialAutoReplyService.isNotificationAccessEnabled(context)
                hasNotifAccess = accessGranted
                if (pendingAutoReplyEnable) {
                    if (accessGranted) onSetMasterAutoReply(true)
                    pendingAutoReplyEnable = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showNotificationAccessDisclosure) {
        NotificationAccessDisclosureDialog(
            onDismiss = {
                showNotificationAccessDisclosure = false
                enableAutoReplyAfterDisclosure = false
            },
            onContinue = {
                showNotificationAccessDisclosure = false
                if (enableAutoReplyAfterDisclosure && hasNotifAccess) {
                    onSetMasterAutoReply(true)
                } else {
                    pendingAutoReplyEnable = enableAutoReplyAfterDisclosure
                    SocialAutoReplyService.openNotificationAccessSettings(context)
                }
                enableAutoReplyAfterDisclosure = false
            }
        )
    }

    var appId by remember(credentials.retailerId, credentials.metaAppId) { mutableStateOf(credentials.metaAppId) }
    var appSecret by remember(credentials.retailerId, credentials.metaAppSecret) { mutableStateOf(credentials.metaAppSecret) }
    var verifyToken by remember(credentials.retailerId, credentials.verifyToken) { mutableStateOf(credentials.verifyToken) }
    var graphVersion by remember(credentials.retailerId, credentials.graphVersion) { mutableStateOf(credentials.graphVersion) }
    var webhookUrl by remember(credentials.retailerId, credentials.webhookBaseUrl) { mutableStateOf(credentials.webhookBaseUrl) }
    var sharedToken by remember(credentials.retailerId, credentials.sharedAccessToken) { mutableStateOf(credentials.sharedAccessToken) }

    var wabaId by remember(credentials.retailerId, credentials.whatsappWabaId) { mutableStateOf(credentials.whatsappWabaId) }
    var waPhoneId by remember(credentials.retailerId, credentials.whatsappPhoneNumberId) { mutableStateOf(credentials.whatsappPhoneNumberId) }
    var waToken by remember(credentials.retailerId, credentials.whatsappAccessToken) { mutableStateOf(credentials.whatsappAccessToken) }

    var igAccountId by remember(credentials.retailerId, credentials.instagramAccountId) { mutableStateOf(credentials.instagramAccountId) }
    var igToken by remember(credentials.retailerId, credentials.instagramAccessToken) { mutableStateOf(credentials.instagramAccessToken) }

    var fbPageId by remember(credentials.retailerId, credentials.facebookPageId) { mutableStateOf(credentials.facebookPageId) }
    var fbToken by remember(credentials.retailerId, credentials.facebookPageAccessToken) { mutableStateOf(credentials.facebookPageAccessToken) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Social Accounts & Integration Health",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = SlateDark
            )
            Text(
                text = "Credentials are encrypted per store via Android Keystore (AES-256-GCM) and never sent to Gemini.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
        }

        // Integration Health Cards (7 truthful statuses)
        item {
            MetaHealthCard(
                title = "WhatsApp Business",
                platform = "whatsapp",
                health = healthMap["whatsapp"] ?: PlatformHealthSnapshot("whatsapp"),
                isRunningDiagnostic = runningDiagnosticPlatform == "whatsapp",
                isConfigured = credentials.isWhatsappConfigured,
                onRunDiagnostics = { onRunDiagnostics("whatsapp") },
                onSendTestMessage = { to, msg -> onSendTestMessage("whatsapp", to, msg) },
                onDisconnect = { onDisconnectChannel("whatsapp") }
            )
        }
        item {
            MetaHealthCard(
                title = "Instagram Business",
                platform = "instagram",
                health = healthMap["instagram"] ?: PlatformHealthSnapshot("instagram"),
                isRunningDiagnostic = runningDiagnosticPlatform == "instagram",
                isConfigured = credentials.isInstagramConfigured,
                onRunDiagnostics = { onRunDiagnostics("instagram") },
                onSendTestMessage = { to, msg -> onSendTestMessage("instagram", to, msg) },
                onDisconnect = { onDisconnectChannel("instagram") }
            )
        }
        item {
            MetaHealthCard(
                title = "Facebook Messenger",
                platform = "facebook",
                health = healthMap["facebook"] ?: PlatformHealthSnapshot("facebook"),
                isRunningDiagnostic = runningDiagnosticPlatform == "facebook",
                isConfigured = credentials.isFacebookConfigured,
                onRunDiagnostics = { onRunDiagnostics("facebook") },
                onSendTestMessage = { to, msg -> onSendTestMessage("facebook", to, msg) },
                onDisconnect = { onDisconnectChannel("facebook") }
            )
        }

        // Encrypted Meta Credentials Form
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                        Text("Encrypted Meta API Credentials", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    }
                    OutlinedTextField(value = webhookUrl, onValueChange = { webhookUrl = it }, label = { Text("HTTPS Webhook Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = verifyToken, onValueChange = { verifyToken = it }, label = { Text("Verify Token") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = graphVersion, onValueChange = { graphVersion = it }, label = { Text("API Ver.") }, singleLine = true, modifier = Modifier.width(100.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = appId, onValueChange = { appId = it }, label = { Text("Meta App ID") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = appSecret, onValueChange = { appSecret = it }, label = { Text("App Secret") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = sharedToken, onValueChange = { sharedToken = it }, label = { Text("Shared System User Token (Optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("WhatsApp Business", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = SlateDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = wabaId, onValueChange = { wabaId = it }, label = { Text("WABA ID") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = waPhoneId, onValueChange = { waPhoneId = it }, label = { Text("Phone ID") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = waToken, onValueChange = { waToken = it }, label = { Text("WhatsApp Access Token (override)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Instagram Business", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = SlateDark)
                    OutlinedTextField(value = igAccountId, onValueChange = { igAccountId = it }, label = { Text("Instagram Account ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = igToken, onValueChange = { igToken = it }, label = { Text("Instagram Token (override)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Facebook Messenger Page", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = SlateDark)
                    OutlinedTextField(value = fbPageId, onValueChange = { fbPageId = it }, label = { Text("Facebook Page ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fbToken, onValueChange = { fbToken = it }, label = { Text("Page Access Token (override)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onSaveCredentials(
                                credentials.copy(
                                    metaAppId = appId,
                                    metaAppSecret = appSecret,
                                    verifyToken = verifyToken,
                                    graphVersion = graphVersion,
                                    webhookBaseUrl = webhookUrl,
                                    sharedAccessToken = sharedToken,
                                    whatsappWabaId = wabaId,
                                    whatsappPhoneNumberId = waPhoneId,
                                    whatsappAccessToken = waToken,
                                    instagramAccountId = igAccountId,
                                    instagramAccessToken = igToken,
                                    facebookPageId = fbPageId,
                                    facebookPageAccessToken = fbToken
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_meta_credentials_button")
                    ) { Text("Encrypt & Save Credentials") }
                }
            }
        }

        // Meta Developer Setup Checklist
        item { MetaSetupChecklistCard(webhookBaseUrl = webhookUrl) }

        // On-device Notification Auto-Reply
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("On-Device Notification Auto-Reply", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                            Text(
                                if (hasNotifAccess) "Notification Access granted" else "Optional access for automatic replies",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasNotifAccess) LiveGreenText else WarningAmberText
                            )
                        }
                        Switch(
                            checked = settings.masterEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    enableAutoReplyAfterDisclosure = true
                                    showNotificationAccessDisclosure = true
                                } else {
                                    onSetMasterAutoReply(false)
                                }
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            enableAutoReplyAfterDisclosure = false
                            showNotificationAccessDisclosure = true
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Notification Access Settings")
                    }
                    Text(
                        "Android gives the app access to notification contents. Only supported social-app messages with direct-reply actions are processed; message text may be sent to Firebase AI to generate replies. You can skip or revoke access anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    ToggleRow("WhatsApp Auto-Reply", settings.whatsappEnabled) { onSetChannelAutoReply("whatsapp", it) }
                    ToggleRow("Instagram Auto-Reply", settings.instagramEnabled) { onSetChannelAutoReply("instagram", it) }
                    ToggleRow("Facebook Auto-Reply", settings.facebookEnabled) { onSetChannelAutoReply("facebook", it) }
                    ToggleRow("Ignore Group Chats", settings.ignoreGroupChats, onSetIgnoreGroups)
                    Text("Cooldown per customer", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 30, 60).forEach { sec ->
                            FilterChip(selected = settings.cooldownSeconds == sec, onClick = { onSetCooldown(sec) }, label = { Text("${sec}s") })
                        }
                    }
                }
            }
        }

        // Store & Account
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Store & Account", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    Text("Retailer ID: ${account.retailerId}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Text("Email: ${account.ownerEmail}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyFormatter.SUPPORTED_CURRENCIES.forEach { cur ->
                            FilterChip(selected = account.currency.equals(cur, ignoreCase = true), onClick = { onUpdateCurrency(cur) }, label = { Text(cur) })
                        }
                    }
                    OutlinedButton(onClick = onReopenOnboarding, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replay 7-Step Setup Wizard")
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button")) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = ErrorRedText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out", color = ErrorRedText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateDark)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
