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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AgreementRecord
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.FinanceCategory
import com.example.data.PaymentRecord
import com.example.data.StaffMember
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchField
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite

@Composable
fun CustomersScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    customers: List<Customer>,
    agreements: List<AgreementRecord>,
    payments: List<PaymentRecord>,
    isBusy: Boolean,
    onSaveCustomer: (
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        vehicleNumber: String,
        vehicleDetails: String,
        category: FinanceCategory,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteCustomer: (Customer) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<FinanceCategory?>(null) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var viewingCustomer by remember { mutableStateOf<Customer?>(null) }
    var deleteTarget by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(customers, searchQuery, categoryFilter) {
        val q = searchQuery.trim().lowercase()
        customers.filter { c ->
            (categoryFilter == null || c.category == categoryFilter) &&
                (q.isEmpty() || c.fullName.lowercase().contains(q) || c.mobile.contains(q) || c.vehicleNumber.lowercase().contains(q))
        }
    }

    if (showForm) {
        CustomerFormDialog(
            initial = editingCustomer,
            isBusy = isBusy,
            onDismiss = { showForm = false; editingCustomer = null },
            onSave = { name, mobile, address, vehNo, vehDet, cat, notes ->
                onSaveCustomer(editingCustomer?.id, name, mobile, address, vehNo, vehDet, cat, notes) {
                    showForm = false
                    editingCustomer = null
                }
            }
        )
    }

    viewingCustomer?.let { cust ->
        CustomerDetailDialog(
            customer = cust,
            agreements = agreements.filter { it.customerId == cust.id },
            payments = payments.filter { it.customerId == cust.id },
            canEdit = currentStaff.staffRole.isAdmin || cust.createdByUid == currentStaff.authUid,
            canDelete = currentStaff.staffRole.isAdmin,
            onEdit = {
                viewingCustomer = null
                editingCustomer = cust
                showForm = true
            },
            onDelete = {
                viewingCustomer = null
                deleteTarget = cust
            },
            onDismiss = { viewingCustomer = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Customer?",
            message = "Permanently remove ${target.fullName} (${target.mobile})? This action is logged in the audit trail.",
            onConfirm = {
                onDeleteCustomer(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCustomer = null; showForm = true },
                containerColor = NavyPrimary,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Customer")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(AppLabels.customers(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search by name, mobile, or vehicle number"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All (${customers.size})") }
                )
                FinanceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat.label.substringBefore(" Finance")) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Groups,
                    title = "No customers found",
                    subtitle = "Add your first customer under Vehicle Mortgage, Property Lock & Key, Personal, or Private Finance.",
                    actionLabel = "Add Customer",
                    onAction = { editingCustomer = null; showForm = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.id }) { cust ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().clickable { viewingCustomer = cust }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cust.fullName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, modifier = Modifier.weight(1f))
                                    StatusPill(text = cust.category.label.substringBefore(" Finance"), bgColor = GoldContainer, textColor = GoldOnContainer)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Call, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(15.dp))
                                    Text(cust.mobile, style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                    if (cust.vehicleNumber.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(Icons.Outlined.DirectionsCar, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(15.dp))
                                        Text(cust.vehicleNumber, style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Home, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                    Text(cust.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
private fun CustomerFormDialog(
    initial: Customer?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, FinanceCategory, String) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var vehicleNumber by remember { mutableStateOf(initial?.vehicleNumber ?: "") }
    var vehicleDetails by remember { mutableStateOf(initial?.vehicleDetails ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: FinanceCategory.VEHICLE_MORTGAGE) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add New Customer" else "Edit Customer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Customer Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_mobile_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address *") },
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = "${category.label} (${category.labelMr})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Finance Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        FinanceCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.label}\n${cat.labelMr}") },
                                onClick = { category = cat; expanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it },
                    label = { Text("Vehicle Number (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vehicleDetails,
                    onValueChange = { vehicleDetails = it },
                    label = { Text("Vehicle Details (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Customer Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, mobile, address, vehicleNumber, vehicleDetails, category, notes) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("save_customer_button")
            ) { Text("Save Customer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CustomerDetailDialog(
    customer: Customer,
    agreements: List<AgreementRecord>,
    payments: List<PaymentRecord>,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(customer.fullName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (canEdit) {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit Customer") }
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete Customer", tint = MaterialTheme.colorScheme.error) }
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(text = "${customer.category.label} / ${customer.category.labelMr}", bgColor = GoldContainer, textColor = GoldOnContainer)
                Text("Mobile: ${customer.mobile}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Address: ${customer.address}", style = MaterialTheme.typography.bodySmall)
                if (customer.vehicleNumber.isNotBlank()) Text("Vehicle: ${customer.vehicleNumber} ${customer.vehicleDetails}", style = MaterialTheme.typography.bodySmall)
                if (customer.notes.isNotBlank()) Text("Notes: ${customer.notes}", style = MaterialTheme.typography.bodySmall)
                Text("Added by: ${customer.createdByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                HorizontalDivider()
                Text("Agreement History (${agreements.size})", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                if (agreements.isEmpty()) Text("No agreements generated yet.", style = MaterialTheme.typography.bodySmall)
                else agreements.forEach { ag ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Description, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Text("${ag.agreementNumber} • ${ag.agreementDate}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider()
                Text("Payment History (${payments.size})", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                if (payments.isEmpty()) Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall)
                else payments.forEach { pay ->
                    Text(
                        "${pay.receiptNumber} • ${DateFormatUtils.formatInr(pay.amountReceived)} (${pay.mode.label}) • ${pay.paymentDate} [${pay.status.label}]",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onDismiss) { Text("Close") } }
    )
}
