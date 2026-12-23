package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.ui.components.AiStatusPill
import com.example.retailflow.ui.components.OrderStatusPill
import com.example.retailflow.ui.components.PlatformPill
import com.example.retailflow.ui.components.StatCardsRow
import com.example.retailflow.ui.components.StatItem
import com.example.retailflow.ui.model.AppDestination
import com.example.retailflow.ui.model.DashboardMetrics
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.PurpleText
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.WarningAmberText

@Composable
fun DashboardScreen(
    currency: String,
    metrics: DashboardMetrics,
    aiActive: Boolean,
    onNavigate: (AppDestination) -> Unit,
    onOpenConversation: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Overview",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = SlateDark
                    )
                    Text(
                        text = "Live store metrics updated automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
                AiStatusPill(active = aiActive, pausedLabel = "AI Paused")
            }
        }

        // Row 1: Revenue
        item {
            StatCardsRow(
                listOf(
                    StatItem(
                        label = "Total Revenue",
                        value = CurrencyFormatter.formatCompact(metrics.totalRevenue, currency),
                        accent = PrimaryBlue,
                        icon = Icons.Outlined.Payments
                    ),
                    StatItem(
                        label = "Today's Revenue",
                        value = CurrencyFormatter.formatCompact(metrics.todayRevenue, currency),
                        accent = LiveGreenText,
                        icon = Icons.Outlined.Payments
                    )
                )
            )
        }

        // Row 2: Orders Overview
        item {
            StatCardsRow(
                listOf(
                    StatItem("Total Orders", metrics.totalOrders.toString(), PrimaryBlue, Icons.Outlined.ReceiptLong),
                    StatItem("Pending", metrics.pendingOrders.toString(), WarningAmberText, Icons.Outlined.HourglassTop)
                )
            )
        }

        // Row 3: Order Fulfillment
        item {
            StatCardsRow(
                listOf(
                    StatItem("Accepted", metrics.acceptedOrders.toString(), PurpleText, Icons.Outlined.LocalShipping),
                    StatItem("Delivered", metrics.deliveredOrders.toString(), LiveGreenText, Icons.Outlined.CheckCircle)
                )
            )
        }

        // Row 4: Catalog
        item {
            StatCardsRow(
                listOf(
                    StatItem("Total Products", metrics.totalProducts.toString(), PrimaryBlue, Icons.Outlined.Inventory2),
                    StatItem(
                        "Low Stock (≤5)",
                        metrics.lowStockProducts.toString(),
                        if (metrics.lowStockProducts > 0) ErrorRedText else SlateMuted,
                        Icons.Outlined.WarningAmber
                    )
                )
            )
        }

        // Row 5: Messaging & AI
        item {
            StatCardsRow(
                listOf(
                    StatItem("Unread Messages", metrics.unreadMessages.toString(), WarningAmberText, Icons.Outlined.MarkChatUnread),
                    StatItem("AI Conversations", metrics.aiConversations.toString(), LiveGreenText, Icons.Outlined.AutoAwesome)
                )
            )
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onNavigate(AppDestination.Products) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_add_product_shortcut")
                ) { Text("Products", color = SlateDark) }
                OutlinedButton(
                    onClick = { onNavigate(AppDestination.AiAssistant) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderLight),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_ai_shortcut")
                ) { Text("AI Studio") }
                OutlinedButton(
                    onClick = { onNavigate(AppDestination.Analytics) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_analytics_shortcut")
                ) { Text("Analytics", color = SlateDark) }
            }
        }

        // Recent Orders
        item {
            SectionHeaderRow("Recent Orders") { onNavigate(AppDestination.Orders) }
        }
        if (metrics.recentOrders.isEmpty()) {
            item {
                EmptyCard("No orders yet. Add products and connect channels or place a test order to see live updates here.")
            }
        } else {
            items(metrics.recentOrders, key = { "ord-${it.id}" }) { order ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(AppDestination.Orders) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.orderNumber} · ${order.customerName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SlateDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${order.productSummary} x${order.quantity} · ${CurrencyFormatter.format(order.totalAmount, order.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OrderStatusPill(status = order.status)
                    }
                }
            }
        }

        // Recent Conversations
        item {
            SectionHeaderRow("Recent Conversations") { onNavigate(AppDestination.Inbox) }
        }
        if (metrics.recentConversations.isEmpty()) {
            item {
                EmptyCard("No customer conversations yet. Test your AI in the AI Studio or connect WhatsApp, Instagram & Facebook.")
            }
        } else {
            items(metrics.recentConversations, key = { "conv-${it.id}" }) { conv ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConversation(conv.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = conv.customerName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SlateDark,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            PlatformPill(conv.platform)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = conv.lastMessage.ifBlank { "No messages" },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateTimeUtils.formatDisplay(conv.lastMessageAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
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
}

@Composable
private fun SectionHeaderRow(title: String, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = SlateDark
        )
        TextButton(onClick = onSeeAll) {
            Text("View all", color = PrimaryBlue)
        }
    }
}

@Composable
fun EmptyCard(text: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
        }
    }
}
