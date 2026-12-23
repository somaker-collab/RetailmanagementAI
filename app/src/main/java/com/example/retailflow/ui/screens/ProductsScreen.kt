package com.example.retailflow.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.ProductEntity
import com.example.retailflow.ui.components.PillBadge
import com.example.retailflow.ui.components.ProductImage
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedBg
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenBg
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.WarningAmberBg
import com.example.retailflow.ui.theme.WarningAmberText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    retailerId: String,
    currency: String,
    products: List<ProductEntity>,
    onSaveProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (Long) -> Unit,
    onSetArchived: (Long, Boolean) -> Unit,
    onSetAvailable: (Long, Boolean) -> Unit,
    onAdjustStock: (Long, Int) -> Unit,
    onCopyImage: (Uri, (String) -> Unit) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Active") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    val filtered = remember(products, search, filter) {
        products.filter { p ->
            val matchesFilter = when (filter) {
                "Active" -> !p.archived
                "Low Stock" -> !p.archived && p.stock <= 5
                "Archived" -> p.archived
                else -> !p.archived && p.category.equals(filter, ignoreCase = true)
            }
            val q = search.trim().lowercase()
            val matchesQuery = q.isEmpty() || p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) || p.category.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val categories = remember(products) {
        listOf("Active", "Low Stock", "Archived") + products.map { it.category }.filter { it.isNotBlank() }.distinct().take(6)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Products",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = SlateDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, SKU, or category") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("products_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = filter == cat,
                            onClick = { filter = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyCard("No products match this view. Tap + to add your first product with images, prices, stock, and variants.")
                }
            } else {
                items(filtered, key = { it.id }) { product ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProductImage(imagePath = product.imagePath, contentDescription = product.name, size = 68.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SlateDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${product.category}${if (product.sku.isNotBlank()) " · SKU ${product.sku}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = CurrencyFormatter.format(product.effectivePrice, currency),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = PrimaryBlue
                                        )
                                        if (product.discountPrice > 0 && product.discountPrice < product.sellingPrice) {
                                            Text(
                                                text = CurrencyFormatter.format(product.sellingPrice, currency),
                                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                                color = SlateMuted
                                            )
                                        }
                                        val (stockBg, stockFg) = when {
                                            product.stock <= 0 -> ErrorRedBg to ErrorRedText
                                            product.stock <= 5 -> WarningAmberBg to WarningAmberText
                                            else -> LiveGreenBg to LiveGreenText
                                        }
                                        PillBadge(
                                            text = if (product.stock <= 0) "Out" else "Stock ${product.stock}",
                                            backgroundColor = stockBg,
                                            contentColor = stockFg
                                        )
                                    }
                                }
                            }
                            if (product.sizes.isNotBlank() || product.colours.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = listOfNotNull(
                                        product.sizes.takeIf { it.isNotBlank() }?.let { "Sizes: $it" },
                                        product.colours.takeIf { it.isNotBlank() }?.let { "Colours: $it" }
                                    ).joinToString("  ·  "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Stock",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SlateMuted
                                    )
                                    IconButton(
                                        onClick = { onAdjustStock(product.id, -1) },
                                        enabled = product.stock > 0,
                                        modifier = Modifier.testTag("stock_dec_${product.id}")
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease stock", tint = SlateDark)
                                    }
                                    Text(
                                        text = "${product.stock}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = SlateDark
                                    )
                                    IconButton(
                                        onClick = { onAdjustStock(product.id, 1) },
                                        modifier = Modifier.testTag("stock_inc_${product.id}")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase stock", tint = PrimaryBlue)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (product.available) "Live" else "Hidden",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (product.available) LiveGreenText else SlateMuted
                                    )
                                    Switch(
                                        checked = product.available,
                                        onCheckedChange = { onSetAvailable(product.id, it) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { editingProduct = product; showSheet = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit product", tint = PrimaryBlue)
                                }
                                IconButton(onClick = { onSetArchived(product.id, !product.archived) }) {
                                    Icon(
                                        imageVector = if (product.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                        contentDescription = if (product.archived) "Restore" else "Archive",
                                        tint = SlateMuted
                                    )
                                }
                                IconButton(onClick = { deleteTarget = product }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete product", tint = ErrorRedText)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editingProduct = null; showSheet = true },
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add product")
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes the product permanently from your catalog. Consider archiving if you want to keep history.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRedText)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    if (showSheet) {
        ProductEditorSheet(
            retailerId = retailerId,
            currency = currency,
            existing = editingProduct,
            onDismiss = { showSheet = false },
            onSave = {
                onSaveProduct(it)
                showSheet = false
            },
            onCopyImage = onCopyImage
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    retailerId: String,
    currency: String,
    existing: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit,
    onCopyImage: (Uri, (String) -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var sellingPrice by remember { mutableStateOf(existing?.sellingPrice?.takeIf { it > 0 }?.toString().orEmpty()) }
    var originalPrice by remember { mutableStateOf(existing?.originalPrice?.takeIf { it > 0 }?.toString().orEmpty()) }
    var discountPrice by remember { mutableStateOf(existing?.discountPrice?.takeIf { it > 0 }?.toString().orEmpty()) }
    var category by remember { mutableStateOf(existing?.category.orEmpty().ifBlank { "General" }) }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var stock by remember { mutableStateOf((existing?.stock ?: 10).toString()) }
    var sizes by remember { mutableStateOf(existing?.sizes.orEmpty()) }
    var colours by remember { mutableStateOf(existing?.colours.orEmpty()) }
    var variants by remember { mutableStateOf(existing?.variants.orEmpty()) }
    var imagePath by remember { mutableStateOf(existing?.imagePath.orEmpty()) }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var validationError by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onCopyImage(uri) { savedPath -> imagePath = savedPath }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (existing == null) "Add Product" else "Edit Product",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = SlateDark
            )

            if (validationError.isNotBlank()) {
                Surface(color = ErrorRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(validationError, color = ErrorRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProductImage(imagePath = imagePath, contentDescription = "Selected product image", size = 72.dp)
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imagePath.isBlank()) "Pick Image" else "Change")
                }
                if (imagePath.isNotBlank()) {
                    TextButton(onClick = { imagePath = "" }) { Text("Remove", color = ErrorRedText) }
                }
            }

            OutlinedTextField(value = name, onValueChange = { name = it; validationError = "" }, label = { Text("Product Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sellingPrice, onValueChange = { sellingPrice = it; validationError = "" },
                    label = { Text("Selling ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discountPrice, onValueChange = { discountPrice = it; validationError = "" },
                    label = { Text("Discount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = originalPrice, onValueChange = { originalPrice = it },
                    label = { Text("Original ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stock, onValueChange = { stock = it; validationError = "" },
                    label = { Text("Stock *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = sizes, onValueChange = { sizes = it }, label = { Text("Sizes (e.g. S,M,L)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = colours, onValueChange = { colours = it }, label = { Text("Colours") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = variants, onValueChange = { variants = it }, label = { Text("Other Variants") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Available for AI orders", style = MaterialTheme.typography.bodyMedium, color = SlateDark)
                Switch(checked = available, onCheckedChange = { available = it })
            }

            Button(
                onClick = {
                    val sell = sellingPrice.toDoubleOrNull()
                    val disc = discountPrice.toDoubleOrNull() ?: 0.0
                    val stk = stock.toIntOrNull()
                    when {
                        name.isBlank() -> validationError = "Enter a product name."
                        sell == null || sell <= 0.0 -> validationError = "Enter a valid selling price greater than 0."
                        disc < 0.0 || (disc > 0.0 && disc >= sell) -> validationError = "Discount price must be lower than the selling price."
                        stk == null || stk < 0 -> validationError = "Stock must be 0 or higher."
                        else -> {
                            val now = DateTimeUtils.nowIso()
                            onSave(
                                ProductEntity(
                                    id = existing?.id ?: 0L,
                                    retailerId = retailerId,
                                    name = name.trim(),
                                    description = description.trim(),
                                    sellingPrice = sell,
                                    originalPrice = (originalPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                    discountPrice = disc,
                                    category = category.trim().ifBlank { "General" },
                                    sku = sku.trim(),
                                    stock = stk,
                                    sizes = sizes.trim(),
                                    colours = colours.trim(),
                                    variants = variants.trim(),
                                    available = available,
                                    archived = existing?.archived ?: false,
                                    imagePath = imagePath,
                                    createdAt = existing?.createdAt ?: now,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_product_button")
            ) {
                Text(if (existing == null) "Save Product" else "Update Product", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
