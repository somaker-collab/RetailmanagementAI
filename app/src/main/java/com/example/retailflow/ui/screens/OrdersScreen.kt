package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.NotificationLogEntity
import com.example.retailflow.data.OrderEntity
import com.example.retailflow.data.OrderStatusHistoryEntity
import com.example.retailflow.data.ProductEntity
import com.example.retailflow.ui.components.OrderStatusPill
import com.example.retailflow.ui.components.PlatformPill
import com.example.retailflow.ui.model.ORDER_STATUSES
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted

@Composable
fun OrdersScreen(
    currency: String,
    orders: List<OrderEntity>,
    products: List<ProductEntity>,
    selectedOrderHistory: List<OrderStatusHistoryEntity>,
    notificationLogs: List<NotificationLogEntity>,
    onSelectOrderForDetails: (Long?) -> Unit,
    onUpdateStatus: (Long, String, String) -> Unit,
    onUpdatePaymentStatus: (Long, String) -> Unit,
    onCreateManualOrder: (
        customerName: String,
        customerContact: String,
        platform: String,
        product: ProductEntity?,
        customSummary: String,
        variant: String,
        qty: Int,
        unitPrice: Double,
        deliveryFee: Double,
        address: String,
        note: String
    ) -> Unit,
    onExportJson: ((String) -> Unit) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var rejectTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var detailTarget by remember { mutableStateOf<OrderEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var exportPreview by remember { mutableStateOf<String?>(null) }

    val filtered = remember(orders, search, statusFilter) {
        orders.filter { o ->
            val okStatus = statusFilter == "All" || o.status == statusFilter
            val q = search.trim().lowercase()
            val okSearch = q.isEmpty() || o.orderNumber.lowercase().contains(q) ||
                o.customerName.lowercase().contains(q) || o.productSummary.lowercase().contains(q) ||
                o.trackingToken.lowercase().contains(q)
            okStatus && okSearch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Orders",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = SlateDark
                    )
                    IconButton(
                        onClick = { onExportJson { exportPreview = it } },
                        modifier = Modifier.testTag("export_orders_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = "Export orders JSON", tint = PrimaryBlue)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search ORD-xxxx, customer, or product") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf("All") + ORDER_STATUSES).forEach { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = status },
                            label = { Text(status, maxLines = 1) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyCard("No orders in this filter yet. Orders placed by customers or AI appear here in real time.") }
            } else {
                items(filtered, key = { it.id }) { order ->
                    OrderItemCard(
                        order = order,
                        onAccept = { onUpdateStatus(order.id, "Accepted", "") },
                        onReject = { rejectTarget = order },
                        onChangeStatus = { newStatus -> onUpdateStatus(order.id, newStatus, "") },
                        onViewDetails = {
                            onSelectOrderForDetails(order.id)
                            detailTarget = order
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_order_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create manual order")
        }
    }

    rejectTarget?.let { order ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject ${order.orderNumber}?") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection reason (stock restored automatically)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStatus(order.id, "Rejected", reason)
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRedText)
                ) { Text("Reject Order") }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
        )
    }

    detailTarget?.let { target ->
        val freshOrder = orders.firstOrNull { it.id == target.id } ?: target
        val logs = notificationLogs.filter { it.orderId == freshOrder.id }
        AlertDialog(
            onDismissRequest = { detailTarget = null; onSelectOrderForDetails(null) },
            title = { Text("${freshOrder.orderNumber} Details") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Customer: ${freshOrder.customerName} (${freshOrder.customerContact})", style = MaterialTheme.typography.bodySmall)
                    Text("Product: ${freshOrder.productSummary} × ${freshOrder.quantity}", style = MaterialTheme.typography.bodySmall)
                    if (freshOrder.variant.isNotBlank()) Text("Variant: ${freshOrder.variant}", style = MaterialTheme.typography.bodySmall)
                    Text("Subtotal: ${CurrencyFormatter.format(freshOrder.subtotal, freshOrder.currency)}", style = MaterialTheme.typography.bodySmall)
                    Text("Delivery: ${CurrencyFormatter.format(freshOrder.deliveryFee, freshOrder.currency)}", style = MaterialTheme.typography.bodySmall)
                    Text("Total: ${CurrencyFormatter.format(freshOrder.totalAmount, freshOrder.currency)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("Tracking Token: ${freshOrder.trackingToken}", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                    if (freshOrder.deliveryAddress.isNotBlank()) Text("Address: ${freshOrder.deliveryAddress}", style = MaterialTheme.typography.bodySmall)

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Payment Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Unpaid (COD)", "Paid", "Refunded").forEach { ps ->
                            FilterChip(
                                selected = freshOrder.paymentStatus == ps,
                                onClick = { onUpdatePaymentStatus(freshOrder.id, ps) },
                                label = { Text(ps) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Status History", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (selectedOrderHistory.isEmpty()) {
                        Text("No history recorded.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        selectedOrderHistory.forEach { h ->
                            Text("• ${h.status} — ${DateTimeUtils.formatDisplay(h.createdAt)} (${h.changedBy})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Notification Logs", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (logs.isEmpty()) {
                        Text("No notifications logged.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        logs.forEach { l ->
                            Text("• [${l.status}] ${l.channel}: ${l.message}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detailTarget = null; onSelectOrderForDetails(null) }) { Text("Close") } }
        )
    }

    if (showCreateDialog) {
        CreateOrderDialog(
            currency = currency,
            products = products.filter { !it.archived },
            onDismiss = { showCreateDialog = false },
            onCreate = { name, contact, plat, prod, summary, variant, qty, price, fee, addr, note ->
                onCreateManualOrder(name, contact, plat, prod, summary, variant, qty, price, fee, addr, note)
                showCreateDialog = false
            }
        )
    }

    exportPreview?.let { json ->
        AlertDialog(
            onDismissRequest = { exportPreview = null },
            title = { Text("Orders Export (JSON)") },
            text = {
                Box(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState())) {
                    Text(json, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = { clipboard.setText(AnnotatedString(json)) },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy JSON")
                }
            },
            dismissButton = { TextButton(onClick = { exportPreview = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun OrderItemCard(
    order: OrderEntity,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onChangeStatus: (String) -> Unit,
    onViewDetails: () -> Unit
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.orderNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    PlatformPill(order.platform)
                }
                OrderStatusPill(order.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("${order.customerName} · ${order.productSummary} × ${order.quantity}", style = MaterialTheme.typography.bodyMedium, color = SlateDark)
            Text(
                text = "${CurrencyFormatter.format(order.totalAmount, order.currency)} · ${order.paymentStatus} · ${DateTimeUtils.formatDisplay(order.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
            if (order.rejectReason.isNotBlank()) {
                Text("Reason: ${order.rejectReason}", style = MaterialTheme.typography.bodySmall, color = ErrorRedText)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (order.status == "Pending confirmation") {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = LiveGreenText),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Accept")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = ErrorRedText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject", color = ErrorRedText)
                    }
                }
                if (order.status !in setOf("Delivered", "Cancelled", "Rejected")) {
                    OutlinedButton(
                        onClick = { onChangeStatus("Cancelled") },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Cancel", color = SlateMuted) }
                }
                Box {
                    OutlinedButton(
                        onClick = { statusMenuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Status") }
                    DropdownMenu(expanded = statusMenuExpanded, onDismissRequest = { statusMenuExpanded = false }) {
                        ORDER_STATUSES.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st) },
                                onClick = { statusMenuExpanded = false; onChangeStatus(st) }
                            )
                        }
                    }
                }
                IconButton(onClick = onViewDetails) {
                    Icon(Icons.Outlined.History, contentDescription = "View order history", tint = PrimaryBlue)
                }
            }
        }
    }
}

@Composable
private fun CreateOrderDialog(
    currency: String,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, ProductEntity?, String, String, Int, Double, Double, String, String) -> Unit
) {
    var customerName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var selectedProduct by remember { mutableStateOf<ProductEntity?>(products.firstOrNull()) }
    var customProduct by remember { mutableStateOf("") }
    var variant by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var unitPrice by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("100") }
    var address by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Manual Order") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (errorMsg.isNotBlank()) Text(errorMsg, color = ErrorRedText, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = customerName, onValueChange = { customerName = it; errorMsg = "" }, label = { Text("Customer Name *") }, singleLine = true)
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Phone / Handle") }, singleLine = true)
                if (products.isNotEmpty()) {
                    Text("Catalog Product (or Custom):", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedProduct == null,
                            onClick = { selectedProduct = null },
                            label = { Text("Custom") }
                        )
                        products.take(8).forEach { p ->
                            FilterChip(
                                selected = selectedProduct?.id == p.id,
                                onClick = { selectedProduct = p; customProduct = ""; errorMsg = "" },
                                label = { Text("${p.name} (${p.stock})", maxLines = 1) }
                            )
                        }
                    }
                }
                if (selectedProduct == null) {
                    OutlinedTextField(value = customProduct, onValueChange = { customProduct = it; errorMsg = "" }, label = { Text("Product Name *") }, singleLine = true)
                    OutlinedTextField(
                        value = unitPrice, onValueChange = { unitPrice = it; errorMsg = "" },
                        label = { Text("Unit Price ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it; errorMsg = "" },
                        label = { Text("Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fee, onValueChange = { fee = it },
                        label = { Text("Delivery") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = variant, onValueChange = { variant = it }, label = { Text("Variant / Size / Colour") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Delivery Address") }, singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qty.toIntOrNull() ?: 0
                    val customPrice = unitPrice.toDoubleOrNull() ?: 0.0
                    val delivery = (fee.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    when {
                        customerName.isBlank() -> errorMsg = "Enter a customer name."
                        selectedProduct == null && customProduct.isBlank() -> errorMsg = "Enter a product name."
                        selectedProduct == null && customPrice <= 0.0 -> errorMsg = "Enter a valid unit price."
                        q <= 0 -> errorMsg = "Quantity must be at least 1."
                        selectedProduct != null && q > selectedProduct!!.stock -> errorMsg = "Only ${selectedProduct!!.stock} unit(s) in stock."
                        else -> onCreate(
                            customerName.trim(), contact.trim(), "dashboard", selectedProduct, customProduct.trim(),
                            variant.trim(), q, customPrice, delivery, address.trim(), note.trim()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
