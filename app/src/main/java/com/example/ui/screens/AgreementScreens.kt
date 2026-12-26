package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgreementDraft
import com.example.data.AgreementPlaceholderEngine
import com.example.data.AgreementRecord
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.ExportUtils
import com.example.data.StaffMember
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgreementsScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    masterDraft: AgreementDraft?,
    customers: List<Customer>,
    agreements: List<AgreementRecord>,
    isBusy: Boolean,
    initialTab: Int = 0,
    onSaveDraft: (title: String, bodyText: String) -> Unit,
    onCreateAgreement: (customer: Customer, agreementDate: String, vehicleNumber: String, rendered: String, onCreated: (AgreementRecord) -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var draftTitle by remember { mutableStateOf(masterDraft?.title ?: "Master Security Agreement Draft") }
    var draftBody by remember { mutableStateOf(masterDraft?.bodyText ?: "") }
    var previewRecord by remember { mutableStateOf<AgreementRecord?>(null) }

    LaunchedEffect(masterDraft?.updatedAt, masterDraft?.bodyText) {
        if (masterDraft != null) {
            draftTitle = masterDraft.title
            draftBody = masterDraft.bodyText
        }
    }

    // Generate state
    var selectedCustomer by remember { mutableStateOf<Customer?>(customers.firstOrNull()) }
    var custDropdown by remember { mutableStateOf(false) }
    var agDate by remember { mutableStateOf(DateFormatUtils.todayKey()) }
    var vehNo by remember { mutableStateOf(selectedCustomer?.vehicleNumber ?: "") }
    val renderedPreview = remember(draftBody, selectedCustomer, agDate, vehNo) {
        AgreementPlaceholderEngine.render(
            template = masterDraft?.bodyText ?: draftBody,
            customerName = selectedCustomer?.fullName ?: "",
            mobile = selectedCustomer?.mobile ?: "",
            agreementDate = agDate,
            vehicleNumber = vehNo
        )
    }

    previewRecord?.let { rec ->
        AgreementPreviewDialog(
            record = rec,
            onDismiss = { previewRecord = null },
            onExportPdf = {
                ExportUtils.generateTextPdf(
                    context = context,
                    fileName = "agreement_${rec.agreementNumber}.pdf",
                    documentTitle = "Agreement • ${rec.agreementNumber} • ${rec.customerName}",
                    bodyContent = rec.renderedContent
                ).onSuccess { file ->
                    ExportUtils.shareFile(context, file, "application/pdf", "Agreement ${rec.agreementNumber}")
                }.onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onPrint = {
                ExportUtils.generateTextPdf(
                    context = context,
                    fileName = "print_${rec.agreementNumber}.pdf",
                    documentTitle = "Agreement • ${rec.agreementNumber}",
                    bodyContent = rec.renderedContent
                ).onSuccess { file ->
                    ExportUtils.printPdfFile(context, file, "Agreement ${rec.agreementNumber}")
                }.onFailure { onMessage("Print failed: ${it.localizedMessage}") }
            }
        )
    }

    val isAdmin = currentStaff.staffRole.isAdmin
    val canGenerate = isAdmin || currentStaff.canGenerateAgreement

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(AppLabels.agreements(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Text("Editable legal draft with automatic placeholder replacement (no invented clauses).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Master Draft") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Generate") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Saved (${agreements.size})") })
        }

        when (selectedTab) {
            0 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isAdmin) {
                        StatusPill(text = "View Only • Only Admins can edit the master draft", bgColor = GoldContainer, textColor = GoldOnContainer)
                    }
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { if (isAdmin) draftTitle = it },
                        readOnly = !isAdmin,
                        label = { Text("Draft Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isAdmin) {
                        Text("Tap to insert placeholders:", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("{CUSTOMER_NAME}", "{MOBILE}", "{AGREEMENT_DATE}", "{VEHICLE_NUMBER}").forEach { token ->
                                AssistChip(
                                    onClick = { draftBody = if (draftBody.isBlank()) token else "$draftBody $token" },
                                    label = { Text(token, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = draftBody,
                        onValueChange = { if (isAdmin) draftBody = it },
                        readOnly = !isAdmin,
                        label = { Text("Agreement Draft Content (Paste or Type Here)") },
                        minLines = 12,
                        modifier = Modifier.fillMaxWidth().testTag("agreement_draft_input")
                    )
                    if (isAdmin) {
                        Button(
                            onClick = { onSaveDraft(draftTitle, draftBody) },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_draft_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save Master Agreement Draft")
                        }
                    }
                }
            }
            1 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!canGenerate) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Description,
                            title = "Permission Required",
                            subtitle = "Only authorized Admins or employees with Agreement Permission can generate agreements."
                        )
                    } else if (customers.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Description,
                            title = "Add a customer first",
                            subtitle = "Select a saved customer profile to replace placeholders and save the agreement under their profile."
                        )
                    } else {
                        ExposedDropdownMenuBox(expanded = custDropdown, onExpandedChange = { custDropdown = it }) {
                            OutlinedTextField(
                                value = selectedCustomer?.let { "${it.fullName} (${it.mobile})" } ?: "Select Customer",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Customer") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(custDropdown) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = custDropdown, onDismissRequest = { custDropdown = false }) {
                                customers.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.fullName} • ${c.mobile}") },
                                        onClick = {
                                            selectedCustomer = c
                                            vehNo = c.vehicleNumber
                                            custDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = agDate, onValueChange = { agDate = it }, label = { Text("Agreement Date") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = vehNo, onValueChange = { vehNo = it }, label = { Text("Vehicle No.") }, singleLine = true, modifier = Modifier.weight(1f))
                        }

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Live Preview (Exact Saved Draft)", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                Text(renderedPreview, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Button(
                            onClick = {
                                val cust = selectedCustomer ?: return@Button
                                onCreateAgreement(cust, agDate, vehNo, renderedPreview) { rec ->
                                    previewRecord = rec
                                    selectedTab = 2
                                }
                            },
                            enabled = !isBusy && selectedCustomer != null && renderedPreview.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_agreement_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save & Preview Agreement")
                        }
                    }
                }
            }
            2 -> {
                if (agreements.isEmpty()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Description,
                            title = "No saved agreements",
                            subtitle = "Generate an agreement from your master draft to save, export PDF, or print."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(agreements, key = { it.id }) { ag ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth().clickable { previewRecord = ag }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ag.customerName, style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                                        Text("${ag.agreementNumber} • ${ag.mobile}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                        Text("${ag.agreementDate} • By ${ag.createdByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(text = "Preview", bgColor = GoldContainer, textColor = GoldOnContainer)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgreementPreviewDialog(
    record: AgreementRecord,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agreement • ${record.agreementNumber}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${record.customerName} (${record.mobile})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Text("Date: ${record.agreementDate}${if (record.vehicleNumber.isNotBlank()) "  •  Vehicle: ${record.vehicleNumber}" else ""}", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(record.renderedContent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                    OutlinedButton(
                        onClick = onPrint,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
