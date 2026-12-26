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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.AttendanceRecord
import com.example.data.DateFormatUtils
import com.example.data.ExportUtils
import com.example.data.StaffMember
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import java.util.Calendar

@Composable
fun AttendanceScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    attendanceList: List<AttendanceRecord>,
    isBusy: Boolean,
    onMarkIn: () -> Unit,
    onMarkOut: (AttendanceRecord) -> Unit,
    onCorrect: (AttendanceRecord, String, String, String, Long, String, () -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val todayKey = DateFormatUtils.todayKey()
    val monthKey = DateFormatUtils.currentMonthKey()
    val isAdmin = currentStaff.staffRole.isAdmin

    val todayOwnRecord = remember(attendanceList, todayKey, currentStaff.authUid) {
        attendanceList.firstOrNull { it.dateKey == todayKey && it.employeeUid == currentStaff.authUid }
    }
    val monthRecords = remember(attendanceList, monthKey) {
        attendanceList.filter { it.dateKey.startsWith(monthKey) }
    }
    val myMonthRecords = remember(monthRecords, currentStaff.authUid) {
        monthRecords.filter { it.employeeUid == currentStaff.authUid }
    }
    val dayOfMonth = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }
    val presentDays = myMonthRecords.count { it.status != "ABSENT" }
    val lateDays = myMonthRecords.count { it.lateArrival }
    val absentDays = (dayOfMonth - presentDays).coerceAtLeast(0)
    val totalDurationMin = myMonthRecords.sumOf { it.workingDurationMinutes }

    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    editingRecord?.let { rec ->
        AttendanceCorrectionDialog(
            record = rec,
            isBusy = isBusy,
            onDismiss = { editingRecord = null },
            onSave = { st, inLbl, outLbl, dur, reason ->
                onCorrect(rec, st, inLbl, outLbl, dur, reason) { editingRecord = null }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Text(AppLabels.attendance(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Text("No GPS required • Server date & exact time recorded automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Large IN / OUT Action Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(todayKey, style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                            Text(currentStaff.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val statusBadge = when {
                            todayOwnRecord == null -> "NOT IN YET"
                            todayOwnRecord.outTimeMillis > 0L -> "SHIFT DONE"
                            todayOwnRecord.lateArrival -> "ACTIVE (LATE)"
                            else -> "ACTIVE IN"
                        }
                        StatusPill(text = statusBadge, bgColor = GoldContainer, textColor = GoldOnContainer)
                    }
                    if (todayOwnRecord != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("IN: ${todayOwnRecord.inTimeLabel}", style = MaterialTheme.typography.titleMedium, color = StatusSuccess)
                            Text("OUT: ${todayOwnRecord.outTimeLabel.ifBlank { "--" }}", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                            Text(DateFormatUtils.formatDuration(todayOwnRecord.workingDurationMinutes), style = MaterialTheme.typography.labelSmall, color = NavyDeep)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onMarkIn,
                            enabled = !isBusy && todayOwnRecord == null,
                            modifier = Modifier.weight(1f).height(56.dp).testTag("attendance_in_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                        ) {
                            Text(AppLabels.markIn(lang), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { if (todayOwnRecord != null) onMarkOut(todayOwnRecord) },
                            enabled = !isBusy && todayOwnRecord != null && todayOwnRecord.outTimeMillis == 0L,
                            modifier = Modifier.weight(1f).height(56.dp).testTag("attendance_out_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Text(AppLabels.markOut(lang), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Monthly Summary KPIs
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Present", "$presentDays days", "$monthKey", Icons.Outlined.AccessTime, StatusSuccess, modifier = Modifier.weight(1f))
                KpiCard("Absent (Est.)", "$absentDays days", "Late: $lateDays", Icons.Outlined.AccessTime, StatusDanger, modifier = Modifier.weight(1f))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Monthly Working Duration", style = MaterialTheme.typography.titleSmall)
                    Text(DateFormatUtils.formatDuration(totalDurationMin), style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                }
            }
        }

        // Export Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val content = buildString {
                            appendLine("MONTHLY ATTENDANCE REPORT ($monthKey)")
                            appendLine("==============================================")
                            monthRecords.forEach { r ->
                                appendLine("${r.dateKey} | ${r.employeeName} | IN: ${r.inTimeLabel} | OUT: ${r.outTimeLabel.ifBlank { "-" }} | ${r.status} | ${DateFormatUtils.formatDuration(r.workingDurationMinutes)}")
                            }
                        }
                        ExportUtils.generateTextPdf(context, "attendance_$monthKey.pdf", "Attendance Report • $monthKey", content)
                            .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Attendance Report $monthKey") }
                            .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
                OutlinedButton(
                    onClick = {
                        val headers = listOf("Date", "Employee", "Role", "IN Time", "OUT Time", "Status", "Late", "Duration (Min)", "Correction Reason")
                        val rows = monthRecords.map {
                            listOf(it.dateKey, it.employeeName, it.employeeRole, it.inTimeLabel, it.outTimeLabel, it.status, if (it.lateArrival) "Yes" else "No", "${it.workingDurationMinutes}", it.correctionReason)
                        }
                        ExportUtils.writeCsvFile(context, "attendance_$monthKey.csv", headers, rows)
                            .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Attendance Excel $monthKey") }
                            .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Excel/CSV")
                }
            }
        }

        item {
            Text(
                text = if (isAdmin) "All Staff Attendance Records" else "My Attendance History",
                style = MaterialTheme.typography.titleLarge,
                color = NavyDeep
            )
        }

        if (attendanceList.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AccessTime,
                    title = "No attendance records yet",
                    subtitle = "Tap MARK IN above to record today's attendance."
                )
            }
        } else {
            items(attendanceList, key = { it.id }) { rec ->
                val (bg, fg) = when (rec.status) {
                    "IN" -> StatusSuccessBg to StatusSuccess
                    "LATE" -> StatusWarningBg to StatusWarning
                    "OUT" -> StatusInfoBg to StatusInfo
                    "ABSENT" -> StatusDangerBg to StatusDanger
                    else -> GoldContainer to GoldOnContainer
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${rec.employeeName}  •  ${rec.dateKey}", style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                            Text(
                                "IN: ${rec.inTimeLabel}  •  OUT: ${rec.outTimeLabel.ifBlank { "--" }}  •  ${DateFormatUtils.formatDuration(rec.workingDurationMinutes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rec.correctionReason.isNotBlank()) {
                                Text("Correction: ${rec.correctionReason}", style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(text = rec.status, bgColor = bg, textColor = fg)
                            if (isAdmin) {
                                IconButton(onClick = { editingRecord = rec }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Correct Attendance")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceCorrectionDialog(
    record: AttendanceRecord,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, String) -> Unit
) {
    var status by remember { mutableStateOf("CORRECTED") }
    var inLabel by remember { mutableStateOf(record.inTimeLabel) }
    var outLabel by remember { mutableStateOf(record.outTimeLabel) }
    var duration by remember { mutableStateOf(record.workingDurationMinutes.toString()) }
    var reason by remember { mutableStateOf(record.correctionReason) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct Attendance (Audit Logged)") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${record.employeeName} • ${record.dateKey}", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = status,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("IN", "OUT", "LATE", "ABSENT", "CORRECTED").forEach { st ->
                            DropdownMenuItem(text = { Text(st) }, onClick = { status = st; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = inLabel, onValueChange = { inLabel = it }, label = { Text("IN Time Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = outLabel, onValueChange = { outLabel = it }, label = { Text("OUT Time Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("Working Duration (Minutes)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason for Correction (Required) *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(status, inLabel, outLabel, duration.toLongOrNull() ?: 0L, reason) },
                enabled = !isBusy && reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save Correction") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
