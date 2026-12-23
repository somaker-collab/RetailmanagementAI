package com.example.retailflow.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "retailers",
    indices = [Index(value = ["owner_email"], unique = true)]
)
data class RetailerAccountEntity(
    @PrimaryKey @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "owner_email") val ownerEmail: String,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    @ColumnInfo(name = "business_name") val businessName: String,
    val category: String = "",
    val location: String = "",
    val currency: String = "NPR",
    @ColumnInfo(name = "onboarding_step") val onboardingStep: Int = 1,
    @ColumnInfo(name = "onboarding_completed") val onboardingCompleted: Boolean = false,
    @ColumnInfo(name = "ai_active") val aiActive: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(tableName = "business_profiles")
data class BusinessProfileEntity(
    @PrimaryKey @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "business_name") val businessName: String = "",
    val description: String = "",
    val location: String = "",
    @ColumnInfo(name = "opening_hours") val openingHours: String = "9:00 AM - 8:00 PM",
    val phone: String = "",
    @ColumnInfo(name = "delivery_areas") val deliveryAreas: String = "",
    @ColumnInfo(name = "delivery_charge") val deliveryCharge: Double = 100.0,
    @ColumnInfo(name = "payment_methods") val paymentMethods: String = "Cash on Delivery, eSewa, Khalti",
    @ColumnInfo(name = "return_policy") val returnPolicy: String = "",
    @ColumnInfo(name = "exchange_policy") val exchangePolicy: String = "",
    @ColumnInfo(name = "refund_policy") val refundPolicy: String = "",
    val faqs: String = "",
    @ColumnInfo(name = "ai_instructions") val aiInstructions: String = DEFAULT_AI_INSTRUCTIONS,
    @ColumnInfo(name = "ai_active") val aiActive: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: String
) {
    companion object {
        const val DEFAULT_AI_INSTRUCTIONS =
            "You are the official AI assistant of this store. Respond politely and naturally. " +
                "Always reply in the language used by the customer (English, Nepali, or mixed Nepali-English). " +
                "Recommend products based on customer needs. Never invent product prices, stock, or discounts. " +
                "Check product availability before accepting orders and ask for missing order details one at a time."
    }
}

@Entity(
    tableName = "products",
    indices = [Index(value = ["retailer_id", "archived"]), Index(value = ["retailer_id", "category"])]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "selling_price") val sellingPrice: Double,
    @ColumnInfo(name = "original_price") val originalPrice: Double = 0.0,
    @ColumnInfo(name = "discount_price") val discountPrice: Double = 0.0,
    val category: String = "General",
    val sku: String = "",
    val stock: Int = 0,
    val sizes: String = "",
    val colours: String = "",
    val variants: String = "",
    val available: Boolean = true,
    val archived: Boolean = false,
    @ColumnInfo(name = "image_path") val imagePath: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
) {
    val effectivePrice: Double
        get() = if (discountPrice > 0.0 && discountPrice < sellingPrice) discountPrice else sellingPrice
}

@Entity(
    tableName = "customers",
    indices = [Index(value = ["retailer_id", "platform", "contact"])]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    val name: String,
    val platform: String,
    val contact: String,
    val address: String = "",
    @ColumnInfo(name = "order_count") val orderCount: Int = 0,
    @ColumnInfo(name = "total_spent") val totalSpent: Double = 0.0,
    @ColumnInfo(name = "last_message_at") val lastMessageAt: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "conversations",
    indices = [Index(value = ["retailer_id", "platform", "customer_contact"])]
)
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "customer_id") val customerId: Long,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "customer_contact") val customerContact: String,
    val platform: String,
    @ColumnInfo(name = "last_message") val lastMessage: String = "",
    @ColumnInfo(name = "last_message_at") val lastMessageAt: String = "",
    @ColumnInfo(name = "unread_count") val unreadCount: Int = 0,
    @ColumnInfo(name = "ai_paused") val aiPaused: Boolean = false,
    @ColumnInfo(name = "human_takeover") val humanTakeover: Boolean = false,
    @ColumnInfo(name = "draft_product_id") val draftProductId: Long? = null,
    @ColumnInfo(name = "draft_size") val draftSize: String = "",
    @ColumnInfo(name = "draft_colour") val draftColour: String = "",
    @ColumnInfo(name = "draft_qty") val draftQty: Int = 1,
    @ColumnInfo(name = "draft_name") val draftName: String = "",
    @ColumnInfo(name = "draft_address") val draftAddress: String = "",
    @ColumnInfo(name = "awaiting_confirm") val awaitingConfirm: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "messages",
    indices = [Index(value = ["retailer_id", "conversation_id"]), Index(value = ["retailer_id", "external_id"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "conversation_id") val conversationId: Long,
    @ColumnInfo(name = "sender_role") val senderRole: String, // "customer", "ai", "agent"
    val text: String,
    val platform: String,
    @ColumnInfo(name = "delivery_status") val deliveryStatus: String = "Delivered",
    @ColumnInfo(name = "external_id") val externalId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "orders",
    indices = [
        Index(value = ["retailer_id", "id"]),
        Index(value = ["order_number"], unique = true),
        Index(value = ["tracking_token"]),
        Index(value = ["retailer_id", "idempotency_key"])
    ]
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "order_number") val orderNumber: String,
    @ColumnInfo(name = "customer_id") val customerId: Long = 0,
    @ColumnInfo(name = "customer_name") val customerName: String = "",
    @ColumnInfo(name = "customer_contact") val customerContact: String = "",
    val platform: String = "Dashboard",
    @ColumnInfo(name = "product_id") val productId: Long? = null,
    @ColumnInfo(name = "product_summary") val productSummary: String,
    val variant: String = "",
    val quantity: Int = 1,
    val subtotal: Double = 0.0,
    @ColumnInfo(name = "delivery_fee") val deliveryFee: Double = 0.0,
    @ColumnInfo(name = "total_amount") val totalAmount: Double = 0.0,
    val currency: String = "NPR",
    @ColumnInfo(name = "delivery_address") val deliveryAddress: String = "",
    @ColumnInfo(name = "payment_status") val paymentStatus: String = "Unpaid (COD)",
    val status: String = "Pending confirmation",
    @ColumnInfo(name = "reject_reason") val rejectReason: String = "",
    @ColumnInfo(name = "tracking_token") val trackingToken: String = "",
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String = "",
    val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "order_status_history",
    indices = [Index(value = ["retailer_id", "order_id"])]
)
data class OrderStatusHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "order_id") val orderId: Long,
    val status: String,
    val note: String = "",
    @ColumnInfo(name = "changed_by") val changedBy: String = "Retailer",
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "notification_logs",
    indices = [Index(value = ["retailer_id", "order_id"])]
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    @ColumnInfo(name = "order_id") val orderId: Long? = null,
    val channel: String,
    val recipient: String,
    val message: String,
    val status: String, // "Sent", "Queued", "Failed", "Simulated"
    val detail: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "retailer_knowledge",
    indices = [Index(value = ["retailer_id", "updated_at"])]
)
data class KnowledgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    val title: String,
    val content: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "channel_events",
    indices = [Index(value = ["retailer_id", "received_at"])]
)
data class ChannelEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "retailer_id") val retailerId: String,
    val channel: String,
    @ColumnInfo(name = "external_id") val externalId: String = "",
    val sender: String = "",
    val message: String = "",
    val reply: String = "",
    @ColumnInfo(name = "received_at") val receivedAt: String,
    val processed: Boolean = false,
    @ColumnInfo(name = "delivery_status") val deliveryStatus: String = ""
)
