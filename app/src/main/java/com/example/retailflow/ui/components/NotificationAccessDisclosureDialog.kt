package com.example.retailflow.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun NotificationAccessDisclosureDialog(
    onDismiss: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About Notification Access") },
        text = {
            Text(
                "Android lets RetailFlow read notification contents while access is enabled. " +
                    "The auto-reply service filters for direct-reply notifications from WhatsApp, " +
                    "Instagram, and Facebook Messenger. Sender names and message text from those " +
                    "notifications may be sent to Firebase AI to generate a reply. When auto-reply " +
                    "is enabled, that reply may be sent to the customer. This feature is optional; " +
                    "you can decline or revoke access anytime in Android Settings."
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now")
            }
        }
    )
}
