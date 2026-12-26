package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgreementRecord
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.AppNotification
import com.example.data.AttendanceRecord
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.Enquiry
import com.example.data.EnquiryStatus
import com.example.data.ExportUtils
import com.example.data.MarketingVisit
import com.example.data.PaymentRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary

@Composable
fun ReportsScreen(
    lang: AppLang,
    customers: List<Customer>,
    enquiries: List<Enquiry>,
    agreements: List<AgreementRecord>,
    attendance: List<AttendanceRecord>,
    visits: List<MarketingVisit>,
    payments: List<PaymentRecord>,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val todayKey = DateFormatUtils.todayKey()
    val monthKey = DateFormatUtils.currentMonthKey()

    data class ReportDef(
        val title: String,
        val subtitle: String,
        val countText: String,
        val onPdf: () -> Unit,
        val onCsv: () -> Unit
    )

    val reportDefs = listOf(
        ReportDef(
            title = "Customer Report (Daily & Monthly)",
            subtitle = "All registered customers by finance category",
            countText = "${customers.size} customers",
            onPdf = {
                val txt = customers.joinToString("\n") { "${it.fullName} | ${it.mobile} | ${it.category.label} | ${it.vehicleNumber.ifBlank { "-" }} | ${it.address}" }
                ExportUtils.generateTextPdf(context, "customers_$todayKey.pdf", "Customer Report", txt.ifBlank { "No customer records." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Customer Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = customers.map { listOf(it.fullName, it.mobile, it.category.label, it.vehicleNumber, it.vehicleDetails, it.address, it.notes, it.createdByName) }
                ExportUtils.writeCsvFile(context, "customers_$todayKey.csv", listOf("Name", "Mobile", "Category", "Vehicle No", "Vehicle Details", "Address", "Notes", "Added By"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Customer Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Employee-wise Attendance Report",
            subtitle = "Present days, IN/OUT times, late flags & duration",
            countText = "${attendance.count { it.dateKey.startsWith(monthKey) }} entries ($monthKey)",
            onPdf = {
                val txt = attendance.joinToString("\n") { "${it.dateKey} | ${it.employeeName} | IN ${it.inTimeLabel} | OUT ${it.outTimeLabel.ifBlank { "-" }} | ${it.status} | ${DateFormatUtils.formatDuration(it.workingDurationMinutes)}" }
                ExportUtils.generateTextPdf(context, "attendance_$monthKey.pdf", "Attendance Report • $monthKey", txt.ifBlank { "No attendance records." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Attendance Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = attendance.map { listOf(it.dateKey, it.employeeName, it.inTimeLabel, it.outTimeLabel, it.status, if (it.lateArrival) "Late" else "On Time", "${it.workingDurationMinutes}", it.correctionReason) }
                ExportUtils.writeCsvFile(context, "attendance_$monthKey.csv", listOf("Date", "Employee", "IN", "OUT", "Status", "Punctuality", "DurationMin", "Correction"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Attendance Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Employee-wise Marketing Visits",
            subtitle = "Visit counts and shop logs per field executive",
            countText = "${visits.size} visits",
            onPdf = {
                val grouped = visits.groupBy { it.employeeName }
                val txt = buildString {
                    grouped.forEach { (emp, list) ->
                        appendLine("== $emp (${list.size} visits) ==")
                        list.forEach { appendLine("  ${it.visitDate} ${it.visitTimeLabel} | ${it.shopName} | ${it.area} | ${it.purpose}") }
                        appendLine()
                    }
                }
                ExportUtils.generateTextPdf(context, "marketing_emp_$monthKey.pdf", "Employee Marketing Report", txt.ifBlank { "No marketing visits." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Employee Marketing Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = visits.map { listOf(it.employeeName, it.visitDate, it.visitTimeLabel, it.shopName, it.ownerName, if (it.mobileConsent) it.mobile else "", it.area, it.address, it.purpose, it.discussionNotes, if (it.followUpRequired) it.followUpDate else "") }
                ExportUtils.writeCsvFile(context, "marketing_emp_$monthKey.csv", listOf("Employee", "Date", "Time", "Shop", "Owner", "Mobile", "Area", "Address", "Purpose", "Notes", "FollowUp"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Marketing Visits Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Area-wise Marketing Report",
            subtitle = "Shop coverage grouped by locality",
            countText = "${visits.map { it.area }.distinct().size} areas",
            onPdf = {
                val grouped = visits.groupBy { it.area }
                val txt = grouped.entries.joinToString("\n\n") { (area, list) ->
                    "AREA: $area (${list.size} visits)\n" + list.joinToString("\n") { "  • ${it.shopName} (${it.employeeName}) - ${it.visitDate}" }
                }
                ExportUtils.generateTextPdf(context, "marketing_area_$monthKey.pdf", "Area-wise Marketing Report", txt.ifBlank { "No area data." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Area Marketing Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = visits.sortedBy { it.area }.map { listOf(it.area, it.shopName, it.employeeName, it.visitDate, it.purpose, it.address) }
                ExportUtils.writeCsvFile(context, "marketing_area_$monthKey.csv", listOf("Area", "Shop", "Employee", "Date", "Purpose", "Address"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Area Marketing Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Shop-wise Visit History",
            subtitle = "Repeat visit log grouped by shop/business name",
            countText = "${visits.map { it.shopName.lowercase() }.distinct().size} shops",
            onPdf = {
                val grouped = visits.groupBy { it.shopName }
                val txt = grouped.entries.joinToString("\n\n") { (shop, list) ->
                    "SHOP: $shop (${list.size} visits)\n" + list.joinToString("\n") { "  ${it.visitDate} | ${it.employeeName} | ${it.discussionNotes.ifBlank { it.purpose }}" }
                }
                ExportUtils.generateTextPdf(context, "shop_history_$monthKey.pdf", "Shop-wise Visit History", txt.ifBlank { "No shop history." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Shop History Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = visits.sortedBy { it.shopName }.map { listOf(it.shopName, it.area, it.visitDate, it.visitTimeLabel, it.employeeName, it.purpose, it.discussionNotes) }
                ExportUtils.writeCsvFile(context, "shop_history_$monthKey.csv", listOf("Shop", "Area", "Date", "Time", "Employee", "Purpose", "Notes"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Shop History Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Follow-up Pending Report",
            subtitle = "Combined enquiries and marketing visit follow-ups",
            countText = "${enquiries.count { it.enquiryStatus == EnquiryStatus.FOLLOW_UP } + visits.count { it.followUpRequired }} pending",
            onPdf = {
                val txt = buildString {
                    appendLine("ENQUIRY FOLLOW-UPS")
                    enquiries.filter { it.enquiryStatus == EnquiryStatus.FOLLOW_UP || it.followUpDate.isNotBlank() }.forEach {
                        appendLine("${it.customerName} | ${it.mobile} | ${it.followUpDate} | ${it.status}")
                    }
                    appendLine("\nMARKETING VISIT FOLLOW-UPS")
                    visits.filter { it.followUpRequired }.forEach {
                        appendLine("${it.shopName} | ${it.area} | ${it.followUpDate} | ${it.employeeName}")
                    }
                }
                ExportUtils.generateTextPdf(context, "followups_$todayKey.pdf", "Pending Follow-up Report", txt.ifBlank { "No pending follow-ups." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Follow-up Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = mutableListOf<List<String>>()
                enquiries.filter { it.enquiryStatus == EnquiryStatus.FOLLOW_UP || it.followUpDate.isNotBlank() }.forEach {
                    rows.add(listOf("Enquiry", it.customerName, it.mobile, it.followUpDate, it.assignedEmployeeName, it.notes))
                }
                visits.filter { it.followUpRequired }.forEach {
                    rows.add(listOf("Visit", it.shopName, if (it.mobileConsent) it.mobile else "", it.followUpDate, it.employeeName, it.discussionNotes))
                }
                ExportUtils.writeCsvFile(context, "followups_$todayKey.csv", listOf("Type", "Name", "Mobile", "FollowUpDate", "Assigned/Staff", "Notes"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Follow-up Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Payment Collection Report",
            subtitle = "Verified & pending direct payment receipts",
            countText = DateFormatUtils.formatInr(payments.sumOf { it.amountReceived }),
            onPdf = {
                val txt = buildString {
                    appendLine("TOTAL ENTRIES: ${payments.size}")
                    appendLine("TOTAL AMOUNT : ${DateFormatUtils.formatInr(payments.sumOf { it.amountReceived })}\n")
                    payments.forEach { appendLine("${it.receiptNumber} | ${it.paymentDate} | ${it.customerName} | ${DateFormatUtils.formatInr(it.amountReceived)} | ${it.mode.label} | ${it.status.label}") }
                }
                ExportUtils.generateTextPdf(context, "payments_$monthKey.pdf", "Payment Collection Report", txt)
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Payment Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = payments.map { listOf(it.receiptNumber, it.paymentDate, it.customerName, it.mobile, "${it.amountReceived}", it.mode.label, it.referenceNumber, it.status.label, it.createdByName) }
                ExportUtils.writeCsvFile(context, "payments_$monthKey.csv", listOf("ReceiptNo", "Date", "Customer", "Mobile", "Amount", "Mode", "Reference", "Status", "RecordedBy"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Payments Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        ),
        ReportDef(
            title = "Agreement Report",
            subtitle = "All generated security agreements",
            countText = "${agreements.size} agreements",
            onPdf = {
                val txt = agreements.joinToString("\n") { "${it.agreementNumber} | ${it.agreementDate} | ${it.customerName} | ${it.mobile} | ${it.category.label} | ${it.vehicleNumber.ifBlank { "-" }}" }
                ExportUtils.generateTextPdf(context, "agreements_$monthKey.pdf", "Agreement Report", txt.ifBlank { "No agreements generated." })
                    .onSuccess { ExportUtils.shareFile(context, it, "application/pdf", "Agreement Report") }
                    .onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
            },
            onCsv = {
                val rows = agreements.map { listOf(it.agreementNumber, it.agreementDate, it.customerName, it.mobile, it.category.label, it.vehicleNumber, it.createdByName) }
                ExportUtils.writeCsvFile(context, "agreements_$monthKey.csv", listOf("AgreementNo", "Date", "Customer", "Mobile", "Category", "VehicleNo", "CreatedBy"), rows)
                    .onSuccess { ExportUtils.shareFile(context, it, "text/csv", "Agreements Excel") }
                    .onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
            }
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Text(AppLabels.reports(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Text("Export clean PDF and Excel-compatible CSV files (Marathi + English UTF-8).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(reportDefs) { def ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Assessment, contentDescription = null, tint = GoldPrimary)
                            Column {
                                Text(def.title, style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                                Text(def.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(text = def.countText)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = def.onPdf, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF")
                        }
                        OutlinedButton(onClick = def.onCsv, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun NotificationsScreen(
    lang: AppLang,
    currentUid: String,
    notifications: List<AppNotification>,
    onMarkRead: (AppNotification) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Text(AppLabels.notifications(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
            Text("Tap any notification to mark it read.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "No notifications yet",
                    subtitle = "Employee IN/OUT, new customers, enquiries, agreements, payments, and marketing visit alerts appear here."
                )
            }
        } else {
            items(notifications, key = { it.id }) { n ->
                val isUnread = currentUid !in n.readByUids
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUnread) GoldContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, if (isUnread) GoldPrimary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth().clickable { onMarkRead(n) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(if (isUnread) NavyPrimary else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = if (isUnread) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium, color = NavyDeep)
                            Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${n.actorName} • ${n.dateLabel} ${n.timeLabel}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
