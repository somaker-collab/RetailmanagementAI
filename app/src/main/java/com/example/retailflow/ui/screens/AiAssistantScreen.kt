package com.example.retailflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.retailflow.data.BusinessProfileEntity
import com.example.retailflow.data.DateTimeUtils
import com.example.retailflow.data.KnowledgeEntity
import com.example.retailflow.data.RetailerAccountEntity
import com.example.retailflow.ui.components.PillBadge
import com.example.retailflow.ui.model.AiSandboxState
import com.example.retailflow.ui.theme.BorderLight
import com.example.retailflow.ui.theme.CardSurface
import com.example.retailflow.ui.theme.ErrorRedBg
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.LiveGreenBg
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlue
import com.example.retailflow.ui.theme.PrimaryBlueSoft
import com.example.retailflow.ui.theme.SlateDark
import com.example.retailflow.ui.theme.SlateMuted

@Composable
fun AiAssistantScreen(
    account: RetailerAccountEntity,
    profile: BusinessProfileEntity?,
    knowledge: List<KnowledgeEntity>,
    sandboxState: AiSandboxState,
    onSaveProfile: (BusinessProfileEntity, String, String) -> Unit,
    onToggleAiActive: (Boolean) -> Unit,
    onAddKnowledge: (String, String) -> Unit,
    onDeleteKnowledge: (Long) -> Unit,
    onSendSandboxMessage: (String) -> Unit,
    onClearSandbox: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = CardSurface, border = BorderStroke(1.dp, BorderLight)) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Assistant Studio", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                        Text(
                            if (account.aiActive) "Active across connected channels" else "Paused — turn on to auto-reply",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (account.aiActive) LiveGreenText else SlateMuted
                        )
                    }
                    Switch(
                        checked = account.aiActive,
                        onCheckedChange = onToggleAiActive,
                        modifier = Modifier.testTag("ai_master_toggle")
                    )
                }
                TabRow(selectedTabIndex = tabIndex, containerColor = CardSurface, contentColor = PrimaryBlue) {
                    Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Instructions & Info") })
                    Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Knowledge (${knowledge.size})") })
                    Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Test AI") })
                }
            }
        }

        when (tabIndex) {
            0 -> BusinessInfoInstructionsTab(account, profile, onSaveProfile)
            1 -> KnowledgeNotesTab(knowledge, onAddKnowledge, onDeleteKnowledge)
            2 -> SandboxChatTab(sandboxState, onSendSandboxMessage, onClearSandbox)
        }
    }
}

