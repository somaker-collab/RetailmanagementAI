package com.example.retailflow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.ConnectionHealthStatus
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.MetaIntegrationConstants
import com.example.retailflow.data.PlatformHealthSnapshot
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedBg
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenBg
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.SurfaceMuted
import com.example.retailflow.ui.theme.WarningAmberBg
import com.example.retailflow.ui.theme.WarningAmberText

@Composable
fun MetaHealthCard(
    title: String,
    platform: String,
    health: PlatformHealthSnapshot,
    isRunningDiagnostic: Boolean,
    isConfigured: Boolean,
    onRunDiagnostics: () -> Unit,
    onSendTestMessage: (recipient: String, message: String) -> Unit,
    onDisconnect: () -> Unit
) {
    var showTestBox by remember { mutableStateOf(false) }
    var testRecipient by remember { mutableStateOf("") }
    var testMessage by remember { mutableStateOf("RetailFlow AI diagnostic test message.") }
    var testError by remember { mutableStateOf("") }
    var confirmDisconnect by remember { mutableStateOf(false) }

    val (badgeBg, badgeFg) = when (health.status) {
        ConnectionHealthStatus.CONNECTED -> LiveGreenBg to LiveGreenText
        ConnectionHealthStatus.ACTION_REQUIRED,
        ConnectionHealthStatus.WEBHOOK_NOT_VERIFIED -> WarningAmberBg to WarningAmberText
        ConnectionHealthStatus.PERMISSION_MISSING,
        ConnectionHealthStatus.TOKEN_EXPIRED,
        ConnectionHealthStatus.MESSAGE_DELIVERY_FAILED -> ErrorRedBg to ErrorRedText
        ConnectionHealthStatus.DISCONNECTED -> SurfaceMuted to SlateMuted
    }

    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                PillBadge(text = health.status.label, backgroundColor = badgeBg, contentColor = badgeFg)
            }

            if (health.accountIdentity.isNotBlank()) {
                HealthRow("Verified Account", health.accountIdentity)
            }
            HealthRow("Token Validity", health.tokenValidity)
            HealthRow("Permissions", health.permissionsStatus)
            HealthRow("Webhook", health.webhookStatus)
            if (health.lastIncomingAt.isNotBlank()) {
                HealthRow("Last Incoming", DateTimeUtils.formatDisplay(health.lastIncomingAt))
            }
            if (health.lastOutgoingAt.isNotBlank()) {
                HealthRow("Last Outgoing", DateTimeUtils.formatDisplay(health.lastOutgoingAt))
            }
            if (health.lastCheckedAt.isNotBlank()) {
                HealthRow("Last Checked", DateTimeUtils.formatDisplay(health.lastCheckedAt))
            }

            if (health.lastError.isNotBlank()) {
                Surface(color = ErrorRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = health.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRedText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (health.checks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    health.checks.forEach { c ->
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (c.passed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (c.passed) LiveGreenText else ErrorRedText,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Column {
                                Text("${c.name}: ${c.detail}", style = MaterialTheme.typography.bodySmall, color = SlateDark)
                                if (!c.passed && c.recommendation.isNotBlank()) {
                                    Text(c.recommendation, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRunDiagnostics,
                    enabled = !isRunningDiagnostic,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_integration_$platform")
                ) {
                    if (isRunningDiagnostic) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = CardSurface, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Outlined.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Integration")
                    }
                }
                if (isConfigured) {
                    OutlinedButton(
                        onClick = { showTestBox = !showTestBox },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Test Send") }
                }
            }

            if (showTestBox) {
                Surface(color = SurfaceMuted, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Controlled Test Send (${if (platform == "whatsapp") "E.164 phone" else "recipient PSID/IGSID"})",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateDark
                        )
                        if (testError.isNotBlank()) {
                            Text(testError, style = MaterialTheme.typography.bodySmall, color = ErrorRedText)
                        }
                        OutlinedTextField(
                            value = testRecipient,
                            onValueChange = { testRecipient = it; testError = "" },
                            label = { Text("Test Recipient ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = testMessage,
                            onValueChange = { testMessage = it; testError = "" },
                            label = { Text("Message") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                when {
                                    testRecipient.isBlank() -> testError = "Enter a valid recipient ID or phone number."
                                    testMessage.isBlank() -> testError = "Enter a test message to send."
                                    else -> {
                                        onSendTestMessage(testRecipient.trim(), testMessage.trim())
                                        showTestBox = false
                                        testError = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Explicit Test")
                        }
                    }
                }
            }

            if (isConfigured) {
                TextButton(
                    onClick = { confirmDisconnect = true },
                    modifier = Modifier.testTag("disconnect_$platform")
                ) {
                    Text("Disconnect & Wipe Encrypted Tokens", color = ErrorRedText)
                }
            }
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect $title?") },
            text = { Text("This will remove the saved IDs and permanently wipe encrypted access tokens for this channel from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDisconnect = false
                        onDisconnect()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRedText)
                ) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun MetaSetupChecklistCard(webhookBaseUrl: String) {
    val activeBase = webhookBaseUrl.trim().trimEnd('/').ifBlank { MetaIntegrationConstants.SHARED_APP_URL }
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Meta Developer Dashboard Checklist", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
            Text("Webhook Callback URLs (configure HTTPS backend):", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
            Text("• WhatsApp: $activeBase/webhooks/whatsapp", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
            Text("• Instagram: $activeBase/webhooks/instagram", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
            Text("• Facebook: $activeBase/webhooks/facebook", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Required Permissions (Meta App Review):", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
            Text("• WhatsApp: ${MetaIntegrationConstants.WHATSAPP_PERMISSIONS.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = SlateDark)
            Text("• Instagram: ${MetaIntegrationConstants.INSTAGRAM_PERMISSIONS.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = SlateDark)
            Text("• Facebook: ${MetaIntegrationConstants.FACEBOOK_PERMISSIONS.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = SlateDark)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "App-side safeguards active: AES-256-GCM Keystore token encryption, Authorization Bearer header, HMAC-SHA256 webhook verifier utility, SSRF-guarded HTTPS challenge probe. External HTTPS webhook hosting and Meta Business Verification must be completed in Meta Developer Dashboard.",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
        }
    }
}

@Composable
private fun HealthRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = SlateDark,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
