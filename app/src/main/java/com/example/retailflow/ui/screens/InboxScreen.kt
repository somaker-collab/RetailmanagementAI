package com.example.retailflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.ConversationEntity
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.MessageEntity
import com.example.retailflow.data.OrderEntity
import com.example.retailflow.ui.components.AiStatusPill
import com.example.retailflow.ui.components.PlatformPill
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CanvasBackground
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.PrimaryBlueSoft
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.WarningAmberText

@Composable
fun InboxScreen(
    conversations: List<ConversationEntity>,
    orders: List<OrderEntity>,
    selectedConversationId: Long?,
    messages: List<MessageEntity>,
    isSending: Boolean,
    onSelectConversation: (Long?) -> Unit,
    onSendManualReply: (Long, String) -> Unit,
    onGenerateAiReply: (Long) -> Unit,
    onToggleAiPause: (Long, Boolean, Boolean) -> Unit,
    onSimulateChat: (String, String, String) -> Unit
) {
    val activeConv = conversations.firstOrNull { it.id == selectedConversationId }
    if (activeConv != null) {
        ConversationThreadView(
            conversation = activeConv,
            messages = messages,
            linkedOrders = orders.filter { it.customerContact == activeConv.customerContact },
            isSending = isSending,
            onBack = { onSelectConversation(null) },
            onSendManualReply = { text -> onSendManualReply(activeConv.id, text) },
            onGenerateAiReply = { onGenerateAiReply(activeConv.id) },
            onToggleAiPause = { paused, takeover -> onToggleAiPause(activeConv.id, paused, takeover) }
        )
        return
    }

    var platformFilter by remember { mutableStateOf("All") }
    var showTestDialog by remember { mutableStateOf(false) }

    val filtered = remember(conversations, platformFilter) {
        if (platformFilter == "All") conversations
        else conversations.filter { it.platform.equals(platformFilter, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Unified Inbox",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = SlateDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "WhatsApp", "Instagram", "Facebook").forEach { plat ->
                        FilterChip(
                            selected = platformFilter == plat,
                            onClick = { platformFilter = plat },
                            label = { Text(plat) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyCard("No conversations yet. Grant Notification Access in Settings or tap the + button to simulate a WhatsApp, Instagram, or Facebook customer message.")
                }
            } else {
                items(filtered, key = { it.id }) { conv ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectConversation(conv.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.customerName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SlateDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (conv.unreadCount > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(PrimaryBlue)
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = conv.unreadCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                PlatformPill(conv.platform)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = conv.lastMessage.ifBlank { "No messages" },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(DateTimeUtils.formatDisplay(conv.lastMessageAt), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                AiStatusPill(
                                    active = !conv.aiPaused && !conv.humanTakeover,
                                    pausedLabel = if (conv.humanTakeover) "Human Takeover" else "AI Paused"
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showTestDialog = true },
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("simulate_chat_fab")
        ) {
            Icon(Icons.Outlined.AddComment, contentDescription = "Simulate incoming social message")
        }
    }

    if (showTestDialog) {
        var plat by remember { mutableStateOf("whatsapp") }
        var sender by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTestDialog = false },
            title = { Text("Simulate Social Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dialogError.isNotBlank()) Text(dialogError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("whatsapp", "instagram", "facebook").forEach { p ->
                            FilterChip(selected = plat == p, onClick = { plat = p }, label = { Text(p.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    OutlinedTextField(value = sender, onValueChange = { sender = it; dialogError = "" }, label = { Text("Customer Name *") }, singleLine = true)
                    OutlinedTextField(value = msg, onValueChange = { msg = it; dialogError = "" }, label = { Text("Message (EN / Nepali) *") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (sender.isBlank() || msg.isBlank()) {
                            dialogError = "Enter both a customer name and message."
                        } else {
                            onSimulateChat(plat, sender.trim(), msg.trim())
                            showTestDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) { Text("Send & Run AI") }
            },
            dismissButton = { TextButton(onClick = { showTestDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ConversationThreadView(
    conversation: ConversationEntity,
    messages: List<MessageEntity>,
    linkedOrders: List<OrderEntity>,
    isSending: Boolean,
    onBack: () -> Unit,
    onSendManualReply: (String) -> Unit,
    onGenerateAiReply: () -> Unit,
    onToggleAiPause: (Boolean, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var input by remember { mutableStateOf("") }
    var showInfo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBackground)
    ) {
        Surface(color = CardSurface, border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to inbox", tint = SlateDark)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(conversation.customerName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlatformPill(conversation.platform)
                        AiStatusPill(!conversation.aiPaused && !conversation.humanTakeover, pausedLabel = "AI Paused")
                    }
                }
                IconButton(onClick = {
                    val pause = !(conversation.aiPaused || conversation.humanTakeover)
                    onToggleAiPause(pause, pause)
                }) {
                    Icon(
                        imageVector = if (conversation.aiPaused || conversation.humanTakeover) Icons.Outlined.PlayCircle else Icons.Outlined.PauseCircle,
                        contentDescription = "Pause or resume AI",
                        tint = if (conversation.aiPaused || conversation.humanTakeover) WarningAmberText else PrimaryBlue
                    )
                }
                IconButton(onClick = { showInfo = true }) {
                    Icon(Icons.Outlined.Info, contentDescription = "Customer & order info", tint = SlateMuted)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { m ->
                val isCustomer = m.senderRole == "customer"
                val align = if (isCustomer) Alignment.Start else Alignment.End
                val bg = when (m.senderRole) {
                    "customer" -> CardSurface
                    "ai" -> PrimaryBlueSoft
                    else -> PrimaryBlue
                }
                val fg = if (m.senderRole == "agent") Color.White else SlateDark
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                    Surface(
                        color = bg,
                        border = if (isCustomer) BorderStroke(1.dp, BorderLight) else null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = when (m.senderRole) {
                                    "ai" -> "AI Assistant"
                                    "agent" -> "You (Human)"
                                    else -> conversation.customerName
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (m.senderRole == "agent") Color.White.copy(alpha = 0.85f) else PrimaryBlue
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(m.text, style = MaterialTheme.typography.bodyMedium, color = fg)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = DateTimeUtils.formatDisplay(m.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (m.senderRole == "agent") Color.White.copy(alpha = 0.75f) else SlateMuted
                            )
                        }
                    }
                }
            }
        }

        Surface(color = CardSurface, border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onGenerateAiReply,
                    enabled = !isSending,
                    modifier = Modifier.testTag("generate_ai_reply_button")
                ) {
                    if (isSending) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    else Icon(Icons.Outlined.AutoAwesome, contentDescription = "Generate AI reply", tint = PrimaryBlue)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Reply manually (pauses AI)...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            onSendManualReply(input)
                            input = ""
                        }
                    },
                    enabled = !isSending && input.isNotBlank(),
                    modifier = Modifier.testTag("send_manual_reply_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send reply", tint = PrimaryBlue)
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(conversation.customerName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Platform: ${conversation.platform.replaceFirstChar { it.uppercase() }}")
                    Text("Contact: ${conversation.customerContact}")
                    Text("AI Status: ${if (conversation.aiPaused || conversation.humanTakeover) "Paused / Human Takeover" else "Active"}")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Linked Orders (${linkedOrders.size})", fontWeight = FontWeight.Bold)
                    if (linkedOrders.isEmpty()) Text("No orders yet.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    linkedOrders.forEach { o ->
                        Text("• ${o.orderNumber} — ${CurrencyFormatter.format(o.totalAmount, o.currency)} (${o.status})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Close") } }
        )
    }
}
