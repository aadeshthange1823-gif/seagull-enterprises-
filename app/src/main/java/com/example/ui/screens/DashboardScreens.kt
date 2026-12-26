package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FollowTheSigns
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AgreementRecord
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.AppNotification
import com.example.data.AttendanceRecord
import com.example.data.CompanyConfig
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.Enquiry
import com.example.data.EnquiryStatus
import com.example.data.MarketingVisit
import com.example.data.PaymentRecord
import com.example.data.StaffMember
import com.example.data.VerificationStatus
import com.example.ui.components.Base64PhotoThumbnail
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullPhotoDialog
import com.example.ui.components.KpiCard
import com.example.ui.components.NavyHeroBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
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
fun AdminDashboardScreen(
    lang: AppLang,
    companyConfig: CompanyConfig?,
    currentStaff: StaffMember,
    staffList: List<StaffMember>,
    customers: List<Customer>,
    enquiries: List<Enquiry>,
    agreements: List<AgreementRecord>,
    payments: List<PaymentRecord>,
    attendanceList: List<AttendanceRecord>,
    marketingVisits: List<MarketingVisit>,
    notifications: List<AppNotification>,
    onNavigate: (String) -> Unit,
    onOpenVisitDetail: (MarketingVisit) -> Unit
) {
    val todayKey = DateFormatUtils.todayKey()
    val monthKey = DateFormatUtils.currentMonthKey()

    var selectedEmpFilter by remember { mutableStateOf("ALL") }
    var selectedAreaFilter by remember { mutableStateOf("ALL") }
    var showMonthOnly by remember { mutableStateOf(false) }
    var photoViewerVisit by remember { mutableStateOf<MarketingVisit?>(null) }

    val todayVisits = remember(marketingVisits, todayKey) { marketingVisits.filter { it.visitDate == todayKey } }
    val monthVisits = remember(marketingVisits, monthKey) { marketingVisits.filter { it.visitDate.startsWith(monthKey) } }
    val fieldEmployees = remember(staffList) { staffList.filter { it.fieldMarketing && !it.staffRole.isAdmin } }
    val areas = remember(marketingVisits) { listOf("ALL") + marketingVisits.map { it.area }.filter { it.isNotBlank() }.distinct().sorted() }

    val displayedVisits = remember(todayVisits, monthVisits, showMonthOnly, selectedEmpFilter, selectedAreaFilter) {
        (if (showMonthOnly) monthVisits else todayVisits)
            .filter { selectedEmpFilter == "ALL" || it.employeeName == selectedEmpFilter }
            .filter { selectedAreaFilter == "ALL" || it.area == selectedAreaFilter }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    val todayAttendance = remember(attendanceList, todayKey) { attendanceList.filter { it.dateKey == todayKey } }
    val totalCollected = remember(payments) { payments.filter { it.status != VerificationStatus.REJECTED }.sumOf { it.amountReceived } }
    val newEnquiriesCount = remember(enquiries) { enquiries.count { it.enquiryStatus == EnquiryStatus.NEW } }
    val pendingFollowUpsEnq = remember(enquiries) { enquiries.filter { it.enquiryStatus == EnquiryStatus.FOLLOW_UP || (it.followUpDate.isNotBlank() && it.enquiryStatus != EnquiryStatus.CONVERTED && it.enquiryStatus != EnquiryStatus.NOT_INTERESTED) } }
    val pendingFollowUpsVisits = remember(marketingVisits) { marketingVisits.filter { it.followUpRequired && it.followUpDate.isNotBlank() } }

    photoViewerVisit?.let { v ->
        FullPhotoDialog(
            base64 = v.photoBase64,
            title = v.shopName,
            subtitle = "${v.area} • ${v.employeeName} • ${v.visitTimeLabel}",
            onDismiss = { photoViewerVisit = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            NavyHeroBanner(
                title = "Seagull Enterprises",
                subtitle = companyConfig?.publicName ?: "SANTOSH . S. HARCHANDE",
                caption = "Private Finance  •  ${companyConfig?.contactPhone ?: "9867365562"}  •  ${currentStaff.staffRole.label}"
            )
        }

        // Quick Admin Module Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionChip("Customers", Icons.Outlined.PersonAdd) { onNavigate("customers") }
                QuickActionChip("Enquiry", Icons.Outlined.QuestionAnswer) { onNavigate("enquiries") }
                QuickActionChip("Draft", Icons.Outlined.Description) { onNavigate("agreement_draft") }
                QuickActionChip("Payments", Icons.Outlined.CurrencyRupee) { onNavigate("payments") }
                QuickActionChip("Receipts", Icons.Outlined.ReceiptLong) { onNavigate("receipts") }
                QuickActionChip("Reports", Icons.Outlined.Assessment) { onNavigate("reports") }
                QuickActionChip("Staff", Icons.Outlined.Groups) { onNavigate("employees") }
                QuickActionChip("Backup", Icons.Outlined.Backup) { onNavigate("backup") }
            }
        }

        // Primary KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "Total Customers",
                        value = "${customers.size}",
                        subtitle = "Active profiles",
                        icon = Icons.Outlined.Groups,
                        accentColor = NavyPrimary,
                        onClick = { onNavigate("customers") },
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "New Enquiries",
                        value = "$newEnquiriesCount",
                        subtitle = "${enquiries.size} total",
                        icon = Icons.Outlined.QuestionAnswer,
                        accentColor = StatusInfo,
                        onClick = { onNavigate("enquiries") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "Agreements",
                        value = "${agreements.size}",
                        subtitle = "Generated & saved",
                        icon = Icons.Outlined.Description,
                        accentColor = GoldPrimary,
                        onClick = { onNavigate("agreements") },
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Collections",
                        value = DateFormatUtils.formatInr(totalCollected),
                        subtitle = "${payments.size} entries",
                        icon = Icons.Outlined.CurrencyRupee,
                        accentColor = StatusSuccess,
                        onClick = { onNavigate("payments") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "Today Attendance",
                        value = "${todayAttendance.size}/${staffList.count { it.active }}",
                        subtitle = "${todayAttendance.count { it.outTimeMillis == 0L }} active IN",
                        icon = Icons.Outlined.AccessTime,
                        accentColor = NavyPrimary,
                        onClick = { onNavigate("attendance") },
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Follow-ups",
                        value = "${pendingFollowUpsEnq.size + pendingFollowUpsVisits.size}",
                        subtitle = "${pendingFollowUpsVisits.size} field visits",
                        icon = Icons.Outlined.FollowTheSigns,
                        accentColor = StatusWarning,
                        onClick = { onNavigate("enquiries") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // KEY REQUIREMENT: Today's Marketing Visits Section
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppLabels.todayVisits(lang),
                                style = MaterialTheme.typography.titleLarge,
                                color = NavyDeep
                            )
                            Text(
                                text = "Today: ${todayVisits.size} visits  •  This Month: ${monthVisits.size} visits",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        StatusPill(
                            text = "${todayVisits.size} TODAY",
                            bgColor = NavyDeep,
                            textColor = GoldBright
                        )
                    }

                    // 4 Field Employee Counts
                    if (fieldEmployees.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            fieldEmployees.forEach { emp ->
                                val tCount = todayVisits.count { it.employeeUid == emp.authUid || it.employeeName == emp.fullName }
                                val mCount = monthVisits.count { it.employeeUid == emp.authUid || it.employeeName == emp.fullName }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedEmpFilter == emp.fullName) NavyPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable {
                                        selectedEmpFilter = if (selectedEmpFilter == emp.fullName) "ALL" else emp.fullName
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            emp.fullName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selectedEmpFilter == emp.fullName) PureWhite else NavyDeep
                                        )
                                        Text(
                                            "Today $tCount • Mo $mCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selectedEmpFilter == emp.fullName) GoldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Date / Area Filter Chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !showMonthOnly,
                            onClick = { showMonthOnly = false },
                            label = { Text("Today") }
                        )
                        FilterChip(
                            selected = showMonthOnly,
                            onClick = { showMonthOnly = true },
                            label = { Text("This Month") }
                        )
                        areas.forEach { area ->
                            FilterChip(
                                selected = selectedAreaFilter == area,
                                onClick = { selectedAreaFilter = area },
                                label = { Text(if (area == "ALL") "All Areas" else area) }
                            )
                        }
                    }

                    if (displayedVisits.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Storefront,
                            title = "No marketing visits recorded",
                            subtitle = "Field employee shop visits will appear here live with photo thumbnails.",
                            actionLabel = "Open Marketing Visits",
                            onAction = { onNavigate("marketing_visits") }
                        )
                    } else {
                        displayedVisits.take(8).forEach { visit ->
                            VisitDashboardRow(
                                visit = visit,
                                onOpenDetails = { onOpenVisitDetail(visit) },
                                onOpenPhoto = { if (visit.hasPhoto && visit.photoBase64.isNotBlank()) photoViewerVisit = visit }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        }
                        OutlinedButton(
                            onClick = { onNavigate("marketing_visits") },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("View All Marketing Visits (${marketingVisits.size})")
                        }
                    }
                }
            }
        }

        // Today's Employee Attendance IN/OUT Status
        item {
            SectionHeader(
                title = "Today's Employee Attendance",
                subtitle = "Live IN/OUT status • $todayKey",
                actionLabel = "View All",
                onAction = { onNavigate("attendance") }
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (staffList.isEmpty()) {
                        Text("No staff registered yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        staffList.filter { it.active }.forEach { member ->
                            val rec = todayAttendance.firstOrNull { it.employeeStaffId == member.id || (member.authUid.isNotBlank() && it.employeeUid == member.authUid) }
                            val statusText = when {
                                rec == null -> "NOT IN"
                                rec.outTimeMillis > 0L -> "OUT ${rec.outTimeLabel}"
                                rec.lateArrival -> "IN (LATE) ${rec.inTimeLabel}"
                                else -> "IN ${rec.inTimeLabel}"
                            }
                            val (bg, fg) = when {
                                rec == null -> StatusDangerBg to StatusDanger
                                rec.outTimeMillis > 0L -> StatusInfoBg to StatusInfo
                                rec.lateArrival -> StatusWarningBg to StatusWarning
                                else -> StatusSuccessBg to StatusSuccess
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.fullName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${member.staffRole.label}${if (member.fieldMarketing) " • Field" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(text = statusText, bgColor = bg, textColor = fg)
                            }
                        }
                    }
                }
            }
        }

        // Employee-Wise Performance Summary
        item {
            SectionHeader(
                title = "Employee-Wise Performance",
                subtitle = "Monthly visits, customers & payments submitted"
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val empList = staffList.filter { !it.staffRole.isAdmin && it.active }
                    if (empList.isEmpty()) {
                        Text("No active employees yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        empList.forEach { emp ->
                            val vCount = monthVisits.count { it.employeeStaffId == emp.id || it.employeeName == emp.fullName }
                            val cCount = customers.count { it.createdByUid == emp.authUid && emp.authUid.isNotBlank() }
                            val pCount = payments.count { it.createdByUid == emp.authUid && emp.authUid.isNotBlank() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(emp.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(emp.designation.ifBlank { "Employee" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "$vCount visits • $cCount cust • $pCount pay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavyPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Notifications & Activities
        item {
            SectionHeader(
                title = "Recent Activities & Alerts",
                actionLabel = "All",
                onAction = { onNavigate("notifications") }
            )
        }
        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "All caught up",
                    subtitle = "Attendance, visits, customers, agreements, and payments alerts appear here."
                )
            }
        } else {
            items(notifications.take(5), key = { it.id }) { n ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(GoldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                            Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(n.timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun VisitDashboardRow(
    visit: MarketingVisit,
    onOpenDetails: () -> Unit,
    onOpenPhoto: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenDetails).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Base64PhotoThumbnail(
            base64 = visit.photoBase64,
            contentDescription = "Photo of ${visit.shopName}",
            modifier = Modifier.size(58.dp),
            onClick = if (visit.hasPhoto && visit.photoBase64.isNotBlank()) onOpenPhoto else onOpenDetails
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(visit.shopName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                Text(visit.area, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                "${visit.employeeName}  •  ${visit.visitTimeLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = NavyPrimary
            )
        }
        if (visit.followUpRequired) {
            StatusPill(text = "Follow-up", bgColor = StatusWarningBg, textColor = StatusWarning)
        }
    }
}

@Composable
private fun QuickActionChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.height(48.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = NavyDeep)
        }
    }
}

@Composable
fun EmployeeDashboardScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    todayAttendance: AttendanceRecord?,
    myVisits: List<MarketingVisit>,
    myEnquiries: List<Enquiry>,
    myCustomers: List<Customer>,
    onMarkIn: () -> Unit,
    onMarkOut: (AttendanceRecord) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenVisitDetail: (MarketingVisit) -> Unit
) {
    val todayKey = DateFormatUtils.todayKey()
    val todayMyVisits = remember(myVisits, todayKey) { myVisits.filter { it.visitDate == todayKey } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            NavyHeroBanner(
                title = currentStaff.fullName,
                subtitle = currentStaff.designation.ifBlank { if (currentStaff.fieldMarketing) "Field Marketing Executive" else "Office Executive" },
                caption = "SEAGULL ENTERPRISES  •  @${currentStaff.username}"
            )
        }

        // Attendance IN/OUT Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Today's Attendance", style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                            Text(todayKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val statusText = when {
                            todayAttendance == null -> "NOT MARKED"
                            todayAttendance.outTimeMillis > 0L -> "COMPLETED"
                            else -> "ON DUTY"
                        }
                        StatusPill(text = statusText, bgColor = GoldContainer, textColor = GoldOnContainer)
                    }
                    if (todayAttendance != null) {
                        Text(
                            "IN: ${todayAttendance.inTimeLabel}   •   OUT: ${todayAttendance.outTimeLabel.ifBlank { "Pending" }}   •   Duration: ${DateFormatUtils.formatDuration(todayAttendance.workingDurationMinutes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NavyPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onMarkIn,
                            enabled = todayAttendance == null,
                            modifier = Modifier.weight(1f).height(50.dp).testTag("dashboard_in_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                        ) { Text(AppLabels.markIn(lang)) }
                        Button(
                            onClick = { if (todayAttendance != null) onMarkOut(todayAttendance) },
                            enabled = todayAttendance != null && todayAttendance.outTimeMillis == 0L,
                            modifier = Modifier.weight(1f).height(50.dp).testTag("dashboard_out_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) { Text(AppLabels.markOut(lang)) }
                    }
                }
            }
        }

        // KPI Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    title = "My Visits Today",
                    value = "${todayMyVisits.size}",
                    subtitle = "${myVisits.size} total",
                    icon = Icons.Outlined.Storefront,
                    accentColor = GoldPrimary,
                    onClick = { onNavigate("marketing_visits") },
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "My Enquiries",
                    value = "${myEnquiries.size}",
                    subtitle = "${myEnquiries.count { it.enquiryStatus == EnquiryStatus.FOLLOW_UP }} follow-ups",
                    icon = Icons.Outlined.QuestionAnswer,
                    accentColor = StatusInfo,
                    onClick = { onNavigate("enquiries") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStaff.fieldMarketing) {
                    QuickActionChip("Add Visit", Icons.Outlined.AddAPhoto) { onNavigate("marketing_visits") }
                }
                QuickActionChip("Customers (${myCustomers.size})", Icons.Outlined.PersonAdd) { onNavigate("customers") }
                QuickActionChip("Enquiry", Icons.Outlined.QuestionAnswer) { onNavigate("enquiries") }
                QuickActionChip("Payments", Icons.Outlined.CurrencyRupee) { onNavigate("payments") }
                if (currentStaff.canGenerateAgreement) {
                    QuickActionChip("Agreements", Icons.Outlined.Description) { onNavigate("agreements") }
                }
                QuickActionChip("Attendance", Icons.Outlined.AccessTime) { onNavigate("attendance") }
            }
        }

        // Own Recent Visits
        item {
            SectionHeader(
                title = "My Marketing Visits",
                subtitle = "Today: ${todayMyVisits.size} visits",
                actionLabel = "Manage",
                onAction = { onNavigate("marketing_visits") }
            )
        }
        if (myVisits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AddAPhoto,
                    title = "No field visits yet",
                    subtitle = "Tap below to log a shop visit with optional shop-front photo.",
                    actionLabel = "Add Marketing Visit",
                    onAction = { onNavigate("marketing_visits") }
                )
            }
        } else {
            items(myVisits.take(6), key = { it.id }) { visit ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenVisitDetail(visit) }
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        VisitDashboardRow(
                            visit = visit,
                            onOpenDetails = { onOpenVisitDetail(visit) },
                            onOpenPhoto = { onOpenVisitDetail(visit) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
