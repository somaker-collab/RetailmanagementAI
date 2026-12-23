package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.CustomerEntity
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.OrderEntity
import com.example.retailflow.ui.components.PlatformPill
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted

@Composable
fun CustomersScreen(
    retailerId: String,
    currency: String,
    customers: List<CustomerEntity>,
    orders: List<OrderEntity>,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var platformFilter by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<CustomerEntity?>(null) }
    var editing by remember { mutableStateOf<CustomerEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CustomerEntity?>(null) }

    val filtered = remember(customers, search, platformFilter) {
        customers.filter { c ->
            val okPlat = platformFilter == "All" || c.platform.equals(platformFilter, ignoreCase = true)
            val q = search.trim().lowercase()
            val okQ = q.isEmpty() || c.name.lowercase().contains(q) || c.contact.lowercase().contains(q)
            okPlat && okQ
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Customers", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name or contact") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "WhatsApp", "Instagram", "Facebook", "Dashboard").forEach { plat ->
                        FilterChip(selected = platformFilter == plat, onClick = { platformFilter = plat }, label = { Text(plat) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyCard("No customers yet. Tap + to add one manually, or let incoming chats build your CRM automatically.") }
            } else {
                items(filtered, key = { it.id }) { cust ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.fillMaxWidth().clickable { selected = cust }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cust.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                                PlatformPill(cust.platform)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(cust.contact, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            if (cust.address.isNotBlank()) {
                                Text(cust.address, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${cust.orderCount} orders · ${CurrencyFormatter.format(cust.totalSpent, currency)}", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                                    if (cust.lastMessageAt.isNotBlank()) {
                                        Text(DateTimeUtils.formatDisplay(cust.lastMessageAt), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { editing = cust; showEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit customer", tint = PrimaryBlue)
                                    }
                                    IconButton(onClick = { deleteTarget = cust }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete customer", tint = ErrorRedText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editing = null; showEditor = true },
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_customer_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add customer")
        }
    }

    selected?.let { cust ->
        val history = orders.filter { it.customerId == cust.id || it.customerContact == cust.contact }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(cust.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Platform: ${cust.platform.replaceFirstChar { it.uppercase() }}")
                    Text("Contact: ${cust.contact}")
                    if (cust.address.isNotBlank()) Text("Address: ${cust.address}")
                    Text("Total Spent: ${CurrencyFormatter.format(cust.totalSpent, currency)}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Order History (${history.size})", fontWeight = FontWeight.Bold)
                    if (history.isEmpty()) Text("No orders yet.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    history.take(8).forEach { o ->
                        Text("• ${o.orderNumber} — ${o.productSummary} (${o.status})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } }
        )
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name.orEmpty()) }
        var contact by remember { mutableStateOf(editing?.contact.orEmpty()) }
        var address by remember { mutableStateOf(editing?.address.orEmpty()) }
        var platform by remember { mutableStateOf(editing?.platform ?: "whatsapp") }
        var err by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "Add Customer" else "Edit Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (err.isNotBlank()) Text(err, color = ErrorRedText, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = name, onValueChange = { name = it; err = "" }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it; err = "" }, label = { Text("Phone / Handle *") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Delivery Address") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("whatsapp", "instagram", "facebook", "dashboard").forEach { p ->
                            FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isBlank() || contact.isBlank()) {
                            err = "Name and contact are required."
                        } else {
                            onSaveCustomer(
                                CustomerEntity(
                                    id = editing?.id ?: 0L,
                                    retailerId = retailerId,
                                    name = name.trim(),
                                    platform = platform,
                                    contact = contact.trim(),
                                    address = address.trim(),
                                    orderCount = editing?.orderCount ?: 0,
                                    totalSpent = editing?.totalSpent ?: 0.0,
                                    lastMessageAt = editing?.lastMessageAt.orEmpty(),
                                    createdAt = editing?.createdAt ?: DateTimeUtils.nowIso()
                                )
                            )
                            showEditor = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { cust ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${cust.name}?") },
            text = { Text("This removes the customer contact record from your CRM.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(cust.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRedText)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}
