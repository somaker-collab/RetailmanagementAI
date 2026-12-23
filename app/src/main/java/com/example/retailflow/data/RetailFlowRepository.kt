package com.example.retailflow.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class RetailFlowRepository(
    val database: RetailFlowDatabase,
    private val sessionStore: SessionStore,
    val aiEngine: RetailFlowAiEngine,
    private val settingsStore: AutoReplySettingsStore,
    val credentialStore: SecureCredentialStore? = null,
    val healthStore: MetaHealthStore? = null
) {
    private val retailerDao get() = database.retailerDao()
    private val profileDao get() = database.businessProfileDao()
    private val productDao get() = database.productDao()
    private val customerDao get() = database.customerDao()
    private val conversationDao get() = database.conversationDao()
    private val messageDao get() = database.messageDao()
    private val orderDao get() = database.orderDao()
    private val orderHistoryDao get() = database.orderHistoryDao()
    private val notificationLogDao get() = database.notificationLogDao()
    private val knowledgeDao get() = database.knowledgeDao()
    private val channelEventDao get() = database.channelEventDao()

    val sessionFlow: Flow<RetailerSession?> = sessionStore.sessionFlow
    val settingsFlow: Flow<AutoReplySettings> = settingsStore.settingsFlow
    val retailerCountFlow: Flow<Int> = retailerDao.observeRetailerCount()

    suspend fun getActiveRetailerId(): String? = sessionStore.getActiveRetailerId()

    fun observeRetailer(retailerId: String): Flow<RetailerAccountEntity?> =
        retailerDao.observeById(retailerId)

    fun observeProfile(retailerId: String): Flow<BusinessProfileEntity?> =
        profileDao.observeProfile(retailerId)

    fun observeProducts(retailerId: String): Flow<List<ProductEntity>> =
        productDao.observeProducts(retailerId)

    fun observeCustomers(retailerId: String): Flow<List<CustomerEntity>> =
        customerDao.observeCustomers(retailerId)

    fun observeConversations(retailerId: String): Flow<List<ConversationEntity>> =
        conversationDao.observeConversations(retailerId)

    fun observeMessages(retailerId: String, conversationId: Long): Flow<List<MessageEntity>> =
        messageDao.observeMessages(retailerId, conversationId)

    fun observeOrders(retailerId: String): Flow<List<OrderEntity>> =
        orderDao.observeOrders(retailerId)

    fun observeOrderHistory(retailerId: String, orderId: Long): Flow<List<OrderStatusHistoryEntity>> =
        orderHistoryDao.observeHistory(retailerId, orderId)

    fun observeNotificationLogs(retailerId: String): Flow<List<NotificationLogEntity>> =
        notificationLogDao.observeLogs(retailerId)

    fun observeKnowledge(retailerId: String): Flow<List<KnowledgeEntity>> =
        knowledgeDao.observeKnowledge(retailerId)

    fun observeChannelEvents(retailerId: String): Flow<List<ChannelEventEntity>> =
        channelEventDao.observeEvents(retailerId)

    // --- Authentication & Business Registration ---

    suspend fun registerBusiness(
        email: String,
        password: String,
        businessName: String
    ): Result<RetailerAccountEntity> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = businessName.trim()
        if (!cleanEmail.contains("@") || cleanEmail.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a valid business email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your business name."))
        }
        if (retailerDao.findByEmail(cleanEmail) != null) {
            return Result.failure(IllegalStateException("An account with this email already exists."))
        }

        val now = DateTimeUtils.nowIso()
        val retailerId = DateTimeUtils.generateRetailerId()
        val account = RetailerAccountEntity(
            retailerId = retailerId,
            ownerEmail = cleanEmail,
            passwordHash = PasswordHasher.hashPassword(password),
            businessName = cleanName,
            currency = "NPR",
            onboardingStep = 1,
            onboardingCompleted = false,
            aiActive = false,
            createdAt = now
        )
        val profile = BusinessProfileEntity(
            retailerId = retailerId,
            businessName = cleanName,
            aiInstructions = BusinessProfileEntity.DEFAULT_AI_INSTRUCTIONS,
            aiActive = false,
            updatedAt = now
        )

        database.withTransaction {
            retailerDao.insertRetailer(account)
            profileDao.upsertProfile(profile)
        }
        sessionStore.saveSession(RetailerSession(retailerId, cleanEmail, cleanName))
        return Result.success(account)
    }

    suspend fun login(email: String, password: String): Result<RetailerAccountEntity> {
        val cleanEmail = email.trim().lowercase()
        val account = retailerDao.findByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("No account found for that email."))
        if (!PasswordHasher.verifyPassword(password, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password."))
        }
        sessionStore.saveSession(
            RetailerSession(account.retailerId, account.ownerEmail, account.businessName)
        )
        return Result.success(account)
    }

    suspend fun resetPassword(email: String, newPassword: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val rows = retailerDao.updatePasswordHash(cleanEmail, PasswordHasher.hashPassword(newPassword))
        return if (rows > 0) Result.success(Unit)
        else Result.failure(IllegalArgumentException("No account found for that email."))
    }

    suspend fun logout() {
        sessionStore.clearSession()
    }

    // --- Onboarding & Business Profile ---

    suspend fun saveOnboardingStep(
        retailerId: String,
        step: Int,
        completed: Boolean = false,
        aiActive: Boolean = false,
        businessName: String? = null,
        category: String? = null,
        location: String? = null,
        aiInstructions: String? = null
    ) {
        val now = DateTimeUtils.nowIso()
        val existing = retailerDao.findById(retailerId) ?: return
        val newName = businessName?.trim()?.ifBlank { existing.businessName } ?: existing.businessName
        val newCat = category?.trim() ?: existing.category
        val newLoc = location?.trim() ?: existing.location

        retailerDao.updateSummary(retailerId, newName, newCat, newLoc, existing.currency)
        retailerDao.updateOnboarding(retailerId, step.coerceIn(1, 7), completed, aiActive)

        val profile = profileDao.getProfile(retailerId) ?: BusinessProfileEntity(
            retailerId = retailerId,
            businessName = newName,
            updatedAt = now
        )
        profileDao.upsertProfile(
            profile.copy(
                businessName = newName,
                location = newLoc,
                aiInstructions = aiInstructions?.trim()?.ifBlank { profile.aiInstructions } ?: profile.aiInstructions,
                aiActive = aiActive,
                updatedAt = now
            )
        )
        if (newName != existing.businessName) {
            sessionStore.saveSession(RetailerSession(retailerId, existing.ownerEmail, newName))
        }
    }

    suspend fun saveBusinessProfile(
        retailerId: String,
        profile: BusinessProfileEntity,
        category: String,
        currency: String
    ) {
        val now = DateTimeUtils.nowIso()
        val cleanCurrency = currency.uppercase().ifBlank { "NPR" }
        val existing = retailerDao.findById(retailerId) ?: return
        retailerDao.updateSummary(
            retailerId = retailerId,
            name = profile.businessName.trim().ifBlank { existing.businessName },
            category = category.trim(),
            location = profile.location.trim(),
            currency = cleanCurrency
        )
        retailerDao.updateAiActive(retailerId, profile.aiActive)
        profileDao.upsertProfile(
            profile.copy(
                retailerId = retailerId,
                businessName = profile.businessName.trim().ifBlank { existing.businessName },
                updatedAt = now
            )
        )
        sessionStore.saveSession(
            RetailerSession(
                retailerId = retailerId,
                ownerEmail = existing.ownerEmail,
                businessName = profile.businessName.trim().ifBlank { existing.businessName }
            )
        )
    }

    suspend fun setAiActive(retailerId: String, active: Boolean) {
        val now = DateTimeUtils.nowIso()
        retailerDao.updateAiActive(retailerId, active)
        val profile = profileDao.getProfile(retailerId) ?: BusinessProfileEntity(
            retailerId = retailerId,
            updatedAt = now
        )
        profileDao.upsertProfile(profile.copy(aiActive = active, updatedAt = now))
    }

    // --- Products ---

    suspend fun saveProduct(product: ProductEntity): Long {
        val now = DateTimeUtils.nowIso()
        return if (product.id == 0L) {
            productDao.insertProduct(product.copy(createdAt = now, updatedAt = now))
        } else {
            productDao.updateProduct(product.copy(updatedAt = now))
            product.id
        }
    }

    suspend fun deleteProduct(retailerId: String, id: Long) {
        productDao.deleteProduct(retailerId, id)
    }

    suspend fun setProductArchived(retailerId: String, id: Long, archived: Boolean) {
        productDao.setArchived(retailerId, id, archived, DateTimeUtils.nowIso())
    }

    suspend fun setProductAvailable(retailerId: String, id: Long, available: Boolean) {
        productDao.setAvailable(retailerId, id, available, DateTimeUtils.nowIso())
    }

    suspend fun adjustProductStock(retailerId: String, id: Long, delta: Int): Result<Unit> {
        val rows = productDao.adjustStockSafe(retailerId, id, delta, DateTimeUtils.nowIso())
        return if (rows > 0) Result.success(Unit)
        else Result.failure(IllegalStateException("Stock cannot go below 0."))
    }

    // --- Customers ---

    suspend fun saveCustomer(customer: CustomerEntity): Result<Long> {
        if (customer.name.isBlank() || customer.contact.isBlank()) {
            return Result.failure(IllegalArgumentException("Customer name and contact are required."))
        }
        val now = DateTimeUtils.nowIso()
        return if (customer.id == 0L) {
            Result.success(
                customerDao.insertCustomer(
                    customer.copy(
                        name = customer.name.trim(),
                        contact = customer.contact.trim(),
                        platform = customer.platform.trim().lowercase().ifBlank { "dashboard" },
                        address = customer.address.trim(),
                        createdAt = now
                    )
                )
            )
        } else {
            customerDao.updateCustomer(
                customer.copy(
                    name = customer.name.trim(),
                    contact = customer.contact.trim(),
                    platform = customer.platform.trim().lowercase().ifBlank { "dashboard" },
                    address = customer.address.trim()
                )
            )
            Result.success(customer.id)
        }
    }

    suspend fun deleteCustomer(retailerId: String, id: Long) {
        customerDao.deleteCustomer(retailerId, id)
    }

    // --- Unified Inbox & Messages ---

    suspend fun clearConversationUnread(retailerId: String, conversationId: Long) {
        conversationDao.clearUnread(retailerId, conversationId)
    }

    suspend fun setConversationAiControl(
        retailerId: String,
        conversationId: Long,
        aiPaused: Boolean,
        humanTakeover: Boolean
    ) {
        conversationDao.setAiControl(retailerId, conversationId, aiPaused, humanTakeover)
    }

    suspend fun sendManualAgentReply(
        retailerId: String,
        conversationId: Long,
        text: String
    ): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Reply cannot be empty."))
        val conv = conversationDao.findById(retailerId, conversationId)
            ?: return Result.failure(IllegalArgumentException("Conversation not found."))
        val now = DateTimeUtils.nowIso()

        val creds = credentialStore?.getCredentials(retailerId)
        val dispatchDetail = if (conv.platform in listOf("whatsapp", "instagram", "facebook") && creds != null && when (conv.platform) {
                "whatsapp" -> creds.isWhatsappConfigured
                "instagram" -> creds.isInstagramConfigured
                "facebook" -> creds.isFacebookConfigured
                else -> false
            }
        ) {
            val res = MetaGraphApiClient.sendMessageWithCredentials(conv.platform, conv.customerContact, clean, creds)
            healthStore?.recordOutgoing(retailerId, conv.platform, res.sent, if (res.sent) "" else res.detail)
            if (res.sent) "Sent via Meta API" else "Saved locally (${res.detail})"
        } else {
            "Saved in inbox"
        }

        messageDao.insertMessage(
            MessageEntity(
                retailerId = retailerId,
                conversationId = conversationId,
                senderRole = "agent",
                text = clean,
                platform = conv.platform,
                deliveryStatus = dispatchDetail,
                createdAt = now
            )
        )
        conversationDao.updateConversation(
            conv.copy(
                lastMessage = clean,
                lastMessageAt = now,
                aiPaused = true,
                humanTakeover = true,
                unreadCount = 0,
                updatedAt = now
            )
        )
        return Result.success(dispatchDetail)
    }

    suspend fun handleIncomingCustomerMessage(
        retailerId: String,
        platform: String,
        senderName: String,
        senderContact: String,
        text: String,
        externalId: String = "",
        forceAiReply: Boolean = false,
        ignorePauseForSandbox: Boolean = false,
        deliveryMode: String = "Inbox"
    ): InboundTurnResult = aiEngine.handleIncomingCustomerMessage(
        retailerId = retailerId,
        platform = platform,
        senderName = senderName,
        senderContact = senderContact,
        text = text,
        externalId = externalId,
        forceAiReply = forceAiReply,
        ignorePauseForSandbox = ignorePauseForSandbox,
        deliveryMode = deliveryMode
    )

    suspend fun generateAiReplyForConversation(retailerId: String, conversationId: Long): InboundTurnResult =
        aiEngine.generateReplyForConversation(retailerId, conversationId)

    suspend fun updateEventDeliveryStatus(eventId: Long, processed: Boolean, deliveryStatus: String) {
        channelEventDao.updateDeliveryStatus(eventId, processed, deliveryStatus)
    }

    // --- Orders ---

    suspend fun createManualOrder(
        retailerId: String,
        customerName: String,
        customerContact: String,
        platform: String,
        product: ProductEntity?,
        customProductSummary: String,
        variant: String,
        quantity: Int,
        unitPrice: Double,
        deliveryFee: Double,
        deliveryAddress: String,
        note: String
    ): Result<OrderEntity> {
        val retailer = retailerDao.findById(retailerId)
            ?: return Result.failure(IllegalStateException("Retailer account missing."))
        val summary = product?.name ?: customProductSummary.trim()
        if (summary.isBlank()) return Result.failure(IllegalArgumentException("Product name is required."))
        val qty = quantity.coerceAtLeast(1)
        val price = product?.effectivePrice ?: unitPrice.coerceAtLeast(0.0)
        val fee = deliveryFee.coerceAtLeast(0.0)
        val subtotal = price * qty
        val total = subtotal + fee
        val now = DateTimeUtils.nowIso()
        val cleanChannel = platform.trim().lowercase().ifBlank { "dashboard" }
        val cleanContact = customerContact.trim().ifBlank { customerName.trim().ifBlank { "Walk-in" } }
        val cleanName = customerName.trim().ifBlank { cleanContact }

        val order = database.withTransaction {
            if (product != null) {
                val decremented = productDao.decrementStockIfAvailable(retailerId, product.id, qty, now)
                if (decremented == 0) {
                    throw IllegalStateException("Insufficient stock for ${product.name}.")
                }
            }
            val existingCustomer = customerDao.findByPlatformAndContact(retailerId, cleanChannel, cleanContact)
            val customerId = existingCustomer?.id ?: customerDao.insertCustomer(
                CustomerEntity(
                    retailerId = retailerId,
                    name = cleanName,
                    platform = cleanChannel,
                    contact = cleanContact,
                    address = deliveryAddress.trim(),
                    createdAt = now
                )
            )
            val orderNumber = "ORD-${orderDao.maxOrderId() + 1001L}"
            val orderId = orderDao.insertOrder(
                OrderEntity(
                    retailerId = retailerId,
                    orderNumber = orderNumber,
                    customerId = customerId,
                    customerName = cleanName,
                    customerContact = cleanContact,
                    platform = cleanChannel,
                    productId = product?.id,
                    productSummary = summary,
                    variant = variant.trim(),
                    quantity = qty,
                    subtotal = subtotal,
                    deliveryFee = fee,
                    totalAmount = total,
                    currency = retailer.currency,
                    deliveryAddress = deliveryAddress.trim(),
                    status = "Pending confirmation",
                    trackingToken = PasswordHasher.generateTrackingToken(),
                    note = note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            orderHistoryDao.insert(
                OrderStatusHistoryEntity(
                    retailerId = retailerId,
                    orderId = orderId,
                    status = "Pending confirmation",
                    note = "Order created manually",
                    changedBy = "Retailer",
                    createdAt = now
                )
            )
            customerDao.recordOrder(retailerId, customerId, total, deliveryAddress.trim(), cleanName)
            orderDao.findById(retailerId, orderId)!!
        }
        return Result.success(order)
    }

    suspend fun updateOrderStatus(
        retailerId: String,
        orderId: Long,
        newStatus: String,
        reason: String = ""
    ): Result<String> {
        val order = orderDao.findById(retailerId, orderId)
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        if (order.status == newStatus && reason.isBlank()) {
            return Result.success("Order is already $newStatus")
        }
        val now = DateTimeUtils.nowIso()
        val cleanReason = reason.trim()
        val closedStatuses = setOf("Rejected", "Cancelled")
        val wasClosed = order.status in closedStatuses
        val willBeClosed = newStatus in closedStatuses

        val txResult = runCatching {
            database.withTransaction {
                if (order.productId != null && !wasClosed && willBeClosed) {
                    productDao.incrementStock(retailerId, order.productId, order.quantity, now)
                } else if (order.productId != null && wasClosed && !willBeClosed) {
                    val dec = productDao.decrementStockIfAvailable(retailerId, order.productId, order.quantity, now)
                    if (dec == 0) {
                        throw IllegalStateException("Insufficient stock to reopen ${order.orderNumber}.")
                    }
                }
                orderDao.updateStatus(retailerId, orderId, newStatus, cleanReason, now)
                orderHistoryDao.insert(
                    OrderStatusHistoryEntity(
                        retailerId = retailerId,
                        orderId = orderId,
                        status = newStatus,
                        note = cleanReason.ifBlank {
                            if (!wasClosed && willBeClosed && order.productId != null)
                                "Status updated to $newStatus (stock restored)"
                            else "Status updated to $newStatus"
                        },
                        changedBy = "Retailer",
                        createdAt = now
                    )
                )
            }
        }
        txResult.exceptionOrNull()?.let { return Result.failure(it) }

        val notifyText = buildString {
            append("Update for order ${order.orderNumber}: Your status is now $newStatus.")
            if (cleanReason.isNotBlank()) append(" Note: $cleanReason")
        }

        val creds = credentialStore?.getCredentials(retailerId)
        val channel = order.platform.lowercase()
        val canSendMeta = creds != null && when (channel) {
            "whatsapp" -> creds.isWhatsappConfigured
            "instagram" -> creds.isInstagramConfigured
            "facebook" -> creds.isFacebookConfigured
            else -> false
        }
        val (logStatus, detail) = if (canSendMeta) {
            val res = MetaGraphApiClient.sendMessageWithCredentials(channel, order.customerContact, notifyText, creds)
            healthStore?.recordOutgoing(retailerId, channel, res.sent, if (res.sent) "" else res.detail)
            if (res.sent) "Sent" to res.detail else "Queued" to res.detail
        } else {
            "Logged" to "No encrypted Meta API credentials configured — customer can track via ${order.trackingToken}"
        }

        notificationLogDao.insert(
            NotificationLogEntity(
                retailerId = retailerId,
                orderId = orderId,
                channel = order.platform,
                recipient = order.customerContact,
                message = notifyText,
                status = logStatus,
                detail = detail,
                createdAt = now
            )
        )
        return Result.success("Order updated to $newStatus ($logStatus)")
    }

    suspend fun updateOrderPaymentStatus(retailerId: String, orderId: Long, paymentStatus: String) {
        val now = DateTimeUtils.nowIso()
        orderDao.updatePaymentStatus(retailerId, orderId, paymentStatus, now)
        orderHistoryDao.insert(
            OrderStatusHistoryEntity(
                retailerId = retailerId,
                orderId = orderId,
                status = paymentStatus,
                note = "Payment marked $paymentStatus",
                changedBy = "Retailer",
                createdAt = now
            )
        )
    }

    suspend fun findOrderByToken(tokenOrOrderNumber: String): OrderEntity? {
        val clean = tokenOrOrderNumber.trim()
        if (clean.isEmpty()) return null
        orderDao.findByTrackingToken(clean)?.let { return it }
        val activeId = getActiveRetailerId()
        if (activeId != null) {
            return orderDao.findByOrderNumber(activeId, clean)
        }
        return null
    }

    suspend fun exportOrdersJson(retailerId: String): String {
        val orders = orderDao.getOrdersSnapshot(retailerId)
        val arr = JSONArray()
        orders.forEach { o ->
            arr.put(
                JSONObject()
                    .put("orderNumber", o.orderNumber)
                    .put("customerName", o.customerName)
                    .put("customerContact", o.customerContact)
                    .put("platform", o.platform)
                    .put("productSummary", o.productSummary)
                    .put("variant", o.variant)
                    .put("quantity", o.quantity)
                    .put("subtotal", o.subtotal)
                    .put("deliveryFee", o.deliveryFee)
                    .put("totalAmount", o.totalAmount)
                    .put("currency", o.currency)
                    .put("status", o.status)
                    .put("trackingToken", o.trackingToken)
                    .put("createdAt", o.createdAt)
            )
        }
        return arr.toString(2)
    }

    // --- Knowledge ---

    suspend fun addKnowledge(retailerId: String, title: String, content: String): Result<Long> {
        val t = title.trim()
        val c = content.trim()
        if (t.isBlank() || c.isBlank()) {
            return Result.failure(IllegalArgumentException("Both title and content are required."))
        }
        val now = DateTimeUtils.nowIso()
        return Result.success(
            knowledgeDao.insertKnowledge(
                KnowledgeEntity(
                    retailerId = retailerId,
                    title = t,
                    content = c,
                    createdAt = now,
                    updatedAt = now
                )
            )
        )
    }

    suspend fun deleteKnowledge(retailerId: String, id: Long) {
        knowledgeDao.deleteKnowledge(id, retailerId)
    }

    // --- Settings ---

    suspend fun updateMasterAutoReply(enabled: Boolean) = settingsStore.updateMasterEnabled(enabled)
    suspend fun updateChannelAutoReply(channel: String, enabled: Boolean) = settingsStore.updateChannelEnabled(channel, enabled)
    suspend fun updateIgnoreGroupChats(ignore: Boolean) = settingsStore.updateIgnoreGroupChats(ignore)
    suspend fun updateCooldownSeconds(seconds: Int) = settingsStore.updateCooldownSeconds(seconds)

    suspend fun saveMetaCredentials(
        accessToken: String,
        graphVersion: String,
        whatsappPhoneNumberId: String,
        instagramPageId: String,
        facebookPageId: String,
        publicBaseUrl: String
    ) = settingsStore.saveMetaCredentials(
        accessToken,
        graphVersion,
        whatsappPhoneNumberId,
        instagramPageId,
        facebookPageId,
        publicBaseUrl
    )

    suspend fun disconnectSocialChannel(channel: String) {
        val current = settingsStore.getSnapshot()
        when (channel.lowercase()) {
            "whatsapp" -> settingsStore.saveMetaCredentials(
                current.metaAccessToken,
                current.metaGraphVersion,
                "",
                current.instagramPageId,
                current.facebookPageId,
                current.publicBaseUrl
            )
            "instagram" -> settingsStore.saveMetaCredentials(
                current.metaAccessToken,
                current.metaGraphVersion,
                current.whatsappPhoneNumberId,
                "",
                current.facebookPageId,
                current.publicBaseUrl
            )
            "facebook" -> settingsStore.saveMetaCredentials(
                current.metaAccessToken,
                current.metaGraphVersion,
                current.whatsappPhoneNumberId,
                current.instagramPageId,
                "",
                current.publicBaseUrl
            )
        }
    }

    suspend fun getSnapshotSettings(): AutoReplySettings = settingsFlow.first()
}
