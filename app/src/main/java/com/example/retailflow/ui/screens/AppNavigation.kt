package com.example.retailflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.retailflow.data.BusinessProfileEntity
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.ui.components.BrandHeader
import com.example.retailflow.ui.model.AppDestination
import com.example.retailflow.ui.model.AuthUiState
import com.example.retailflow.ui.theme.CanvasBackground
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.PrimaryBlueSoft
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.viewmodel.RetailFlowViewModel

private fun AppDestination.icon(): ImageVector = when (this) {
    AppDestination.Dashboard -> Icons.Outlined.Dashboard
    AppDestination.Inbox -> Icons.Outlined.ChatBubbleOutline
    AppDestination.Products -> Icons.Outlined.Inventory2
    AppDestination.Orders -> Icons.AutoMirrored.Outlined.ReceiptLong
    AppDestination.AiAssistant -> Icons.Outlined.AutoAwesome
    AppDestination.Customers -> Icons.Outlined.Group
    AppDestination.Analytics -> Icons.Outlined.Analytics
    AppDestination.Settings -> Icons.Outlined.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetailFlowApp(viewModel: RetailFlowViewModel) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val account by viewModel.retailerAccount.collectAsStateWithLifecycle()
    val profile by viewModel.businessProfile.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val selectedConversationId by viewModel.selectedConversationId.collectAsStateWithLifecycle()
    val selectedMessages by viewModel.selectedMessages.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val selectedOrderHistory by viewModel.selectedOrderHistory.collectAsStateWithLifecycle()
    val notificationLogs by viewModel.notificationLogs.collectAsStateWithLifecycle()
    val knowledge by viewModel.knowledgeEntries.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val analyticsRange by viewModel.analyticsRange.collectAsStateWithLifecycle()
    val analyticsData by viewModel.analyticsData.collectAsStateWithLifecycle()
    val settings by viewModel.autoReplySettings.collectAsStateWithLifecycle()
    val metaCredentials by viewModel.metaCredentials.collectAsStateWithLifecycle()
    val metaHealth by viewModel.metaHealth.collectAsStateWithLifecycle()
    val runningDiag by viewModel.runningDiagnosticPlatform.collectAsStateWithLifecycle()
    val sandboxState by viewModel.sandboxState.collectAsStateWithLifecycle()
    val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
    val authMessage by viewModel.authMessage.collectAsStateWithLifecycle()
    val isSendingReply by viewModel.isSendingReply.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val trackedOrder by viewModel.trackedOrder.collectAsStateWithLifecycle()
    val trackSearched by viewModel.trackSearched.collectAsStateWithLifecycle()

    var showTrackOrder by remember { mutableStateOf(false) }
    var currentDest by remember { mutableStateOf(AppDestination.Dashboard) }
    var showMoreSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    if (showTrackOrder) {
        TrackOrderScreen(
            order = trackedOrder,
            searched = trackSearched,
            onLookup = viewModel::lookupTrackedOrder,
            onBack = {
                viewModel.clearTrackedOrder()
                showTrackOrder = false
            }
        )
        return
    }

    when (val state = authState) {
        AuthUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize().background(CanvasBackground), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryBlue)
            }
        }
        AuthUiState.Unauthenticated -> {
            AuthScreen(
                isLoading = authLoading,
                authMessage = authMessage,
                onLogin = viewModel::login,
                onRegister = viewModel::registerBusiness,
                onResetPassword = viewModel::resetPassword,
                onClearMessage = viewModel::clearAuthMessage,
                onOpenTrackOrder = { showTrackOrder = true }
            )
        }
        is AuthUiState.Authenticated -> {
            val acc = account ?: return
            if (!state.onboardingCompleted) {
                OnboardingScreen(
                    account = acc,
                    profile = profile,
                    products = products,
                    settings = settings,
                    onSaveStep = viewModel::saveOnboardingStep,
                    onQuickAddProduct = viewModel::saveProduct,
                    onToggleMasterAutoReply = viewModel::setMasterAutoReply
                )
                return
            }

            val bottomNavDestinations = listOf(
                AppDestination.Dashboard,
                AppDestination.Inbox,
                AppDestination.Products,
                AppDestination.Orders
            )
            val secondaryDestinations = listOf(
                AppDestination.AiAssistant,
                AppDestination.Customers,
                AppDestination.Analytics,
                AppDestination.Settings
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 700.dp

                Scaffold(
                    containerColor = CanvasBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(WindowInsets.navigationBars.asPaddingValues())
                        )
                    },
                    topBar = {
                        BrandHeader(
                            businessName = acc.businessName,
                            subtitle = acc.location.ifBlank { acc.category },
                            aiActive = acc.aiActive,
                            onSignOut = viewModel::logout
                        )
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(containerColor = CardSurface) {
                                bottomNavDestinations.forEach { dest ->
                                    NavigationBarItem(
                                        selected = currentDest == dest,
                                        onClick = { currentDest = dest },
                                        icon = { Icon(dest.icon(), contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                                NavigationBarItem(
                                    selected = currentDest in secondaryDestinations,
                                    onClick = { showMoreSheet = true },
                                    icon = { Icon(Icons.Outlined.Menu, contentDescription = "More") },
                                    label = { Text("More", maxLines = 1) },
                                    modifier = Modifier.testTag("nav_more")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWide) {
                            NavigationRail(containerColor = CardSurface, modifier = Modifier.fillMaxHeight()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                AppDestination.entries.forEach { dest ->
                                    NavigationRailItem(
                                        selected = currentDest == dest,
                                        onClick = { currentDest = dest },
                                        icon = { Icon(dest.icon(), contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${dest.route}")
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (currentDest) {
                                AppDestination.Dashboard -> DashboardScreen(
                                    currency = acc.currency,
                                    metrics = metrics,
                                    aiActive = acc.aiActive,
                                    onNavigate = { currentDest = it },
                                    onOpenConversation = { convId ->
                                        viewModel.selectConversation(convId)
                                        currentDest = AppDestination.Inbox
                                    }
                                )
                                AppDestination.Inbox -> InboxScreen(
                                    conversations = conversations,
                                    orders = orders,
                                    selectedConversationId = selectedConversationId,
                                    messages = selectedMessages,
                                    isSending = isSendingReply,
                                    onSelectConversation = viewModel::selectConversation,
                                    onSendManualReply = viewModel::sendManualReply,
                                    onGenerateAiReply = viewModel::generateAiReply,
                                    onToggleAiPause = viewModel::toggleConversationAiPause,
                                    onSimulateChat = viewModel::simulateCustomerChat
                                )
                                AppDestination.Products -> ProductsScreen(
                                    retailerId = acc.retailerId,
                                    currency = acc.currency,
                                    products = products,
                                    onSaveProduct = viewModel::saveProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onSetArchived = viewModel::setProductArchived,
                                    onSetAvailable = viewModel::setProductAvailable,
                                    onAdjustStock = viewModel::adjustProductStock,
                                    onCopyImage = viewModel::copyPickedImage
                                )
                                AppDestination.Orders -> OrdersScreen(
                                    currency = acc.currency,
                                    orders = orders,
                                    products = products,
                                    selectedOrderHistory = selectedOrderHistory,
                                    notificationLogs = notificationLogs,
                                    onSelectOrderForDetails = viewModel::selectOrderForDetails,
                                    onUpdateStatus = viewModel::updateOrderStatus,
                                    onUpdatePaymentStatus = viewModel::updateOrderPaymentStatus,
                                    onCreateManualOrder = viewModel::createManualOrder,
                                    onExportJson = viewModel::exportOrdersJson
                                )
                                AppDestination.AiAssistant -> AiAssistantScreen(
                                    account = acc,
                                    profile = profile,
                                    knowledge = knowledge,
                                    sandboxState = sandboxState,
                                    onSaveProfile = viewModel::saveBusinessProfile,
                                    onToggleAiActive = viewModel::toggleAiActive,
                                    onAddKnowledge = viewModel::addKnowledge,
                                    onDeleteKnowledge = viewModel::deleteKnowledge,
                                    onSendSandboxMessage = viewModel::sendSandboxMessage,
                                    onClearSandbox = viewModel::clearSandbox
                                )
                                AppDestination.Customers -> CustomersScreen(
                                    retailerId = acc.retailerId,
                                    currency = acc.currency,
                                    customers = customers,
                                    orders = orders,
                                    onSaveCustomer = viewModel::saveCustomer,
                                    onDeleteCustomer = viewModel::deleteCustomer
                                )
                                AppDestination.Analytics -> AnalyticsScreen(
                                    currency = acc.currency,
                                    range = analyticsRange,
                                    data = analyticsData,
                                    onRangeChange = viewModel::setAnalyticsRange
                                )
                                AppDestination.Settings -> SettingsChannelsScreen(
                                    account = acc,
                                    credentials = metaCredentials,
                                    healthMap = metaHealth,
                                    runningDiagnosticPlatform = runningDiag,
                                    settings = settings,
                                    onSetMasterAutoReply = viewModel::setMasterAutoReply,
                                    onSetChannelAutoReply = viewModel::setChannelAutoReply,
                                    onSetIgnoreGroups = viewModel::setIgnoreGroupChats,
                                    onSetCooldown = viewModel::setCooldownSeconds,
                                    onSaveCredentials = viewModel::saveEncryptedMetaCredentials,
                                    onRunDiagnostics = viewModel::runMetaDiagnostics,
                                    onSendTestMessage = viewModel::sendControlledTestMessage,
                                    onDisconnectChannel = viewModel::disconnectChannel,
                                    onUpdateCurrency = { newCur ->
                                        val p = profile ?: BusinessProfileEntity(
                                            retailerId = acc.retailerId,
                                            businessName = acc.businessName,
                                            location = acc.location,
                                            aiActive = acc.aiActive,
                                            updatedAt = DateTimeUtils.nowIso()
                                        )
                                        viewModel.saveBusinessProfile(p, acc.category, newCur)
                                    },
                                    onReopenOnboarding = viewModel::reopenOnboarding,
                                    onSignOut = viewModel::logout
                                )
                            }
                        }
                    }
                }
            }

            if (showMoreSheet) {
                ModalBottomSheet(onDismissRequest = { showMoreSheet = false }, containerColor = CardSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "More Tools",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SlateDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        secondaryDestinations.forEach { dest ->
                            val selected = currentDest == dest
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) PrimaryBlueSoft else CardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clickable {
                                        currentDest = dest
                                        showMoreSheet = false
                                    }
                                    .testTag("more_${dest.route}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = dest.icon(),
                                        contentDescription = dest.label,
                                        tint = if (selected) PrimaryBlue else SlateMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = if (selected) PrimaryBlue else SlateDark
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