@Composable
private fun BusinessInfoInstructionsTab(
    account: RetailerAccountEntity,
    profile: BusinessProfileEntity?,
    onSaveProfile: (BusinessProfileEntity, String, String) -> Unit
) {
    val p = profile ?: BusinessProfileEntity(retailerId = account.retailerId, businessName = account.businessName, updatedAt = DateTimeUtils.nowIso())
    var businessName by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.businessName.ifBlank { account.businessName }) }
    var description by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.description) }
    var location by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.location) }
    var openingHours by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.openingHours) }
    var phone by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.phone) }
    var deliveryAreas by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.deliveryAreas) }
    var deliveryCharge by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.deliveryCharge.toString()) }
    var paymentMethods by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.paymentMethods) }
    var returnPolicy by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.returnPolicy) }
    var exchangePolicy by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.exchangePolicy) }
    var refundPolicy by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.refundPolicy) }
    var faqs by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.faqs) }
    var aiInstructions by remember(p.retailerId, p.updatedAt) { mutableStateOf(p.aiInstructions) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Custom AI Instructions", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    }
                    OutlinedTextField(
                        value = aiInstructions,
                        onValueChange = { aiInstructions = it },
                        label = { Text("How should your AI behave?") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("ai_instructions_input")
                    )
                    Text("Changes apply immediately to subsequent customer replies.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                }
            }
        }

        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business Information (12 fields)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Business Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Business Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = openingHours, onValueChange = { openingHours = it }, label = { Text("Opening Hours") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = deliveryAreas, onValueChange = { deliveryAreas = it }, label = { Text("Delivery Areas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = deliveryCharge,
                        onValueChange = { deliveryCharge = it },
                        label = { Text("Delivery Charge (${account.currency})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = paymentMethods, onValueChange = { paymentMethods = it }, label = { Text("Payment Methods") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = returnPolicy, onValueChange = { returnPolicy = it }, label = { Text("Return Policy") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = exchangePolicy, onValueChange = { exchangePolicy = it }, label = { Text("Exchange Policy") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = refundPolicy, onValueChange = { refundPolicy = it }, label = { Text("Refund Policy") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = faqs, onValueChange = { faqs = it }, label = { Text("Frequently Asked Questions") }, minLines = 3, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onSaveProfile(
                                p.copy(
                                    businessName = businessName,
                                    description = description,
                                    location = location,
                                    openingHours = openingHours,
                                    phone = phone,
                                    deliveryAreas = deliveryAreas,
                                    deliveryCharge = (deliveryCharge.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                    paymentMethods = paymentMethods,
                                    returnPolicy = returnPolicy,
                                    exchangePolicy = exchangePolicy,
                                    refundPolicy = refundPolicy,
                                    faqs = faqs,
                                    aiInstructions = aiInstructions,
                                    aiActive = account.aiActive
                                ),
                                account.category,
                                account.currency
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_ai_profile_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Instructions & Business Info", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun KnowledgeNotesTab(
    knowledge: List<KnowledgeEntity>,
    onAddKnowledge: (String, String) -> Unit,
    onDeleteKnowledge: (Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, BorderLight)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add Custom Knowledge Note", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                    if (err.isNotBlank()) Text(err, style = MaterialTheme.typography.bodySmall, color = ErrorRedText)
                    OutlinedTextField(value = title, onValueChange = { title = it; err = "" }, label = { Text("Title (e.g. Festival Offer)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = content, onValueChange = { content = it; err = "" }, label = { Text("Details") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (title.isBlank() || content.isBlank()) {
                                err = "Enter both a title and details."
                            } else {
                                onAddKnowledge(title, content)
                                title = ""
                                content = ""
                                err = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Knowledge Note") }
                }
            }
        }
        if (knowledge.isEmpty()) {
            item { EmptyCard("No custom knowledge notes yet. Add promos, size charts, or store FAQs above.") }
        } else {
            items(knowledge, key = { it.id }) { k ->
                Surface(color = CardSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, BorderLight), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(k.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SlateDark)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(k.content, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        IconButton(onClick = { onDeleteKnowledge(k.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = ErrorRedText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SandboxChatTab(
    state: AiSandboxState,
    onSend: (String) -> Unit,
    onClear: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Try English, Nepali, or order placement", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            TextButton(onClick = onClear) { Text("Clear", color = PrimaryBlue) }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.messages.isEmpty()) {
                item { EmptyCard("Send a message like \"Do you have shoes?\" or \"Yo saman ko price kati ho?\" to test your Gemini AI with real catalog data.") }
            }
            items(state.messages, key = { it.id }) { msg ->
                val isUser = msg.sender == "customer"
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
                    Surface(
                        color = if (isUser) PrimaryBlue else PrimaryBlueSoft,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (msg.actionBadge.isNotBlank()) {
                                PillBadge(msg.actionBadge, LiveGreenBg, LiveGreenText)
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = if (isUser) CardSurface else SlateDark)
                        }
                    }
                }
            }
            if (state.error.isNotBlank()) {
                item {
                    Surface(color = ErrorRedBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(state.error, color = ErrorRedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
        Surface(color = CardSurface, border = BorderStroke(1.dp, BorderLight)) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask AI as a customer...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = { if (input.isNotBlank()) { onSend(input); input = "" } },
                    enabled = !state.isLoading && input.isNotBlank(),
                    modifier = Modifier.testTag("sandbox_send_button")
                ) {
                    if (state.isLoading) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    else Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send test message", tint = PrimaryBlue)
                }
            }
        }
    }
}
