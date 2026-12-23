package com.example.retailflow.ui.model

import com.example.retailflow.data.ConversationEntity
import com.example.retailflow.data.OrderEntity

val ORDER_STATUSES = listOf(
    "Pending confirmation",
    "Accepted",
    "Rejected",
    "Processing",
    "Ready for dispatch",
    "Shipped",
    "Out for delivery",
    "Delivered",
    "Cancelled"
)

val SOCIAL_PLATFORMS = listOf("whatsapp", "instagram", "facebook")

enum class AppDestination(val route: String, val label: String) {
    Dashboard("dashboard", "Dashboard"),
    Inbox("inbox", "Messages"),
    Products("products", "Products"),
    Orders("orders", "Orders"),
    AiAssistant("ai_assistant", "AI Assistant"),
    Customers("customers", "Customers"),
    Analytics("analytics", "Analytics"),
    Settings("settings", "Settings")
}

enum class AnalyticsRange(val label: String, val days: Int?) {
    Last7("7 Days", 7),
    Last30("30 Days", 30),
    All("All Time", null)
}

data class DashboardMetrics(
    val totalRevenue: Double = 0.0,
    val todayRevenue: Double = 0.0,
    val totalOrders: Int = 0,
    val pendingOrders: Int = 0,
    val acceptedOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val totalProducts: Int = 0,
    val lowStockProducts: Int = 0,
    val unreadMessages: Int = 0,
    val aiConversations: Int = 0,
    val recentOrders: List<OrderEntity> = emptyList(),
    val recentConversations: List<ConversationEntity> = emptyList()
)

data class DailyRevenuePoint(
    val label: String,
    val amount: Double
)

data class CategoryBreakdown(
    val label: String,
    val count: Int,
    val amount: Double = 0.0
)

data class AnalyticsData(
    val totalRevenue: Double = 0.0,
    val averageOrderValue: Double = 0.0,
    val orderCount: Int = 0,
    val totalCustomers: Int = 0,
    val aiHandledConversations: Int = 0,
    val humanHandledConversations: Int = 0,
    val dailyRevenue: List<DailyRevenuePoint> = emptyList(),
    val ordersByStatus: List<CategoryBreakdown> = emptyList(),
    val salesByPlatform: List<CategoryBreakdown> = emptyList(),
    val topProducts: List<CategoryBreakdown> = emptyList()
)

data class SandboxMessage(
    val id: Long,
    val sender: String, // "customer" or "ai" or "system"
    val text: String,
    val actionBadge: String = ""
)

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data object Unauthenticated : AuthUiState
    data class Authenticated(
        val retailerId: String,
        val onboardingCompleted: Boolean
    ) : AuthUiState
}

data class AiSandboxState(
    val isLoading: Boolean = false,
    val messages: List<SandboxMessage> = emptyList(),
    val error: String = ""
)
