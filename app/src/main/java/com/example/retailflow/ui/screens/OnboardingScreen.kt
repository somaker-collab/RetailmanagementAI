package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.AutoReplySettings
import com.example.retailflow.data.BusinessProfileEntity
import com.example.retailflow.data.CurrencyFormatter
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.ProductEntity
import com.example.retailflow.data.RetailerAccountEntity
import com.example.retailflow.service.SocialAutoReplyService
import com.example.retailflow.ui.components.NotificationAccessDisclosureDialog
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CanvasBackground
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.LiveGreenBg
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted

private val BUSINESS_CATEGORIES = listOf(
    "Clothing & Apparel", "Shoes & Footwear", "Electronics", "Cosmetics & Beauty",
    "Grocery & Mart", "Home & Living", "Other"
)

@Composable
fun OnboardingScreen(
    account: RetailerAccountEntity,
    profile: BusinessProfileEntity?,
    products: List<ProductEntity>,
    settings: AutoReplySettings,
    onSaveStep: (
        step: Int,
        completed: Boolean,
        aiActive: Boolean,
        businessName: String?,
        category: String?,
        location: String?,
        aiInstructions: String?
    ) -> Unit,
    onQuickAddProduct: (ProductEntity) -> Unit,
    onToggleMasterAutoReply: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var step by remember(account.retailerId) { mutableIntStateOf(account.onboardingStep.coerceIn(1, 7)) }
    var businessName by remember(account.retailerId) { mutableStateOf(account.businessName) }
    var category by remember(account.retailerId) { mutableStateOf(account.category.ifBlank { "Clothing & Apparel" }) }
    var location by remember(account.retailerId) { mutableStateOf(account.location) }
    var aiInstructions by remember(account.retailerId) {
        mutableStateOf(profile?.aiInstructions?.ifBlank { BusinessProfileEntity.DEFAULT_AI_INSTRUCTIONS }
            ?: BusinessProfileEntity.DEFAULT_AI_INSTRUCTIONS)
    }
    var activateAi by remember { mutableStateOf(true) }
    var showNotificationAccessDisclosure by remember { mutableStateOf(false) }
    var enableAutoReplyAfterDisclosure by remember { mutableStateOf(false) }
    var pendingAutoReplyEnable by remember { mutableStateOf(false) }

    // Step 4 inline product fields
    var prodName by remember { mutableStateOf("") }
    var prodPrice by remember { mutableStateOf("") }
    var prodStock by remember { mutableStateOf("10") }
    var prodError by remember { mutableStateOf("") }

    // Step 6 live notification permission status refreshed on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotifAccess by remember { mutableStateOf(SocialAutoReplyService.isNotificationAccessEnabled(context)) }
    DisposableEffect(lifecycleOwner, pendingAutoReplyEnable) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val accessGranted = SocialAutoReplyService.isNotificationAccessEnabled(context)
                hasNotifAccess = accessGranted
                if (pendingAutoReplyEnable) {
                    if (accessGranted) onToggleMasterAutoReply(true)
                    pendingAutoReplyEnable = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showNotificationAccessDisclosure) {
        NotificationAccessDisclosureDialog(
            onDismiss = {
                showNotificationAccessDisclosure = false
                enableAutoReplyAfterDisclosure = false
            },
            onContinue = {
                showNotificationAccessDisclosure = false
                if (enableAutoReplyAfterDisclosure && hasNotifAccess) {
                    onToggleMasterAutoReply(true)
                } else {
                    pendingAutoReplyEnable = enableAutoReplyAfterDisclosure
                    SocialAutoReplyService.openNotificationAccessSettings(context)
                }
                enableAutoReplyAfterDisclosure = false
            }
        )
    }

    val progress = step / 7f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Store Setup · Step $step of 7",
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryBlue,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = PrimaryBlue,
                trackColor = BorderLight,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                color = CardSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    when (step) {
                        1 -> {
                            StepHeader("What's your business name?", "This name appears to customers across your inbox and AI replies.")
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it },
                                label = { Text("Business Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_business_name")
                            )
                        }
                        2 -> {
                            StepHeader("Choose your business category", "Helps the AI tailor recommendations and questions.")
                            BUSINESS_CATEGORIES.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { cat ->
                                        FilterChip(
                                            selected = category == cat,
                                            onClick = { category = cat },
                                            label = { Text(cat, maxLines = 1) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                        3 -> {
                            StepHeader("Where is your store located?", "Used for delivery answers and customer pickup info.")
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it },
                                label = { Text("City / Area / Address") },
                                placeholder = { Text("e.g., New Road, Kathmandu") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_location")
                            )
                        }
                        4 -> {
                            StepHeader("Add your first product", "Your AI only quotes real products, prices & stock from your catalog.")
                            OutlinedTextField(
                                value = prodName,
                                onValueChange = { prodName = it },
                                label = { Text("Product Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = prodPrice,
                                    onValueChange = { prodPrice = it },
                                    label = { Text("Price (${account.currency})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = prodStock,
                                    onValueChange = { prodStock = it },
                                    label = { Text("Stock") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (prodError.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(prodError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    val price = prodPrice.toDoubleOrNull() ?: 0.0
                                    val stock = prodStock.toIntOrNull() ?: -1
                                    when {
                                        prodName.isBlank() -> prodError = "Enter a product name."
                                        price <= 0.0 -> prodError = "Enter a selling price greater than 0."
                                        stock < 0 -> prodError = "Stock must be 0 or higher."
                                        else -> {
                                            val now = DateTimeUtils.nowIso()
                                            onQuickAddProduct(
                                                ProductEntity(
                                                    retailerId = account.retailerId,
                                                    name = prodName.trim(),
                                                    sellingPrice = price,
                                                    stock = stock,
                                                    category = category,
                                                    createdAt = now,
                                                    updatedAt = now
                                                )
                                            )
                                            prodName = ""
                                            prodPrice = ""
                                            prodStock = "10"
                                            prodError = ""
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Product")
                            }
                            if (products.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Added (${products.size}):", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                Spacer(modifier = Modifier.height(6.dp))
                                products.take(4).forEach { p ->
                                    Text(
                                        text = "• ${p.name} — ${CurrencyFormatter.format(p.effectivePrice, account.currency)} (${p.stock} in stock)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateDark
                                    )
                                }
                            }
                        }
                        5 -> {
                            StepHeader("Configure your AI instructions", "Tell the Gemini AI how to greet customers, answer questions & take orders.")
                            OutlinedTextField(
                                value = aiInstructions,
                                onValueChange = { aiInstructions = it },
                                label = { Text("Custom AI Instructions") },
                                minLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_ai_instructions")
                            )
                        }
                        6 -> {
                            StepHeader("Connect social channels", "Optionally enable automatic replies for WhatsApp, Instagram, and Facebook Messenger, or add Meta API keys later in Settings.")
                            val hasAccess = hasNotifAccess
                            Surface(
                                color = if (hasAccess) LiveGreenBg else CanvasBackground,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-Reply via Notifications", fontWeight = FontWeight.SemiBold, color = SlateDark)
                                        Text(
                                            if (hasAccess) "Notification Access granted" else "Optional: grant access for automatic replies",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasAccess) LiveGreenText else SlateMuted
                                        )
                                    }
                                    Switch(
                                        checked = settings.masterEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) {
                                                enableAutoReplyAfterDisclosure = true
                                                showNotificationAccessDisclosure = true
                                            } else {
                                                onToggleMasterAutoReply(false)
                                            }
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    enableAutoReplyAfterDisclosure = false
                                    showNotificationAccessDisclosure = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Notification Access Settings")
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Android gives the app access to notification contents. Only supported social-app messages with direct-reply actions are processed; message text may be sent to Firebase AI to generate replies. You can skip or revoke access anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Meta Cloud API: WhatsApp (${if (settings.isWhatsappApiConfigured) "Configured" else "Setup required"}), " +
                                    "Instagram (${if (settings.isInstagramApiConfigured) "Configured" else "Setup required"}), " +
                                    "Facebook (${if (settings.isFacebookApiConfigured) "Configured" else "Setup required"}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        7 -> {
                            StepHeader("Ready to launch!", "Review your setup and activate your AI sales assistant.")
                            SummaryLine("Business", businessName)
                            SummaryLine("Category", category)
                            SummaryLine("Location", location.ifBlank { "Not set yet" })
                            SummaryLine("Products", "${products.size} listed")
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = LiveGreenBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = LiveGreenText)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text("Activate AI Assistant", fontWeight = FontWeight.Bold, color = SlateDark)
                                            Text("Start replying automatically to inquiries.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                        }
                                    }
                                    Switch(checked = activateAi, onCheckedChange = { activateAi = it })
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 1) {
                OutlinedButton(
                    onClick = { step -= 1 },
                    modifier = Modifier.height(48.dp)
                ) { Text("Back") }
            } else {
                TextButton(
                    onClick = {
                        onSaveStep(7, true, false, businessName, category, location, aiInstructions)
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Skip Setup", color = SlateMuted) }
            }

            Button(
                onClick = {
                    if (step < 7) {
                        val next = step + 1
                        onSaveStep(next, false, false, businessName, category, location, aiInstructions)
                        step = next
                    } else {
                        onSaveStep(7, true, activateAi, businessName, category, location, aiInstructions)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("onboarding_next_button")
            ) {
                if (step == 7) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Finish & Launch", fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Continue", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = SlateDark
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = SlateMuted
    )
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = SlateDark)
    }
}
