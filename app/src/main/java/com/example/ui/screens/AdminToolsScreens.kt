package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AgreementDraft
import com.example.data.AgreementRecord
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.AttendanceRecord
import com.example.data.AuditLog
import com.example.data.BackupRecord
import com.example.data.CompanyConfig
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.Enquiry
import com.example.data.ExportUtils
import com.example.data.MarketingVisit
import com.example.data.PaymentRecord
import com.example.data.SeagullRepository
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.ui.components.EmptyStateCard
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

@Composable
fun EmployeeManagementScreen(
    lang: AppLang,
    staffList: List<StaffMember>,
    isBusy: Boolean,
    onSaveStaff: (String?, SeagullRepository.SetupStaffInput, Boolean, () -> Unit) -> Unit
) {
    var editing by remember { mutableStateOf<StaffMember?>(null) }
    var showForm by remember { mutableStateOf(false) }

    if (showForm) {
        StaffFormDialog(
            initial = editing,
            isBusy = isBusy,
            onDismiss = { showForm = false; editing = null },
            onSave = { input, active ->
                onSaveStaff(editing?.id, input, active) {
                    showForm = false
                    editing = null
                }
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = NavyPrimary,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_staff_fab")
            ) { Icon(Icons.Outlined.Add, contentDescription = "Add Staff Account") }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                Text(AppLabels.employees(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
                Text("Create, edit, deactivate, or reset staff PINs & permissions (2 Admins + 5 Employees).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (staffList.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = "No staff accounts",
                        subtitle = "Tap + to register employee accounts and assign permissions."
                    )
                }
            } else {
                items(staffList, key = { it.id }) { member ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().clickable { editing = member; showForm = true }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = if (member.active) "ACTIVE" else "INACTIVE",
                                    bgColor = if (member.active) StatusSuccessBg else StatusDangerBg,
                                    textColor = if (member.active) StatusSuccess else StatusDanger
                                )
                            }
                            Text("@${member.username}  •  ${member.staffRole.label}${if (member.fieldMarketing) " • Field Marketing" else ""}", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                            Text(member.googleEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffFormDialog(
    initial: StaffMember?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (SeagullRepository.SetupStaffInput, Boolean) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var googleEmail by remember { mutableStateOf(initial?.googleEmail ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var designation by remember { mutableStateOf(initial?.designation ?: "") }
    var role by remember { mutableStateOf(initial?.staffRole ?: StaffRole.EMPLOYEE) }
    var roleMenu by remember { mutableStateOf(false) }
    var fieldMarketing by remember { mutableStateOf(initial?.fieldMarketing ?: true) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var canGenAgreement by remember { mutableStateOf(initial?.canGenerateAgreement ?: false) }
    var canEditVisit by remember { mutableStateOf(initial?.canEditOwnVisit ?: false) }
    var canViewAll by remember { mutableStateOf(initial?.canViewAllCustomers ?: false) }
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Staff Account" else "Edit Staff Account") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = googleEmail, onValueChange = { googleEmail = it }, label = { Text("Google Account Email *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = roleMenu, onExpandedChange = { roleMenu = it }) {
                    OutlinedTextField(value = role.label, onValueChange = {}, readOnly = true, label = { Text("Role") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roleMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                    ExposedDropdownMenu(expanded = roleMenu, onDismissRequest = { roleMenu = false }) {
                        StaffRole.entries.forEach { r ->
                            DropdownMenuItem(text = { Text(r.label) }, onClick = { role = r; roleMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = newPin, onValueChange = { newPin = it }, label = { Text(if (initial == null) "Staff Quick-Lock PIN (Optional)" else "Reset PIN (Leave blank to keep)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Account Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (!role.isAdmin) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Field Marketing Employee")
                        Switch(checked = fieldMarketing, onCheckedChange = { fieldMarketing = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canGenAgreement, onCheckedChange = { canGenAgreement = it })
                        Text("Can generate agreements", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canEditVisit, onCheckedChange = { canEditVisit = it })
                        Text("Can edit own marketing visits", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canViewAll, onCheckedChange = { canViewAll = it })
                        Text("Can view all customer records", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SeagullRepository.SetupStaffInput(
                            fullName, username, googleEmail, mobile, designation, role,
                            fieldMarketing, newPin, canGenAgreement, canEditVisit, canViewAll
                        ),
                        active
                    )
                },
                enabled = !isBusy && fullName.isNotBlank() && username.isNotBlank() && googleEmail.contains("@"),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save Staff") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BackupAndAuditScreen(
    lang: AppLang,
    companyConfig: CompanyConfig?,
    staffList: List<StaffMember>,
    customers: List<Customer>,
    enquiries: List<Enquiry>,
    masterDraft: AgreementDraft?,
    agreements: List<AgreementRecord>,
    attendance: List<AttendanceRecord>,
    visits: List<MarketingVisit>,
    payments: List<PaymentRecord>,
    backups: List<BackupRecord>,
    auditLogs: List<AuditLog>,
    onLogBackup: (String, String, String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val summary = "${customers.size} customers, ${enquiries.size} enquiries, ${agreements.size} agreements, ${payments.size} payments, ${visits.size} visits"

    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.let { out ->
                    ExportUtils.writeBackupJson(out, companyConfig, staffList, customers, enquiries, masterDraft, agreements, attendance, visits, payments)
                    onLogBackup("Manual JSON Backup", summary, "MANUAL_EXPORT")
                }
            } catch (e: Exception) {
                onMessage("Backup failed: ${e.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Text(AppLabels.backupRestore(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Text("Admin-only cloud database export and immutable audit trail.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = StatusSuccess)
                        Text("Secure Cloud Database Active", style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                    }
                    Text("Current records: $summary", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { createBackupLauncher.launch("seagull_backup_${DateFormatUtils.todayKey()}.json") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Secure JSON Backup")
                    }
                    Text(
                        "Note: For full cloud point-in-time automated backups and disaster recovery restores, enable Scheduled Backups in Firebase Console > Firestore > Backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (backups.isNotEmpty()) {
            item { Text("Backup History", style = MaterialTheme.typography.titleLarge, color = NavyDeep) }
            items(backups.take(6), key = { it.id }) { b ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(b.backupLabel, style = MaterialTheme.typography.titleSmall)
                        Text(b.recordCountsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("By ${b.createdByName}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = GoldPrimary)
                Text("Immutable Audit Log (${auditLogs.size})", style = MaterialTheme.typography.titleLarge, color = NavyDeep)
            }
        }
        if (auditLogs.isEmpty()) {
            item { Text("No audit events yet.", style = MaterialTheme.typography.bodySmall) }
        } else {
            items(auditLogs.take(30), key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill(text = log.action, bgColor = GoldContainer, textColor = GoldOnContainer)
                            Text(log.actorRole, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Text("Actor: ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SettingsScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    companyConfig: CompanyConfig?,
    onSetLang: (AppLang) -> Unit,
    onChangePin: (String) -> Unit,
    onQuickLock: () -> Unit,
    onSignOut: () -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Change Staff Quick-Lock PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it },
                    label = { Text("New PIN / Passcode (4+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { onChangePin(newPin); newPin = ""; showPinDialog = false },
                    enabled = newPin.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Update PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(AppLabels.settings(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(companyConfig?.companyName ?: "SEAGULL ENTERPRISES PRIVATE FINANCE", style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                Text("Public Name: ${companyConfig?.publicName ?: "SANTOSH . S. HARCHANDE"}", style = MaterialTheme.typography.bodySmall)
                Text("Contact: ${companyConfig?.contactPhone ?: "9867365562"}", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Signed in as: ${currentStaff.fullName} (@${currentStaff.username})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Role: ${currentStaff.staffRole.label}", style = MaterialTheme.typography.labelSmall, color = GoldPrimary)
                Text("Services: Vehicle Mortgage • Property Lock & Key • Personal • Private Finance (Direct agreements only — no EMI/interest calculators).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Language / भाषा", style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLang.entries.forEach { option ->
                        FilterChip(
                            selected = lang == option,
                            onClick = { onSetLang(option) },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        }

        OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Set / Change Quick-Lock PIN")
        }

        OutlinedButton(onClick = onQuickLock, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Lock Session Now")
        }

        Button(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}
