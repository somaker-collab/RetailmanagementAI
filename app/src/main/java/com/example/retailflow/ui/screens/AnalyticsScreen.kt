package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.ui.components.StatCardsRow
import com.example.retailflow.ui.components.StatItem
import com.example.retailflow.ui.model.AnalyticsData
import com.example.retailflow.ui.model.AnalyticsRange
import com.example.retailflow.ui.model.CategoryBreakdown
import com.example.retailflow.ui.model.DailyRevenuePoint
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.PurpleText
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted

@Composable
fun AnalyticsScreen(
    currency: String,
    range: AnalyticsRange,
    data: AnalyticsData,
    onRangeChange: (AnalyticsRange) -> Unit
) {
    val clipboard = LocalClipboardManager.current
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
                Text("Analytics", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                IconButton(
                    onClick = {
                        val summary = buildString {
                            appendLine("RetailFlow AI Analytics (${range.label})")
                            appendLine("Revenue: ${CurrencyFormatter.format(data.totalRevenue, currency)}")
                            appendLine("Orders: ${data.orderCount}")
                            appendLine("Average Order: ${CurrencyFormatter.format(data.averageOrderValue, currency)}")
                            appendLine("Customers: ${data.totalCustomers}")
                            appendLine("AI Conversations: ${data.aiHandledConversations} | Human Takeover: ${data.humanHandledConversations}")
                        }
                        clipboard.setText(AnnotatedString(summary))
                    },
                    modifier = Modifier.testTag("export_analytics_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy analytics summary", tint = PrimaryBlue)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsRange.entries.forEach { r ->
                    FilterChip(selected = range == r, onClick = { onRangeChange(r) }, label = { Text(r.label) })
                }
            }
        }

        item {
            StatCardsRow(
                listOf(
                    StatItem("Revenue", CurrencyFormatter.formatCompact(data.totalRevenue, currency), PrimaryBlue),
                    StatItem("Avg Order", CurrencyFormatter.formatCompact(data.averageOrderValue, currency), LiveGreenText)
                )
            )
        }
        item {
            StatCardsRow(
                listOf(
                    StatItem("Orders", data.orderCount.toString(), PrimaryBlue),
                    StatItem("Customers", data.totalCustomers.toString(), PurpleText)
                )
            )
        }

        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Daily Revenue (Last 7 Days)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    Spacer(modifier = Modifier.height(12.dp))
                    DailyRevenueBarChart(points = data.dailyRevenue)
                }
            }
        }

        item {
            BreakdownCard(
                title = "Orders by Status",
                rows = data.ordersByStatus,
                showAmount = false,
                currency = currency
            )
        }
        item {
            BreakdownCard(
                title = "Sales by Platform",
                rows = data.salesByPlatform,
                showAmount = true,
                currency = currency
            )
        }
        item {
            BreakdownCard(
                title = "Top Products",
                rows = data.topProducts,
                showAmount = true,
                currency = currency
            )
        }
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI vs Human Conversations", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    val total = (data.aiHandledConversations + data.humanHandledConversations).coerceAtLeast(1)
                    val aiRatio = data.aiHandledConversations.toFloat() / total.toFloat()
                    Text("AI Handled: ${data.aiHandledConversations}  ·  Human Takeover: ${data.humanHandledConversations}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    LinearProgressIndicator(
                        progress = { aiRatio },
                        color = PrimaryBlue,
                        trackColor = BorderLight,
                        modifier = Modifier.fillMaxWidth().height(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyRevenueBarChart(points: List<DailyRevenuePoint>) {
    val maxVal = (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            val count = points.size.coerceAtLeast(1)
            val slot = size.width / count
            val barWidth = slot * 0.56f
            points.forEachIndexed { idx, p ->
                val ratio = (p.amount / maxVal).toFloat().coerceIn(0f, 1f)
                val barHeight = (size.height - 16f) * ratio
                val left = idx * slot + (slot - barWidth) / 2f
                val top = size.height - barHeight
                drawRoundRect(
                    color = if (p.amount > 0) PrimaryBlue else BorderLight,
                    topLeft = Offset(left, if (barHeight < 6f) size.height - 6f else top),
                    size = Size(barWidth, barHeight.coerceAtLeast(6f)),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { p ->
                Text(p.label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
            }
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    rows: List<CategoryBreakdown>,
    showAmount: Boolean,
    currency: String
) {
    Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
            if (rows.isEmpty()) {
                Text("No data in selected date range.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            } else {
                val maxMetric = rows.maxOfOrNull { if (showAmount) it.amount else it.count.toDouble() }?.coerceAtLeast(1.0) ?: 1.0
                rows.forEach { r ->
                    val value = if (showAmount) CurrencyFormatter.format(r.amount, currency) else "${r.count}"
                    val ratio = ((if (showAmount) r.amount else r.count.toDouble()) / maxMetric).toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.label, style = MaterialTheme.typography.bodySmall, color = SlateDark)
                            Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = PrimaryBlue)
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = PrimaryBlue,
                            trackColor = BorderLight,
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                    }
                }
            }
        }
    }
}
