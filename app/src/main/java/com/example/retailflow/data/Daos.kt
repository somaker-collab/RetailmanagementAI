package com.example.retailflow.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RetailerDao {
    @Query("SELECT * FROM retailers WHERE owner_email = :email LIMIT 1")
    suspend fun findByEmail(email: String): RetailerAccountEntity?

    @Query("SELECT * FROM retailers WHERE retailer_id = :retailerId LIMIT 1")
    suspend fun findById(retailerId: String): RetailerAccountEntity?

    @Query("SELECT * FROM retailers WHERE retailer_id = :retailerId LIMIT 1")
    fun observeById(retailerId: String): Flow<RetailerAccountEntity?>

    @Query("SELECT COUNT(*) FROM retailers")
    fun observeRetailerCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRetailer(retailer: RetailerAccountEntity)

    @Query("UPDATE retailers SET password_hash = :hash WHERE owner_email = :email")
    suspend fun updatePasswordHash(email: String, hash: String): Int

    @Query(
        "UPDATE retailers SET business_name = :name, category = :category, location = :location, " +
            "currency = :currency WHERE retailer_id = :retailerId"
    )
    suspend fun updateSummary(
        retailerId: String,
        name: String,
        category: String,
        location: String,
        currency: String
    )

    @Query(
        "UPDATE retailers SET onboarding_step = :step, onboarding_completed = :completed, ai_active = :aiActive " +
            "WHERE retailer_id = :retailerId"
    )
    suspend fun updateOnboarding(
        retailerId: String,
        step: Int,
        completed: Boolean,
        aiActive: Boolean
    )

    @Query("UPDATE retailers SET ai_active = :active WHERE retailer_id = :retailerId")
    suspend fun updateAiActive(retailerId: String, active: Boolean)
}

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profiles WHERE retailer_id = :retailerId LIMIT 1")
    fun observeProfile(retailerId: String): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profiles WHERE retailer_id = :retailerId LIMIT 1")
    suspend fun getProfile(retailerId: String): BusinessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: BusinessProfileEntity)
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE retailer_id = :retailerId ORDER BY archived ASC, updated_at DESC")
    fun observeProducts(retailerId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE retailer_id = :retailerId AND archived = 0 ORDER BY name ASC")
    suspend fun getActiveProducts(retailerId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE retailer_id = :retailerId AND id = :id LIMIT 1")
    suspend fun findById(retailerId: String, id: Long): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE retailer_id = :retailerId AND id = :id")
    suspend fun deleteProduct(retailerId: String, id: Long): Int

    @Query("UPDATE products SET archived = :archived, updated_at = :now WHERE retailer_id = :retailerId AND id = :id")
    suspend fun setArchived(retailerId: String, id: Long, archived: Boolean, now: String)

    @Query("UPDATE products SET available = :available, updated_at = :now WHERE retailer_id = :retailerId AND id = :id")
    suspend fun setAvailable(retailerId: String, id: Long, available: Boolean, now: String)

    @Query("UPDATE products SET stock = stock - :delta, updated_at = :now WHERE retailer_id = :retailerId AND id = :id AND stock >= :delta")
    suspend fun decrementStockIfAvailable(retailerId: String, id: Long, delta: Int, now: String): Int

    @Query("UPDATE products SET stock = stock + :delta, updated_at = :now WHERE retailer_id = :retailerId AND id = :id")
    suspend fun incrementStock(retailerId: String, id: Long, delta: Int, now: String): Int

    @Query("UPDATE products SET stock = MAX(0, stock + :delta), updated_at = :now WHERE retailer_id = :retailerId AND id = :id AND stock + :delta >= 0")
    suspend fun adjustStockSafe(retailerId: String, id: Long, delta: Int, now: String): Int
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE retailer_id = :retailerId ORDER BY last_message_at DESC, id DESC")
    fun observeCustomers(retailerId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE retailer_id = :retailerId AND platform = :platform AND contact = :contact LIMIT 1")
    suspend fun findByPlatformAndContact(retailerId: String, platform: String, contact: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE retailer_id = :retailerId AND id = :id LIMIT 1")
    suspend fun findById(retailerId: String, id: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET order_count = order_count + 1, total_spent = total_spent + :amount, address = CASE WHEN :address != '' THEN :address ELSE address END, name = CASE WHEN :name != '' THEN :name ELSE name END WHERE retailer_id = :retailerId AND id = :customerId")
    suspend fun recordOrder(retailerId: String, customerId: Long, amount: Double, address: String, name: String)

    @Query("DELETE FROM customers WHERE retailer_id = :retailerId AND id = :id")
    suspend fun deleteCustomer(retailerId: String, id: Long): Int
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE retailer_id = :retailerId ORDER BY updated_at DESC, id DESC")
    fun observeConversations(retailerId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE retailer_id = :retailerId AND platform = :platform AND customer_contact = :contact LIMIT 1")
    suspend fun findByPlatformAndContact(retailerId: String, platform: String, contact: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE retailer_id = :retailerId AND id = :id LIMIT 1")
    suspend fun findById(retailerId: String, id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET unread_count = 0 WHERE retailer_id = :retailerId AND id = :id")
    suspend fun clearUnread(retailerId: String, id: Long)

    @Query("UPDATE conversations SET ai_paused = :paused, human_takeover = :takeover WHERE retailer_id = :retailerId AND id = :id")
    suspend fun setAiControl(retailerId: String, id: Long, paused: Boolean, takeover: Boolean)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE retailer_id = :retailerId AND conversation_id = :conversationId ORDER BY id ASC")
    fun observeMessages(retailerId: String, conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE retailer_id = :retailerId AND conversation_id = :conversationId ORDER BY id DESC LIMIT :limit")
    suspend fun getRecentMessages(retailerId: String, conversationId: Long, limit: Int = 20): List<MessageEntity>

    @Query("SELECT id FROM messages WHERE retailer_id = :retailerId AND external_id = :externalId AND external_id != '' LIMIT 1")
    suspend fun findByExternalId(retailerId: String, externalId: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMessage(message: MessageEntity): Long
}

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId ORDER BY id DESC")
    fun observeOrders(retailerId: String): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId ORDER BY id DESC")
    suspend fun getOrdersSnapshot(retailerId: String): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId AND id = :orderId LIMIT 1")
    suspend fun findById(retailerId: String, orderId: Long): OrderEntity?

    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId AND UPPER(order_number) = UPPER(:orderNumber) LIMIT 1")
    suspend fun findByOrderNumber(retailerId: String, orderNumber: String): OrderEntity?

    @Query("SELECT * FROM orders WHERE tracking_token = :token LIMIT 1")
    suspend fun findByTrackingToken(token: String): OrderEntity?

    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId AND customer_contact = :contact ORDER BY id DESC LIMIT 10")
    suspend fun findByCustomerContact(retailerId: String, contact: String): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE retailer_id = :retailerId AND idempotency_key = :key AND idempotency_key != '' LIMIT 1")
    suspend fun findByIdempotencyKey(retailerId: String, key: String): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrder(order: OrderEntity): Long

    @Query("UPDATE orders SET status = :status, reject_reason = :reason, updated_at = :now WHERE retailer_id = :retailerId AND id = :orderId")
    suspend fun updateStatus(retailerId: String, orderId: Long, status: String, reason: String, now: String): Int

    @Query("UPDATE orders SET payment_status = :paymentStatus, updated_at = :now WHERE retailer_id = :retailerId AND id = :orderId")
    suspend fun updatePaymentStatus(retailerId: String, orderId: Long, paymentStatus: String, now: String)

    @Query("SELECT COALESCE(MAX(id), 0) FROM orders")
    suspend fun maxOrderId(): Long
}

@Dao
interface OrderHistoryDao {
    @Query("SELECT * FROM order_status_history WHERE retailer_id = :retailerId AND order_id = :orderId ORDER BY id DESC")
    fun observeHistory(retailerId: String, orderId: Long): Flow<List<OrderStatusHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: OrderStatusHistoryEntity)
}

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notification_logs WHERE retailer_id = :retailerId ORDER BY id DESC LIMIT 100")
    fun observeLogs(retailerId: String): Flow<List<NotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(log: NotificationLogEntity)
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM retailer_knowledge WHERE retailer_id = :retailerId ORDER BY updated_at DESC")
    fun observeKnowledge(retailerId: String): Flow<List<KnowledgeEntity>>

    @Query("SELECT * FROM retailer_knowledge WHERE retailer_id = :retailerId ORDER BY updated_at DESC")
    suspend fun getKnowledge(retailerId: String): List<KnowledgeEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertKnowledge(entry: KnowledgeEntity): Long

    @Query("DELETE FROM retailer_knowledge WHERE id = :id AND retailer_id = :retailerId")
    suspend fun deleteKnowledge(id: Long, retailerId: String): Int
}

@Dao
interface ChannelEventDao {
    @Query("SELECT * FROM channel_events WHERE retailer_id = :retailerId ORDER BY id DESC LIMIT 100")
    fun observeEvents(retailerId: String): Flow<List<ChannelEventEntity>>

    @Query("SELECT id FROM channel_events WHERE retailer_id = :retailerId AND channel = :channel AND external_id = :externalId AND external_id != '' LIMIT 1")
    suspend fun findDuplicateId(retailerId: String, channel: String, externalId: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: ChannelEventEntity): Long

    @Query("UPDATE channel_events SET processed = :processed, reply = :reply, delivery_status = :deliveryStatus WHERE id = :id")
    suspend fun markProcessed(id: Long, processed: Boolean, reply: String, deliveryStatus: String)

    @Query("UPDATE channel_events SET processed = :processed, delivery_status = :deliveryStatus WHERE id = :id")
    suspend fun updateDeliveryStatus(id: Long, processed: Boolean, deliveryStatus: String)
}
