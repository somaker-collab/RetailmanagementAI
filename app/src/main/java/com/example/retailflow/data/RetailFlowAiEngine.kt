package com.example.retailflow.data

import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException

private const val TAG = "RetailFlowAiEngine"

data class InboundTurnResult(
    val conversationId: Long? = null,
    val eventId: Long? = null,
    val reply: String = "",
    val action: AiAgentAction = AiAgentAction.REPLY_ONLY,
    val createdOrderNumber: String? = null,
    val skippedBecausePaused: Boolean = false,
    val duplicate: Boolean = false,
    val usedGeminiAi: Boolean = false,
    val error: String? = null
)

class RetailFlowAiEngine(
    private val database: RetailFlowDatabase,
    private val aiAgentService: AiAgentService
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
    ): InboundTurnResult {
        val cleanChannel = platform.trim().lowercase().ifBlank { "whatsapp" }
        val cleanContact = senderContact.trim().ifBlank { senderName.trim() }
        val cleanName = senderName.trim().ifBlank { cleanContact }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return InboundTurnResult(error = "Message cannot be empty.")
        }

        val now = DateTimeUtils.nowIso()

        if (externalId.isNotBlank()) {
            val dupMsg = messageDao.findByExternalId(retailerId, externalId)
            val dupEvt = channelEventDao.findDuplicateId(retailerId, cleanChannel, externalId)
            if (dupMsg != null || dupEvt != null) {
                return InboundTurnResult(duplicate = true)
            }
        }

        val retailer = retailerDao.findById(retailerId)
            ?: return InboundTurnResult(error = "Active retailer account not found.")
        val profile = profileDao.getProfile(retailerId)
            ?: BusinessProfileEntity(
                retailerId = retailerId,
                businessName = retailer.businessName,
                location = retailer.location,
                aiActive = retailer.aiActive,
                updatedAt = now
            )

        // Upsert customer and conversation
        val existingCustomer = customerDao.findByPlatformAndContact(retailerId, cleanChannel, cleanContact)
        val customer = if (existingCustomer == null) {
            val id = customerDao.insertCustomer(
                CustomerEntity(
                    retailerId = retailerId,
                    name = cleanName,
                    platform = cleanChannel,
                    contact = cleanContact,
                    lastMessageAt = now,
                    createdAt = now
                )
            )
            customerDao.findById(retailerId, id)!!
        } else {
            val updated = existingCustomer.copy(
                name = if (cleanName.isNotBlank() && existingCustomer.name == existingCustomer.contact) cleanName else existingCustomer.name,
                lastMessageAt = now
            )
            customerDao.updateCustomer(updated)
            updated
        }

        val existingConv = conversationDao.findByPlatformAndContact(retailerId, cleanChannel, cleanContact)
        val conversation = if (existingConv == null) {
            val id = conversationDao.insertConversation(
                ConversationEntity(
                    retailerId = retailerId,
                    customerId = customer.id,
                    customerName = customer.name,
                    customerContact = cleanContact,
                    platform = cleanChannel,
                    lastMessage = cleanText,
                    lastMessageAt = now,
                    unreadCount = 1,
                    updatedAt = now
                )
            )
            conversationDao.findById(retailerId, id)!!
        } else {
            val updated = existingConv.copy(
                customerName = customer.name,
                lastMessage = cleanText,
                lastMessageAt = now,
                unreadCount = existingConv.unreadCount + 1,
                updatedAt = now
            )
            conversationDao.updateConversation(updated)
            updated
        }

        // Persist incoming customer message
        messageDao.insertMessage(
            MessageEntity(
                retailerId = retailerId,
                conversationId = conversation.id,
                senderRole = "customer",
                text = cleanText,
                platform = cleanChannel,
                deliveryStatus = "Received",
                externalId = externalId,
                createdAt = now
            )
        )

        val eventId = channelEventDao.insertEvent(
            ChannelEventEntity(
                retailerId = retailerId,
                channel = cleanChannel,
                externalId = externalId,
                sender = cleanName,
                message = cleanText,
                receivedAt = now,
                processed = false,
                deliveryStatus = deliveryMode
            )
        )

        val aiAllowed = forceAiReply || ignorePauseForSandbox ||
            (profile.aiActive && !conversation.aiPaused && !conversation.humanTakeover)

        if (!aiAllowed) {
            val reason = when {
                conversation.humanTakeover -> "Paused (human takeover)"
                conversation.aiPaused -> "AI paused for this chat"
                else -> "AI assistant is switched off"
            }
            channelEventDao.markProcessed(eventId, processed = false, reply = "", deliveryStatus = reason)
            return InboundTurnResult(
                conversationId = conversation.id,
                eventId = eventId,
                skippedBecausePaused = true
            )
        }

        return generateAndExecuteAiTurn(
            retailer = retailer,
            profile = profile,
            customer = customer,
            conversation = conversation,
            latestMessage = cleanText,
            eventId = eventId,
            deliveryMode = deliveryMode
        )
    }

    suspend fun generateReplyForConversation(
        retailerId: String,
        conversationId: Long
    ): InboundTurnResult {
        val retailer = retailerDao.findById(retailerId)
            ?: return InboundTurnResult(error = "Active retailer account not found.")
        val conversation = conversationDao.findById(retailerId, conversationId)
            ?: return InboundTurnResult(error = "Conversation not found.")
        val customer = customerDao.findById(retailerId, conversation.customerId)
            ?: return InboundTurnResult(error = "Customer not found.")
        val profile = profileDao.getProfile(retailerId)
            ?: BusinessProfileEntity(
                retailerId = retailerId,
                businessName = retailer.businessName,
                location = retailer.location,
                aiActive = retailer.aiActive,
                updatedAt = DateTimeUtils.nowIso()
            )
        val latestMsg = messageDao.getRecentMessages(retailerId, conversationId, limit = 1)
            .firstOrNull { it.senderRole == "customer" }?.text
            ?: conversation.lastMessage
        if (latestMsg.isBlank()) {
            return InboundTurnResult(error = "No customer message to reply to.")
        }
        return generateAndExecuteAiTurn(
            retailer = retailer,
            profile = profile,
            customer = customer,
            conversation = conversation,
            latestMessage = latestMsg,
            eventId = null,
            deliveryMode = "Manual AI reply"
        )
    }

    private suspend fun generateAndExecuteAiTurn(
        retailer: RetailerAccountEntity,
        profile: BusinessProfileEntity,
        customer: CustomerEntity,
        conversation: ConversationEntity,
        latestMessage: String,
        eventId: Long?,
        deliveryMode: String
    ): InboundTurnResult {
        val retailerId = retailer.retailerId
        val currency = retailer.currency.ifBlank { "NPR" }
        val products = productDao.getActiveProducts(retailerId)
        val knowledge = knowledgeDao.getKnowledge(retailerId)
        val recentMessages = messageDao.getRecentMessages(retailerId, conversation.id, limit = 16)
        val customerOrders = orderDao.findByCustomerContact(retailerId, customer.contact)

        val decision = try {
            aiAgentService.evaluateCustomerTurn(
                currency = currency,
                profile = profile,
                products = products,
                knowledge = knowledge,
                conversation = conversation,
                recentMessages = recentMessages,
                customerOrders = customerOrders,
                latestMessage = latestMessage
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini structured turn failed", e)
            val errMsg = e.localizedMessage ?: "AI service unavailable."
            eventId?.let {
                channelEventDao.markProcessed(it, processed = false, reply = "", deliveryStatus = "AI error: $errMsg")
            }
            return InboundTurnResult(
                conversationId = conversation.id,
                eventId = eventId,
                error = errMsg
            )
        }

        val outcome = executeBackendAction(
            retailer = retailer,
            profile = profile,
            customer = customer,
            conversation = conversation,
            products = products,
            decision = decision,
            latestMessage = latestMessage
        )

        val finalReply = outcome.reply.ifBlank {
            "Thank you for messaging ${profile.businessName}. Our team will follow up shortly."
        }
        val now = DateTimeUtils.nowIso()

        messageDao.insertMessage(
            MessageEntity(
                retailerId = retailerId,
                conversationId = conversation.id,
                senderRole = "ai",
                text = finalReply,
                platform = conversation.platform,
                deliveryStatus = deliveryMode,
                createdAt = now
            )
        )

        val updatedConv = outcome.updatedConversation.copy(
            lastMessage = finalReply,
            lastMessageAt = now,
            updatedAt = now
        )
        conversationDao.updateConversation(updatedConv)

        eventId?.let {
            val status = when {
                outcome.createdOrderNumber != null -> "$deliveryMode · ${outcome.createdOrderNumber}"
                decision.action == AiAgentAction.REQUEST_HUMAN_SUPPORT -> "$deliveryMode · Escalated"
                else -> "$deliveryMode · Gemini AI"
            }
            channelEventDao.markProcessed(it, processed = true, reply = finalReply, deliveryStatus = status)
        }

        return InboundTurnResult(
            conversationId = conversation.id,
            eventId = eventId,
            reply = finalReply,
            action = decision.action,
            createdOrderNumber = outcome.createdOrderNumber,
            usedGeminiAi = true
        )
    }

    private data class ActionOutcome(
        val reply: String,
        val updatedConversation: ConversationEntity,
        val createdOrderNumber: String? = null
    )

    private suspend fun executeBackendAction(
        retailer: RetailerAccountEntity,
        profile: BusinessProfileEntity,
        customer: CustomerEntity,
        conversation: ConversationEntity,
        products: List<ProductEntity>,
        decision: AiAgentDecision,
        latestMessage: String
    ): ActionOutcome {
        val retailerId = retailer.retailerId
        val currency = retailer.currency.ifBlank { "NPR" }

        // Merge any newly extracted draft fields without wiping existing confirmed fields.
        val matchedProduct = resolveProduct(products, decision.productId, decision.productQuery)
            ?: conversation.draftProductId?.let { id -> products.firstOrNull { it.id == id } }

        var draftConv = conversation.copy(
            draftProductId = matchedProduct?.id ?: conversation.draftProductId,
            draftSize = decision.variantSize.ifBlank { conversation.draftSize },
            draftColour = decision.variantColour.ifBlank { conversation.draftColour },
            draftQty = if (decision.quantity > 0 && (matchedProduct != null || decision.action == AiAgentAction.CALCULATE_ORDER_TOTAL || decision.action == AiAgentAction.CREATE_CUSTOMER_ORDER)) {
                decision.quantity
            } else conversation.draftQty,
            draftName = decision.customerName.ifBlank { conversation.draftName },
            draftAddress = decision.deliveryAddress.ifBlank { conversation.draftAddress }
        )

        return when (decision.action) {
            AiAgentAction.SEARCH_PRODUCTS,
            AiAgentAction.GET_PRODUCT_DETAILS,
            AiAgentAction.CHECK_INVENTORY -> {
                val query = decision.productQuery.lowercase()
                val matches = if (decision.productId != null) {
                    products.filter { it.id == decision.productId }
                } else if (query.isNotBlank()) {
                    products.filter {
                        it.name.lowercase().contains(query) ||
                            it.category.lowercase().contains(query) ||
                            it.description.lowercase().contains(query)
                    }
                } else products.take(5)

                val verified = if (matches.isEmpty()) {
                    decision.reply
                } else {
                    val catalogLine = matches.take(3).joinToString("\n") { p ->
                        val stockState = if (!p.available || p.stock <= 0) "Out of stock" else "${p.stock} in stock"
                        "• ${p.name} — ${CurrencyFormatter.format(p.effectivePrice, currency)} ($stockState)" +
                            (if (p.sizes.isNotBlank()) " · Sizes: ${p.sizes}" else "")
                    }
                    "${decision.reply}\n\n$catalogLine"
                }
                ActionOutcome(reply = verified, updatedConversation = draftConv)
            }

            AiAgentAction.GET_BUSINESS_INFO -> {
                val infoParts = buildList {
                    if (profile.location.isNotBlank()) add("Location: ${profile.location}")
                    if (profile.openingHours.isNotBlank()) add("Hours: ${profile.openingHours}")
                    if (profile.deliveryAreas.isNotBlank()) add("Delivery: ${profile.deliveryAreas} (${CurrencyFormatter.format(profile.deliveryCharge, currency)})")
                    if (profile.paymentMethods.isNotBlank()) add("Payments: ${profile.paymentMethods}")
                }
                val suffix = if (infoParts.isNotEmpty()) "\n\n" + infoParts.joinToString("\n") else ""
                ActionOutcome(reply = decision.reply + suffix, updatedConversation = draftConv)
            }

            AiAgentAction.CALCULATE_ORDER_TOTAL -> {
                val prod = matchedProduct
                if (prod == null) {
                    return ActionOutcome(
                        reply = decision.reply.ifBlank { "Which product would you like to order?" },
                        updatedConversation = draftConv
                    )
                }
                if (!prod.available || prod.stock < draftConv.draftQty) {
                    return ActionOutcome(
                        reply = "Sorry, ${prod.name} currently has ${prod.stock} unit(s) available.",
                        updatedConversation = draftConv.copy(awaitingConfirm = false)
                    )
                }
                val qty = draftConv.draftQty.coerceAtLeast(1)
                val subtotal = prod.effectivePrice * qty
                val fee = profile.deliveryCharge.coerceAtLeast(0.0)
                val total = subtotal + fee
                val variantText = listOf(draftConv.draftSize, draftConv.draftColour).filter { it.isNotBlank() }.joinToString(" / ")

                if (draftConv.draftName.isBlank()) {
                    return ActionOutcome(
                        reply = "Got it! ${prod.name}${if (variantText.isNotBlank()) " ($variantText)" else ""} x$qty is available. May I have your full name?",
                        updatedConversation = draftConv.copy(awaitingConfirm = false)
                    )
                }
                if (draftConv.draftAddress.isBlank()) {
                    return ActionOutcome(
                        reply = "Thanks, ${draftConv.draftName}! Please share your delivery address to calculate your final order summary.",
                        updatedConversation = draftConv.copy(awaitingConfirm = false)
                    )
                }

                val summary = buildString {
                    append("Please confirm your order:\n")
                    append("• Product: ${prod.name}\n")
                    if (variantText.isNotBlank()) append("• Variant: $variantText\n")
                    append("• Quantity: $qty\n")
                    append("• Subtotal: ${CurrencyFormatter.format(subtotal, currency)}\n")
                    append("• Delivery charge: ${CurrencyFormatter.format(fee, currency)}\n")
                    append("• Total: ${CurrencyFormatter.format(total, currency)}\n")
                    append("• Name: ${draftConv.draftName}\n")
                    append("• Address: ${draftConv.draftAddress}\n\n")
                    append("Reply 'Confirm' to place this order.")
                }
                ActionOutcome(
                    reply = summary,
                    updatedConversation = draftConv.copy(awaitingConfirm = true)
                )
            }

            AiAgentAction.CREATE_CUSTOMER_ORDER -> {
                val prod = matchedProduct
                if (prod == null || !draftConv.awaitingConfirm || !decision.confirmed) {
                    return ActionOutcome(
                        reply = decision.reply.ifBlank { "Please confirm your product, name, and delivery address before we place the order." },
                        updatedConversation = draftConv
                    )
                }
                val idempotencyKey = "${conversation.id}-${prod.id}-${draftConv.draftQty}-${draftConv.draftAddress.hashCode()}-${latestMessage.hashCode()}"
                val now = DateTimeUtils.nowIso()
                val variantText = listOf(draftConv.draftSize, draftConv.draftColour).filter { it.isNotBlank() }.joinToString(" / ")

                val createdOrder = database.withTransaction {
                    val existing = orderDao.findByIdempotencyKey(retailerId, idempotencyKey)
                    if (existing != null) return@withTransaction existing

                    val freshProd = productDao.findById(retailerId, prod.id) ?: return@withTransaction null
                    if (!freshProd.available) return@withTransaction null
                    val decremented = productDao.decrementStockIfAvailable(retailerId, freshProd.id, draftConv.draftQty, now)
                    if (decremented == 0) return@withTransaction null

                    val nextSeq = orderDao.maxOrderId() + 1001L
                    val orderNumber = "ORD-$nextSeq"
                    val subtotal = freshProd.effectivePrice * draftConv.draftQty
                    val fee = profile.deliveryCharge.coerceAtLeast(0.0)
                    val total = subtotal + fee
                    val token = PasswordHasher.generateTrackingToken()

                    val orderId = orderDao.insertOrder(
                        OrderEntity(
                            retailerId = retailerId,
                            orderNumber = orderNumber,
                            customerId = customer.id,
                            customerName = draftConv.draftName.ifBlank { customer.name },
                            customerContact = customer.contact,
                            platform = conversation.platform,
                            productId = freshProd.id,
                            productSummary = freshProd.name,
                            variant = variantText,
                            quantity = draftConv.draftQty,
                            subtotal = subtotal,
                            deliveryFee = fee,
                            totalAmount = total,
                            currency = currency,
                            deliveryAddress = draftConv.draftAddress,
                            paymentStatus = "Unpaid (COD)",
                            status = "Pending confirmation",
                            trackingToken = token,
                            idempotencyKey = idempotencyKey,
                            note = "Placed via AI conversation (${conversation.platform})",
                            createdAt = now,
                            updatedAt = now
                        )
                    )

                    orderHistoryDao.insert(
                        OrderStatusHistoryEntity(
                            retailerId = retailerId,
                            orderId = orderId,
                            status = "Pending confirmation",
                            note = "Order created via AI conversation",
                            changedBy = "AI Assistant",
                            createdAt = now
                        )
                    )

                    customerDao.recordOrder(
                        retailerId = retailerId,
                        customerId = customer.id,
                        amount = total,
                        address = draftConv.draftAddress,
                        name = draftConv.draftName
                    )

                    notificationLogDao.insert(
                        NotificationLogEntity(
                            retailerId = retailerId,
                            orderId = orderId,
                            channel = conversation.platform,
                            recipient = customer.contact,
                            message = "Order $orderNumber received (${CurrencyFormatter.format(total, currency)}) — Pending confirmation.",
                            status = "Sent",
                            detail = "Logged from AI order confirmation",
                            createdAt = now
                        )
                    )

                    orderDao.findById(retailerId, orderId)
                }

                if (createdOrder == null) {
                    return ActionOutcome(
                        reply = "Sorry, ${prod.name} went out of stock before we could complete your order. Our team will assist you shortly.",
                        updatedConversation = draftConv.copy(awaitingConfirm = false)
                    )
                }

                val clearedDraft = draftConv.copy(
                    draftProductId = null,
                    draftSize = "",
                    draftColour = "",
                    draftQty = 1,
                    awaitingConfirm = false
                )
                val confirmationReply = "Your order ${createdOrder.orderNumber} has been placed! " +
                    "Total: ${CurrencyFormatter.format(createdOrder.totalAmount, createdOrder.currency)}. " +
                    "Status: ${createdOrder.status}. " +
                    "Tracking code: ${createdOrder.trackingToken}"
                ActionOutcome(
                    reply = confirmationReply,
                    updatedConversation = clearedDraft,
                    createdOrderNumber = createdOrder.orderNumber
                )
            }

            AiAgentAction.FIND_CUSTOMER_ORDERS,
            AiAgentAction.GET_ORDER_STATUS -> {
                val specific = if (decision.orderNumber.isNotBlank()) {
                    orderDao.findByOrderNumber(retailerId, decision.orderNumber.trim())
                } else null
                val list = if (specific != null) listOf(specific)
                else orderDao.findByCustomerContact(retailerId, customer.contact).take(3)

                val reply = if (list.isEmpty()) {
                    "I couldn't find an order under your contact yet. Please share your order number (e.g. ORD-1001) or tracking code."
                } else {
                    "Here is your latest order status:\n" + list.joinToString("\n") { o ->
                        "• ${o.orderNumber} — ${o.productSummary} x${o.quantity} (${CurrencyFormatter.format(o.totalAmount, o.currency)}) · Status: ${o.status}" +
                            if (o.rejectReason.isNotBlank()) " (Reason: ${o.rejectReason})" else ""
                    }
                }
                ActionOutcome(reply = reply, updatedConversation = draftConv)
            }

            AiAgentAction.REQUEST_HUMAN_SUPPORT -> {
                val paused = draftConv.copy(aiPaused = true, humanTakeover = true)
                ActionOutcome(
                    reply = decision.reply.ifBlank { "I've alerted our store team and paused automatic replies. A human agent will assist you shortly." },
                    updatedConversation = paused
                )
            }

            AiAgentAction.REPLY_ONLY -> {
                ActionOutcome(reply = decision.reply, updatedConversation = draftConv)
            }
        }
    }

    private fun resolveProduct(
        products: List<ProductEntity>,
        productId: Long?,
        productQuery: String
    ): ProductEntity? {
        if (productId != null && productId > 0L) {
            products.firstOrNull { it.id == productId }?.let { return it }
        }
        val q = productQuery.trim().lowercase()
        if (q.isEmpty()) return null
        return products.firstOrNull { it.name.lowercase() == q }
            ?: products.firstOrNull { it.name.lowercase().contains(q) }
            ?: products.firstOrNull { p ->
                q.split(" ").filter { it.length >= 3 }.any { token -> p.name.lowercase().contains(token) }
            }
    }
}
