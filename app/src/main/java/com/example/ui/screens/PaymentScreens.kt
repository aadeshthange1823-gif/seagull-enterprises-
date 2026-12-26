package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.ExportUtils
import com.example.data.PaymentMode
import com.example.data.PaymentRecord
import com.example.data.StaffMember
import com.example.data.VerificationStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun PaymentsScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    customers: List<Customer>,
    payments: List<PaymentRecord>,
    isBusy: Boolean,
    initialTab: Int = 0,
    onAddPayment: (Customer, Double, String, PaymentMode, String, String, (PaymentRecord) -> Unit) -> Unit,
    onVerifyPayment: (PaymentRecord, VerificationStatus) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingReceipt by remember { mutableStateOf<PaymentRecord?>(null) }
    val isAdmin = currentStaff.staffRole.isAdmin

    val totalVerified = remember(payments) { payments.filter { it.status == VerificationStatus.VERIFIED }.sumOf { it.amountReceived } }
    val totalPending = remember(payments) { payments.filter { it.status == VerificationStatus.PENDING }.sumOf { it.amountReceived } }

    if (showAddDialog) {
        AddPaymentDialog(
            customers = customers,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { cust, amount, pDate, mode, ref, notes ->
                onAddPayment(cust, amount, pDate, mode, ref, notes) { rec ->
                    showAddDialog = false
                    viewingReceipt = rec
                }
            }
        )
    }

    viewingReceipt?.let { rec ->
        ReceiptPreviewDialog(
            payment = rec,
            isAdmin = isAdmin,
            onVerify = { st -> onVerifyPayment(rec, st); viewingReceipt = null },
            onPdf = {
                ExportUtils.generateReceiptPdf(context, rec)
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Receipt ${rec.receiptNumber}") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onPrint = {
                ExportUtils.generateReceiptPdf(context, rec)
                    .onSuccess { ExportUtils.printPdfFile(context, it, "Receipt ${rec.receiptNumber}") }
                    .onFailure { onMessage("Print failed: ${it.localizedMessage}") }
            },
            onDismiss = { viewingReceipt = null }
        )
    }

    Scaffold(
        floatingActionButton = {
            if (customers.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = NavyPrimary,
                    contentColor = PureWhite,
                    modifier = Modifier.testTag("add_payment_fab")
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add Payment") }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (selectedTab == 0) AppLabels.payments(lang) else AppLabels.receipts(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("Verified", DateFormatUtils.formatInr(totalVerified), "${payments.count { it.status == VerificationStatus.VERIFIED }} entries", Icons.Outlined.CheckCircle, StatusSuccess, modifier = Modifier.weight(1f))
                    KpiCard("Pending", DateFormatUtils.formatInr(totalPending), "${payments.count { it.status == VerificationStatus.PENDING }} awaiting", Icons.Outlined.CurrencyRupee, StatusWarning, modifier = Modifier.weight(1f))
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Payments (${payments.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Receipts") })
            }

            if (payments.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No payment entries yet",
                        subtitle = if (customers.isEmpty()) "Add a customer first to record direct payments." else "Tap + to record a direct payment and generate a PDF receipt.",
                        actionLabel = if (customers.isNotEmpty()) "Record Payment" else null,
                        onAction = if (customers.isNotEmpty()) ({ showAddDialog = true }) else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(payments, key = { it.id }) { pay ->
                        val (bg, fg) = when (pay.status) {
                            VerificationStatus.VERIFIED -> StatusSuccessBg to StatusSuccess
                            VerificationStatus.PENDING -> StatusWarningBg to StatusWarning
                            VerificationStatus.REJECTED -> StatusDangerBg to StatusDanger
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().clickable { viewingReceipt = pay }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(pay.customerName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, modifier = Modifier.weight(1f))
                                    Text(DateFormatUtils.formatInr(pay.amountReceived), style = MaterialTheme.typography.titleMedium, color = NavyPrimary, fontWeight = FontWeight.Bold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${pay.receiptNumber} • ${pay.mode.label} • ${pay.paymentDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StatusPill(text = pay.status.label, bgColor = bg, textColor = fg)
                                }
                                if (selectedTab == 1) {
                                    Text("Tap to view, export PDF, or print official receipt", style = MaterialTheme.typography.bodySmall, color = GoldPrimary)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPaymentDialog(
    customers: List<Customer>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Customer, Double, String, PaymentMode, String, String) -> Unit
) {
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var custMenu by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    var paymentDate by remember { mutableStateOf(DateFormatUtils.todayKey()) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var modeMenu by remember { mutableStateOf(false) }
    var refNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Payment Entry") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = custMenu, onExpandedChange = { custMenu = it }) {
                    OutlinedTextField(
                        value = selectedCustomer?.let { "${it.fullName} (${it.mobile})" } ?: "Select Customer",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Customer *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(custMenu) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = custMenu, onDismissRequest = { custMenu = false }) {
                        customers.forEach { c ->
                            DropdownMenuItem(text = { Text("${c.fullName} • ${c.mobile}") }, onClick = { selectedCustomer = c; custMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount Received (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"))
                OutlinedTextField(value = paymentDate, onValueChange = { paymentDate = it }, label = { Text("Payment Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = modeMenu, onExpandedChange = { modeMenu = it }) {
                    OutlinedTextField(value = "${mode.label} (${mode.labelMr})", onValueChange = {}, readOnly = true, label = { Text("Payment Mode") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(modeMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                    ExposedDropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                        PaymentMode.entries.forEach { m ->
                            DropdownMenuItem(text = { Text("${m.label} (${m.labelMr})") }, onClick = { mode = m; modeMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Reference Number / UTR (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cust = selectedCustomer ?: return@Button
                    val amt = amount.toDoubleOrNull() ?: return@Button
                    onSave(cust, amt, paymentDate, mode, refNo, notes)
                },
                enabled = !isBusy && selectedCustomer != null && (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("save_payment_button")
            ) { Text("Save Receipt") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReceiptPreviewDialog(
    payment: PaymentRecord,
    isAdmin: Boolean,
    onVerify: (VerificationStatus) -> Unit,
    onPdf: () -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payment Receipt", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NavyDeep),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SEAGULL ENTERPRISES PRIVATE FINANCE", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        Text("Receipt: ${payment.receiptNumber}", style = MaterialTheme.typography.labelSmall, color = GoldPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(DateFormatUtils.formatInr(payment.amountReceived), style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    }
                }
                Text("Customer: ${payment.customerName} (${payment.mobile})", style = MaterialTheme.typography.bodyMedium)
                Text("Date: ${payment.paymentDate}  •  Mode: ${payment.mode.label}", style = MaterialTheme.typography.bodySmall)
                if (payment.referenceNumber.isNotBlank()) Text("Ref No: ${payment.referenceNumber}", style = MaterialTheme.typography.bodySmall)
                if (payment.notes.isNotBlank()) Text("Notes: ${payment.notes}", style = MaterialTheme.typography.bodySmall)
                StatusPill(text = "Status: ${payment.status.label}", bgColor = GoldContainer, textColor = GoldOnContainer)

                if (isAdmin && payment.status == VerificationStatus.PENDING) {
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onVerify(VerificationStatus.VERIFIED) }, colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess), modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Verify")
                        }
                        OutlinedButton(onClick = { onVerify(VerificationStatus.REJECTED) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Reject", color = StatusDanger)
                        }
                    }
                }
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPdf, colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary), modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                    OutlinedButton(onClick = onPrint, modifier = Modifier.weight(1f).height(48.dp)) {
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
