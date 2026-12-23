package com.example.retailflow.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.retailflow.data.AiAgentService
import com.example.retailflow.data.AutoReplySettings
import com.example.retailflow.data.AutoReplySettingsStore
import com.example.retailflow.data.BusinessProfileEntity
import com.example.retailflow.data.ChannelEventEntity
import com.example.retailflow.data.ConversationEntity
import com.example.retailflow.data.CustomerEntity
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.KnowledgeEntity
import com.example.retailflow.data.MessageEntity
import com.example.retailflow.data.MetaHealthStore
import com.example.retailflow.data.MetaIntegrationManager
import com.example.retailflow.data.NotificationLogEntity
import com.example.retailflow.data.OrderEntity
import com.example.retailflow.data.OrderStatusHistoryEntity
import com.example.retailflow.data.PlatformHealthSnapshot
import com.example.retailflow.data.ProductEntity
import com.example.retailflow.data.ProductImageStorage
import com.example.retailflow.data.RetailFlowAiEngine
import com.example.retailflow.data.RetailFlowDatabase
import com.example.retailflow.data.RetailFlowRepository
import com.example.retailflow.data.RetailerAccountEntity
import com.example.retailflow.data.RetailerMetaCredentials
import com.example.retailflow.data.RetailerSession
import com.example.retailflow.data.SecureCredentialStore
import com.example.retailflow.data.SessionStore
import com.example.retailflow.ui.model.AiSandboxState
import com.example.retailflow.ui.model.AnalyticsData
import com.example.retailflow.ui.model.AnalyticsRange
import com.example.retailflow.ui.model.AuthUiState
import com.example.retailflow.ui.model.CategoryBreakdown
import com.example.retailflow.ui.model.DailyRevenuePoint
import com.example.retailflow.ui.model.DashboardMetrics
import com.example.retailflow.ui.model.SandboxMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class RetailFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val database = RetailFlowDatabase.getInstance(application)
    private val sessionStore = SessionStore(application)
    private val settingsStore = AutoReplySettingsStore(application)
    private val credentialStore = SecureCredentialStore(application)
    private val healthStore = MetaHealthStore(application)
    private val metaManager = MetaIntegrationManager(credentialStore, healthStore, database)
    private val aiAgentService = AiAgentService()
    private val aiEngine = RetailFlowAiEngine(database, aiAgentService)
    private val repository = RetailFlowRepository(
        database = database,
        sessionStore = sessionStore,
        aiEngine = aiEngine,
        settingsStore = settingsStore,
        credentialStore = credentialStore,
        healthStore = healthStore
    )

    val session: StateFlow<RetailerSession?> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val autoReplySettings: StateFlow<AutoReplySettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AutoReplySettings())

    private val activeRetailerIdFlow: Flow<String?> = sessionStore.sessionFlow.flatMapLatest { s ->
        flowOf(s?.retailerId)
    }

    val metaCredentials: StateFlow<RetailerMetaCredentials> = activeRetailerIdFlow
        .flatMapLatest { id ->
            if (id == null) flowOf(RetailerMetaCredentials(""))
            else credentialStore.observeCredentials(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RetailerMetaCredentials(""))

    val metaHealth: StateFlow<Map<String, PlatformHealthSnapshot>> = activeRetailerIdFlow
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyMap())
            else healthStore.observeAll(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _runningDiagnosticPlatform = MutableStateFlow<String?>(null)
    val runningDiagnosticPlatform: StateFlow<String?> = _runningDiagnosticPlatform.asStateFlow()

    val retailerAccount: StateFlow<RetailerAccountEntity?> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeRetailer(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val authState: StateFlow<AuthUiState> = combine(sessionStore.sessionFlow, retailerAccount) { s, acc ->
        when {
            s == null -> AuthUiState.Unauthenticated
            acc == null -> AuthUiState.Loading
            else -> AuthUiState.Authenticated(
                retailerId = acc.retailerId,
                onboardingCompleted = acc.onboardingCompleted
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthUiState.Loading)

    val businessProfile: StateFlow<BusinessProfileEntity?> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeProfile(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val products: StateFlow<List<ProductEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeProducts(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeCustomers(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeConversations(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val orders: StateFlow<List<OrderEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeOrders(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notificationLogs: StateFlow<List<NotificationLogEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeNotificationLogs(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val knowledgeEntries: StateFlow<List<KnowledgeEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeKnowledge(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val channelEvents: StateFlow<List<ChannelEventEntity>> = activeRetailerIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeChannelEvents(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedConversationId = MutableStateFlow<Long?>(null)
    val selectedConversationId: StateFlow<Long?> = _selectedConversationId.asStateFlow()

    val selectedMessages: StateFlow<List<MessageEntity>> = combine(
        activeRetailerIdFlow,
        _selectedConversationId
    ) { retailerId, convId -> retailerId to convId }
        .flatMapLatest { (retailerId, convId) ->
            if (retailerId == null || convId == null) flowOf(emptyList())
            else repository.observeMessages(retailerId, convId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedOrderId = MutableStateFlow<Long?>(null)
    val selectedOrderHistory: StateFlow<List<OrderStatusHistoryEntity>> = combine(
        activeRetailerIdFlow,
        _selectedOrderId
    ) { retailerId, orderId -> retailerId to orderId }
        .flatMapLatest { (retailerId, orderId) ->
            if (retailerId == null || orderId == null) flowOf(emptyList())
            else repository.observeOrderHistory(retailerId, orderId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        orders,
        products,
        conversations
    ) { orderList, productList, convList ->
        val validOrders = orderList.filter { it.status != "Rejected" && it.status != "Cancelled" }
        val totalRev = validOrders.sumOf { it.totalAmount }
        val todayRev = validOrders.filter { DateTimeUtils.isToday(it.createdAt) }.sumOf { it.totalAmount }
        val activeProducts = productList.filter { !it.archived }
        DashboardMetrics(
            totalRevenue = totalRev,
            todayRevenue = todayRev,
            totalOrders = orderList.size,
            pendingOrders = orderList.count { it.status == "Pending confirmation" },
            acceptedOrders = orderList.count { it.status == "Accepted" || it.status == "Processing" || it.status == "Ready for dispatch" },
            deliveredOrders = orderList.count { it.status == "Delivered" },
            totalProducts = activeProducts.size,
            lowStockProducts = activeProducts.count { it.stock <= 5 },
            unreadMessages = convList.sumOf { it.unreadCount },
            aiConversations = convList.count { !it.humanTakeover },
            recentOrders = orderList.take(5),
            recentConversations = convList.take(5)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMetrics())

    private val _analyticsRange = MutableStateFlow(AnalyticsRange.Last7)
    val analyticsRange: StateFlow<AnalyticsRange> = _analyticsRange.asStateFlow()

    val analyticsData: StateFlow<AnalyticsData> = combine(
        orders,
        customers,
        conversations,
        _analyticsRange
    ) { orderList, customerList, convList, range ->
        val cutoffMillis = range.days?.let { DateTimeUtils.daysAgoMillis(it - 1) } ?: 0L
        val filtered = orderList.filter { o ->
            if (range.days == null) true
            else (DateTimeUtils.parseEpochMillis(o.createdAt) ?: 0L) >= cutoffMillis
        }
        val revenueOrders = filtered.filter { it.status != "Rejected" && it.status != "Cancelled" }
        val totalRev = revenueOrders.sumOf { it.totalAmount }
        val avgOrder = if (revenueOrders.isEmpty()) 0.0 else totalRev / revenueOrders.size

        // Build daily revenue buckets for last 7 days (or 7 evenly shown days in range)
        val dailyPoints = (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val key = DateTimeUtils.dayKey(cal.timeInMillis)
            val label = DateTimeUtils.shortDayLabel(cal.timeInMillis)
            val sum = revenueOrders
                .filter { o -> DateTimeUtils.parseEpochMillis(o.createdAt)?.let { DateTimeUtils.dayKey(it) } == key }
                .sumOf { it.totalAmount }
            DailyRevenuePoint(label = label, amount = sum)
        }

        val byStatus = filtered.groupBy { it.status }
            .map { (status, list) -> CategoryBreakdown(status, list.size, list.sumOf { it.totalAmount }) }
            .sortedByDescending { it.count }

        val byPlatform = revenueOrders.groupBy { it.platform.lowercase() }
            .map { (plat, list) -> CategoryBreakdown(plat.replaceFirstChar { it.uppercase() }, list.size, list.sumOf { it.totalAmount }) }
            .sortedByDescending { it.amount }

        val topProducts = revenueOrders.groupBy { it.productSummary }
            .map { (name, list) -> CategoryBreakdown(name, list.sumOf { it.quantity }, list.sumOf { it.totalAmount }) }
            .sortedByDescending { it.amount }
            .take(5)

        AnalyticsData(
            totalRevenue = totalRev,
            averageOrderValue = avgOrder,
            orderCount = filtered.size,
            totalCustomers = customerList.size,
            aiHandledConversations = convList.count { !it.humanTakeover },
            humanHandledConversations = convList.count { it.humanTakeover },
            dailyRevenue = dailyPoints,
            ordersByStatus = byStatus,
            salesByPlatform = byPlatform,
            topProducts = topProducts
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsData())

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSendingReply = MutableStateFlow(false)
    val isSendingReply: StateFlow<Boolean> = _isSendingReply.asStateFlow()

    private val _sandboxState = MutableStateFlow(AiSandboxState())
    val sandboxState: StateFlow<AiSandboxState> = _sandboxState.asStateFlow()

    private val _trackedOrder = MutableStateFlow<OrderEntity?>(null)
    val trackedOrder: StateFlow<OrderEntity?> = _trackedOrder.asStateFlow()

    private val _trackSearched = MutableStateFlow(false)
    val trackSearched: StateFlow<Boolean> = _trackSearched.asStateFlow()

    fun clearToast() { _toastMessage.value = null }
    fun clearAuthMessage() { _authMessage.value = null }
    fun setAnalyticsRange(range: AnalyticsRange) { _analyticsRange.value = range }

    fun selectConversation(conversationId: Long?) {
        _selectedConversationId.value = conversationId
        val retailerId = session.value?.retailerId ?: return
        if (conversationId != null) {
            viewModelScope.launch { repository.clearConversationUnread(retailerId, conversationId) }
        }
    }

    fun selectOrderForDetails(orderId: Long?) {
        _selectedOrderId.value = orderId
    }

    // --- Auth ---

    fun registerBusiness(email: String, password: String, businessName: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authMessage.value = null
            val res = repository.registerBusiness(email, password, businessName)
            res.onFailure { _authMessage.value = it.localizedMessage ?: "Registration failed." }
            _authLoading.value = false
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authMessage.value = null
            val res = repository.login(email, password)
            res.onFailure { _authMessage.value = it.localizedMessage ?: "Sign in failed." }
            _authLoading.value = false
        }
    }

    fun resetPassword(email: String, newPassword: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authMessage.value = null
            val res = repository.resetPassword(email, newPassword)
            res.onSuccess { _authMessage.value = "Password updated. You can sign in now." }
            res.onFailure { _authMessage.value = it.localizedMessage ?: "Could not reset password." }
            _authLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            _selectedConversationId.value = null
            _selectedOrderId.value = null
            _sandboxState.value = AiSandboxState()
            repository.logout()
        }
    }

    // --- Onboarding ---

    fun saveOnboardingStep(
        step: Int,
        completed: Boolean = false,
        aiActive: Boolean = false,
        businessName: String? = null,
        category: String? = null,
        location: String? = null,
        aiInstructions: String? = null
    ) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.saveOnboardingStep(
                retailerId = retailerId,
                step = step,
                completed = completed,
                aiActive = aiActive,
                businessName = businessName,
                category = category,
                location = location,
                aiInstructions = aiInstructions
            )
            if (completed) {
                _toastMessage.value = if (aiActive) "Store ready & AI Assistant activated!" else "Store setup completed!"
            }
        }
    }

    fun reopenOnboarding() {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.saveOnboardingStep(
                retailerId = retailerId,
                step = 1,
                completed = false,
                aiActive = retailerAccount.value?.aiActive ?: false
            )
        }
    }

    // --- Business Profile & AI ---

    fun saveBusinessProfile(profile: BusinessProfileEntity, category: String, currency: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.saveBusinessProfile(retailerId, profile, category, currency)
            _toastMessage.value = "Business profile & AI instructions saved."
        }
    }

    fun toggleAiActive(active: Boolean) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.setAiActive(retailerId, active)
            _toastMessage.value = if (active) "AI Assistant activated." else "AI Assistant paused."
        }
    }

    fun addKnowledge(title: String, content: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.addKnowledge(retailerId, title, content)
                .onSuccess { _toastMessage.value = "Knowledge entry saved." }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deleteKnowledge(id: Long) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.deleteKnowledge(retailerId, id)
        }
    }

    // --- Products ---

    fun copyPickedImage(uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            ProductImageStorage.copyFromUri(getApplication(), uri)
                .onSuccess { path -> onSaved(path) }
                .onFailure { _toastMessage.value = "Could not load selected image." }
        }
    }

    fun saveProduct(product: ProductEntity) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.saveProduct(product.copy(retailerId = retailerId))
            _toastMessage.value = if (product.id == 0L) "Product added." else "Product updated."
        }
    }

    fun deleteProduct(id: Long) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.deleteProduct(retailerId, id)
            _toastMessage.value = "Product deleted."
        }
    }

    fun setProductArchived(id: Long, archived: Boolean) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.setProductArchived(retailerId, id, archived)
            _toastMessage.value = if (archived) "Product archived." else "Product restored."
        }
    }

    fun setProductAvailable(id: Long, available: Boolean) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.setProductAvailable(retailerId, id, available)
        }
    }

    fun adjustProductStock(id: Long, delta: Int) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.adjustProductStock(retailerId, id, delta)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Stock cannot go below 0." }
        }
    }

    // --- Customers ---

    fun saveCustomer(customer: CustomerEntity) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.saveCustomer(customer.copy(retailerId = retailerId))
                .onSuccess { _toastMessage.value = if (customer.id == 0L) "Customer added." else "Customer updated." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not save customer." }
        }
    }

    fun deleteCustomer(id: Long) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.deleteCustomer(retailerId, id)
            _toastMessage.value = "Customer deleted."
        }
    }

    // --- Unified Inbox ---

    fun sendManualReply(conversationId: Long, text: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            _isSendingReply.value = true
            repository.sendManualAgentReply(retailerId, conversationId, text)
                .onSuccess { _toastMessage.value = it }
                .onFailure { _toastMessage.value = it.localizedMessage }
            _isSendingReply.value = false
        }
    }

    fun generateAiReply(conversationId: Long) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            _isSendingReply.value = true
            val res = repository.generateAiReplyForConversation(retailerId, conversationId)
            if (res.error != null) _toastMessage.value = "AI error: ${res.error}"
            else if (res.createdOrderNumber != null) _toastMessage.value = "Order ${res.createdOrderNumber} created!"
            _isSendingReply.value = false
        }
    }

    fun toggleConversationAiPause(conversationId: Long, paused: Boolean, takeover: Boolean) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.setConversationAiControl(retailerId, conversationId, paused, takeover)
            _toastMessage.value = if (paused) "AI paused for this conversation." else "AI resumed for this conversation."
        }
    }

    fun simulateCustomerChat(platform: String, senderName: String, message: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            _isSendingReply.value = true
            val res = repository.handleIncomingCustomerMessage(
                retailerId = retailerId,
                platform = platform,
                senderName = senderName,
                senderContact = senderName,
                text = message,
                deliveryMode = "Simulated ${platform.replaceFirstChar { it.uppercase() }}"
            )
            res.conversationId?.let { _selectedConversationId.value = it }
            when {
                res.error != null -> _toastMessage.value = "AI error: ${res.error}"
                res.skippedBecausePaused -> _toastMessage.value = "Message saved (AI paused or switched off)."
                res.createdOrderNumber != null -> _toastMessage.value = "AI placed order ${res.createdOrderNumber}!"
            }
            _isSendingReply.value = false
        }
    }

    // --- AI Sandbox ---

    fun sendSandboxMessage(text: String) {
        val retailerId = session.value?.retailerId ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val userMsg = SandboxMessage(id = System.currentTimeMillis(), sender = "customer", text = clean)
        _sandboxState.value = _sandboxState.value.copy(
            isLoading = true,
            error = "",
            messages = _sandboxState.value.messages + userMsg
        )
        viewModelScope.launch {
            val res = repository.handleIncomingCustomerMessage(
                retailerId = retailerId,
                platform = "whatsapp",
                senderName = "Sandbox Tester",
                senderContact = "sandbox-tester",
                text = clean,
                ignorePauseForSandbox = true,
                deliveryMode = "AI Sandbox"
            )
            if (res.error != null) {
                _sandboxState.value = _sandboxState.value.copy(isLoading = false, error = res.error)
            } else {
                val badge = if (res.createdOrderNumber != null) "Order ${res.createdOrderNumber}" else res.action.name.replace("_", " ")
                val botMsg = SandboxMessage(
                    id = System.currentTimeMillis() + 1,
                    sender = "ai",
                    text = res.reply,
                    actionBadge = badge
                )
                _sandboxState.value = _sandboxState.value.copy(
                    isLoading = false,
                    messages = _sandboxState.value.messages + botMsg
                )
            }
        }
    }

    fun clearSandbox() {
        _sandboxState.value = AiSandboxState()
    }

    // --- Orders ---

    fun createManualOrder(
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
    ) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.createManualOrder(
                retailerId, customerName, customerContact, platform, product,
                customProductSummary, variant, quantity, unitPrice, deliveryFee, deliveryAddress, note
            ).onSuccess {
                _toastMessage.value = "Order ${it.orderNumber} created."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to create order."
            }
        }
    }

    fun updateOrderStatus(orderId: Long, status: String, reason: String = "") {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.updateOrderStatus(retailerId, orderId, status, reason)
                .onSuccess { _toastMessage.value = it }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun updateOrderPaymentStatus(orderId: Long, paymentStatus: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            repository.updateOrderPaymentStatus(retailerId, orderId, paymentStatus)
            _toastMessage.value = "Payment status set to $paymentStatus."
        }
    }

    fun exportOrdersJson(onReady: (String) -> Unit) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            onReady(repository.exportOrdersJson(retailerId))
        }
    }

    fun lookupTrackedOrder(token: String) {
        viewModelScope.launch {
            _trackedOrder.value = repository.findOrderByToken(token)
            _trackSearched.value = true
        }
    }

    fun clearTrackedOrder() {
        _trackedOrder.value = null
        _trackSearched.value = false
    }

    // --- Auto-Reply & Meta Cloud API ---

    fun setMasterAutoReply(enabled: Boolean) {
        viewModelScope.launch { repository.updateMasterAutoReply(enabled) }
    }

    fun setChannelAutoReply(channel: String, enabled: Boolean) {
        viewModelScope.launch { repository.updateChannelAutoReply(channel, enabled) }
    }

    fun setIgnoreGroupChats(ignore: Boolean) {
        viewModelScope.launch { repository.updateIgnoreGroupChats(ignore) }
    }

    fun setCooldownSeconds(seconds: Int) {
        viewModelScope.launch { repository.updateCooldownSeconds(seconds) }
    }

    fun saveEncryptedMetaCredentials(updated: RetailerMetaCredentials) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            credentialStore.saveCredentials(updated.copy(retailerId = retailerId))
            _toastMessage.value = "Encrypted Meta credentials saved for this store."
        }
    }

    fun runMetaDiagnostics(platform: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            _runningDiagnosticPlatform.value = platform
            val snap = metaManager.runDiagnostics(retailerId, platform)
            _runningDiagnosticPlatform.value = null
            _toastMessage.value = "${platform.replaceFirstChar { it.uppercase() }} health: ${snap.status.label}"
        }
    }

    fun sendControlledTestMessage(platform: String, recipient: String, message: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            val res = metaManager.sendControlledTestMessage(retailerId, platform, recipient, message)
            _toastMessage.value = if (res.sent) {
                "Test message sent via Meta API (${res.messageId.ifBlank { "OK" }})."
            } else {
                "Test failed: ${res.detail}"
            }
        }
    }

    fun disconnectChannel(channel: String) {
        val retailerId = session.value?.retailerId ?: return
        viewModelScope.launch {
            credentialStore.disconnectPlatform(retailerId, channel)
            healthStore.clearPlatform(retailerId, channel)
            repository.disconnectSocialChannel(channel)
            _toastMessage.value = "${channel.replaceFirstChar { it.uppercase() }} disconnected & encrypted tokens wiped."
        }
    }
}
