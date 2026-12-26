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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.QuestionAnswer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.DateFormatUtils
import com.example.data.Enquiry
import com.example.data.EnquiryStatus
import com.example.data.FinanceCategory
import com.example.data.StaffMember
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun EnquiriesScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    enquiries: List<Enquiry>,
    staffList: List<StaffMember>,
    isBusy: Boolean,
    onSaveEnquiry: (
        existingId: String?,
        customerName: String,
        mobile: String,
        serviceRequired: FinanceCategory,
        enquiryDate: String,
        followUpDate: String,
        notes: String,
        assignedEmployeeUid: String,
        assignedEmployeeName: String,
        status: EnquiryStatus,
        onDone: () -> Unit
    ) -> Unit
) {
    var statusFilter by remember { mutableStateOf<EnquiryStatus?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Enquiry?>(null) }

    val filtered = remember(enquiries, statusFilter) {
        enquiries.filter { statusFilter == null || it.enquiryStatus == statusFilter }
    }

    if (showDialog) {
        EnquiryFormDialog(
            initial = editing,
            staffList = staffList.filter { it.active },
            isAdmin = currentStaff.staffRole.isAdmin,
            isBusy = isBusy,
            onDismiss = { showDialog = false; editing = null },
            onSave = { name, mobile, cat, enqDate, fDate, notes, empUid, empName, st ->
                onSaveEnquiry(editing?.id, name, mobile, cat, enqDate, fDate, notes, empUid, empName, st) {
                    showDialog = false
                    editing = null
                }
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = NavyPrimary,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_enquiry_fab")
            ) { Icon(Icons.Outlined.Add, contentDescription = "New Enquiry") }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(AppLabels.enquiries(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${enquiries.size})") }
                )
                EnquiryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text("${st.label} (${enquiries.count { it.enquiryStatus == st }})") }
                    )
                }
            }
            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.QuestionAnswer,
                    title = "No enquiries yet",
                    subtitle = "Log customer enquiries and assign them to employees for follow-up.",
                    actionLabel = "New Enquiry",
                    onAction = { editing = null; showDialog = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.id }) { enq ->
                        val (bg, fg) = when (enq.enquiryStatus) {
                            EnquiryStatus.NEW -> StatusInfoBg to StatusInfo
                            EnquiryStatus.FOLLOW_UP -> StatusWarningBg to StatusWarning
                            EnquiryStatus.CONVERTED -> StatusSuccessBg to StatusSuccess
                            EnquiryStatus.NOT_INTERESTED -> StatusDangerBg to StatusDanger
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().clickable { editing = enq; showDialog = true }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(enq.customerName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, modifier = Modifier.weight(1f))
                                    StatusPill(text = enq.enquiryStatus.label, bgColor = bg, textColor = fg)
                                }
                                Text("${enq.mobile}  •  ${enq.category.label}", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                                Text(
                                    "Enquiry: ${enq.enquiryDate}${if (enq.followUpDate.isNotBlank()) "  •  Follow-up: ${enq.followUpDate}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (enq.assignedEmployeeName.isNotBlank()) {
                                    Text("Assigned to: ${enq.assignedEmployeeName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (enq.notes.isNotBlank()) {
                                    Text(enq.notes, style = MaterialTheme.typography.bodySmall, maxLines = 2)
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
private fun EnquiryFormDialog(
    initial: Enquiry?,
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, FinanceCategory, String, String, String, String, String, EnquiryStatus) -> Unit
) {
    var name by remember { mutableStateOf(initial?.customerName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var cat by remember { mutableStateOf(initial?.category ?: FinanceCategory.PRIVATE_FINANCE) }
    var enquiryDate by remember { mutableStateOf(initial?.enquiryDate?.ifBlank { DateFormatUtils.todayKey() } ?: DateFormatUtils.todayKey()) }
    var followUpDate by remember { mutableStateOf(initial?.followUpDate ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var status by remember { mutableStateOf(initial?.enquiryStatus ?: EnquiryStatus.NEW) }
    var assignedUid by remember { mutableStateOf(initial?.assignedEmployeeUid ?: "") }
    var assignedName by remember { mutableStateOf(initial?.assignedEmployeeName ?: "") }
    var catMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var empMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Customer Enquiry" else "Update Enquiry") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, enabled = initial == null || isAdmin, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, enabled = initial == null || isAdmin, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = catMenu, onExpandedChange = { if (initial == null || isAdmin) catMenu = it }) {
                    OutlinedTextField(value = cat.label, onValueChange = {}, readOnly = true, label = { Text("Service Required") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                    ExposedDropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                        FinanceCategory.entries.forEach { c ->
                            DropdownMenuItem(text = { Text(c.label) }, onClick = { cat = c; catMenu = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = statusMenu, onExpandedChange = { statusMenu = it }) {
                    OutlinedTextField(value = status.label, onValueChange = {}, readOnly = true, label = { Text("Enquiry Status") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(statusMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                    ExposedDropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        EnquiryStatus.entries.forEach { s ->
                            DropdownMenuItem(text = { Text("${s.label} (${s.labelMr})") }, onClick = { status = s; statusMenu = false })
                        }
                    }
                }
                if (isAdmin && staffList.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = empMenu, onExpandedChange = { empMenu = it }) {
                        OutlinedTextField(value = assignedName.ifBlank { "Unassigned" }, onValueChange = {}, readOnly = true, label = { Text("Assign to Employee") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(empMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                        ExposedDropdownMenu(expanded = empMenu, onDismissRequest = { empMenu = false }) {
                            staffList.forEach { emp ->
                                DropdownMenuItem(text = { Text(emp.fullName) }, onClick = {
                                    assignedUid = emp.authUid
                                    assignedName = emp.fullName
                                    empMenu = false
                                })
                            }
                        }
                    }
                }
                OutlinedTextField(value = followUpDate, onValueChange = { followUpDate = it }, label = { Text("Follow-up Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, mobile, cat, enquiryDate, followUpDate, notes, assignedUid, assignedName, status) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
