package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.AppLabels
import com.example.data.AppLang
import com.example.data.DateFormatUtils
import com.example.data.MarketingVisit
import com.example.data.SecurityUtils
import com.example.data.StaffMember
import com.example.ui.components.Base64PhotoThumbnail
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullPhotoDialog
import com.example.ui.components.SearchField
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import java.io.File

@Composable
fun MarketingVisitsScreen(
    lang: AppLang,
    currentStaff: StaffMember,
    visits: List<MarketingVisit>,
    isBusy: Boolean,
    initialDetailVisit: MarketingVisit? = null,
    onClearInitialDetail: () -> Unit = {},
    onSaveVisit: (
        existingId: String?,
        shopName: String,
        ownerName: String,
        mobile: String,
        mobileConsent: Boolean,
        area: String,
        address: String,
        visitDate: String,
        purpose: String,
        discussionNotes: String,
        followUpRequired: Boolean,
        followUpDate: String,
        photoBase64: String,
        optionalLocationText: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteVisit: (MarketingVisit) -> Unit,
    onMessage: (String) -> Unit
) {
    val isAdmin = currentStaff.staffRole.isAdmin
    var search by remember { mutableStateOf("") }
    var empFilter by remember { mutableStateOf("ALL") }
    var areaFilter by remember { mutableStateOf("ALL") }
    var showTodayOnly by remember { mutableStateOf(false) }

    var showForm by remember { mutableStateOf(false) }
    var editingVisit by remember { mutableStateOf<MarketingVisit?>(null) }
    var detailVisit by remember(initialDetailVisit) { mutableStateOf(initialDetailVisit) }
    var deleteTarget by remember { mutableStateOf<MarketingVisit?>(null) }
    var fullPhotoVisit by remember { mutableStateOf<MarketingVisit?>(null) }

    val todayKey = DateFormatUtils.todayKey()
    val employees = remember(visits) { listOf("ALL") + visits.map { it.employeeName }.filter { it.isNotBlank() }.distinct().sorted() }
    val areas = remember(visits) { listOf("ALL") + visits.map { it.area }.filter { it.isNotBlank() }.distinct().sorted() }

    val filtered = remember(visits, search, empFilter, areaFilter, showTodayOnly, todayKey) {
        val q = search.trim().lowercase()
        visits.filter { v ->
            (!showTodayOnly || v.visitDate == todayKey) &&
                (empFilter == "ALL" || v.employeeName == empFilter) &&
                (areaFilter == "ALL" || v.area == areaFilter) &&
                (q.isEmpty() || v.shopName.lowercase().contains(q) || v.area.lowercase().contains(q) || v.employeeName.lowercase().contains(q))
        }
    }

    if (showForm) {
        MarketingVisitFormDialog(
            initial = editingVisit,
            isBusy = isBusy,
            onDismiss = { showForm = false; editingVisit = null },
            onMessage = onMessage,
            onSave = { shop, owner, mob, consent, area, addr, vDate, purp, notes, fReq, fDate, photo, loc ->
                onSaveVisit(editingVisit?.id, shop, owner, mob, consent, area, addr, vDate, purp, notes, fReq, fDate, photo, loc) {
                    showForm = false
                    editingVisit = null
                }
            }
        )
    }

    detailVisit?.let { v ->
        MarketingVisitDetailDialog(
            visit = v,
            canEdit = isAdmin || (v.employeeUid == currentStaff.authUid && currentStaff.canEditOwnVisit),
            canDelete = isAdmin,
            onEdit = {
                detailVisit = null
                onClearInitialDetail()
                editingVisit = v
                showForm = true
            },
            onDelete = {
                detailVisit = null
                onClearInitialDetail()
                deleteTarget = v
            },
            onViewPhoto = { fullPhotoVisit = v },
            onDismiss = {
                detailVisit = null
                onClearInitialDetail()
            }
        )
    }

    fullPhotoVisit?.let { v ->
        FullPhotoDialog(
            base64 = v.photoBase64,
            title = v.shopName,
            subtitle = "${v.area} • ${v.employeeName} • ${v.visitDate} ${v.visitTimeLabel}",
            onDismiss = { fullPhotoVisit = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Marketing Visit?",
            message = "Remove visit record for ${target.shopName} (${target.area})?",
            onConfirm = {
                onDeleteVisit(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingVisit = null; showForm = true },
                containerColor = GoldPrimary,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("add_visit_fab")
            ) {
                Icon(Icons.Outlined.AddAPhoto, contentDescription = "Add Marketing Visit")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(AppLabels.marketingVisits(lang), style = MaterialTheme.typography.headlineMedium, color = NavyDeep)
                    Text("Today: ${visits.count { it.visitDate == todayKey }}  •  Total: ${visits.size}", style = MaterialTheme.typography.bodySmall, color = GoldPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
            SearchField(query = search, onQueryChange = { search = it }, placeholder = "Search shop, area, or employee")

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = showTodayOnly, onClick = { showTodayOnly = !showTodayOnly }, label = { Text("Today Only") })
                if (isAdmin) {
                    employees.forEach { emp ->
                        FilterChip(selected = empFilter == emp, onClick = { empFilter = emp }, label = { Text(if (emp == "ALL") "All Staff" else emp.substringBefore(" ")) })
                    }
                }
                areas.forEach { area ->
                    FilterChip(selected = areaFilter == area, onClick = { areaFilter = area }, label = { Text(if (area == "ALL") "All Areas" else area) })
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Storefront,
                    title = "No marketing visits recorded",
                    subtitle = "Tap + to submit a shop visit with discussion notes, follow-up date, and shop-front photo.",
                    actionLabel = "Add Visit",
                    onAction = { editingVisit = null; showForm = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.id }) { visit ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().clickable { detailVisit = visit }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Base64PhotoThumbnail(
                                    base64 = visit.photoBase64,
                                    contentDescription = "Photo of ${visit.shopName}",
                                    modifier = Modifier.size(68.dp),
                                    onClick = { if (visit.hasPhoto && visit.photoBase64.isNotBlank()) fullPhotoVisit = visit else detailVisit = visit }
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(visit.shopName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                        Text("${visit.area} • ${visit.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("${visit.employeeName} • ${visit.visitDate} ${visit.visitTimeLabel}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                    if (visit.followUpRequired) {
                                        StatusPill(text = "Follow-up: ${visit.followUpDate.ifBlank { "Scheduled" }}", bgColor = StatusWarningBg, textColor = StatusWarning)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(76.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MarketingVisitFormDialog(
    initial: MarketingVisit?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    onSave: (String, String, String, Boolean, String, String, String, String, String, Boolean, String, String, String) -> Unit
) {
    val context = LocalContext.current
    var shopName by remember { mutableStateOf(initial?.shopName ?: "") }
    var ownerName by remember { mutableStateOf(initial?.ownerName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var mobileConsent by remember { mutableStateOf(initial?.mobileConsent ?: false) }
    var area by remember { mutableStateOf(initial?.area ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var visitDate by remember { mutableStateOf(initial?.visitDate?.ifBlank { DateFormatUtils.todayKey() } ?: DateFormatUtils.todayKey()) }
    var purpose by remember { mutableStateOf(initial?.purpose ?: "") }
    var notes by remember { mutableStateOf(initial?.discussionNotes ?: "") }
    var followUpRequired by remember { mutableStateOf(initial?.followUpRequired ?: false) }
    var followUpDate by remember { mutableStateOf(initial?.followUpDate ?: "") }
    var optionalLocation by remember { mutableStateOf(initial?.optionalLocationText ?: "") }
    var photoBase64 by remember { mutableStateOf(initial?.photoBase64 ?: "") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            SecurityUtils.compressImageUriToBase64(context, uri)
                .onSuccess { photoBase64 = it }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to load image") }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            SecurityUtils.compressImageUriToBase64(context, uri)
                .onSuccess { photoBase64 = it }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to process photo") }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "visit_photos").apply { mkdirs() }
            val file = File(dir, "visit_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            onMessage("Camera permission denied. You can still pick a photo from Gallery.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Marketing Visit" else "Edit Marketing Visit") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop / Business Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("visit_shop_input"))
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner / Contact Person (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = mobileConsent, onCheckedChange = { mobileConsent = it })
                    Text("Contact consented to save mobile number", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area / Locality *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("visit_area_input"))
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address / Landmark *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Visit Purpose *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Result / Discussion Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = optionalLocation, onValueChange = { optionalLocation = it }, label = { Text("Optional Landmark / GPS Note (Not forced)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Follow-up Required?", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = followUpRequired, onCheckedChange = { followUpRequired = it })
                }
                if (followUpRequired) {
                    OutlinedTextField(value = followUpDate, onValueChange = { followUpDate = it }, label = { Text("Follow-up Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                // Shop-front photo capture / gallery picker
                Text("Shop-Front / Visit Photo (Optional)", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val dir = File(context.cacheDir, "visit_photos").apply { mkdirs() }
                                val file = File(dir, "visit_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
                if (photoBase64.isNotBlank()) {
                    Base64PhotoThumbnail(
                        base64 = photoBase64,
                        contentDescription = "Selected shop photo",
                        modifier = Modifier.fillMaxWidth().height(150.dp)
                    )
                    TextButton(onClick = { photoBase64 = "" }) { Text("Remove Photo") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(shopName, ownerName, mobile, mobileConsent, area, address, visitDate, purpose, notes, followUpRequired, followUpDate, photoBase64, optionalLocation)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("save_visit_button")
            ) { Text("Save Visit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MarketingVisitDetailDialog(
    visit: MarketingVisit,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewPhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(visit.shopName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (canEdit) IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit Visit") }
                if (canDelete) IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete Visit", tint = MaterialTheme.colorScheme.error) }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (visit.hasPhoto && visit.photoBase64.isNotBlank()) {
                    Base64PhotoThumbnail(
                        base64 = visit.photoBase64,
                        contentDescription = "Shop photo",
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        onClick = onViewPhoto
                    )
                    Text("Tap photo to view full screen", style = MaterialTheme.typography.bodySmall, color = GoldPrimary)
                }
                StatusPill(text = "${visit.employeeName} • ${visit.visitDate} ${visit.visitTimeLabel}", bgColor = GoldContainer, textColor = GoldOnContainer)
                Text("Area: ${visit.area}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Address: ${visit.address}", style = MaterialTheme.typography.bodySmall)
                if (visit.ownerName.isNotBlank()) Text("Contact: ${visit.ownerName}", style = MaterialTheme.typography.bodySmall)
                if (visit.mobileConsent && visit.mobile.isNotBlank()) Text("Mobile: ${visit.mobile}", style = MaterialTheme.typography.bodySmall)
                Text("Purpose: ${visit.purpose}", style = MaterialTheme.typography.bodySmall)
                if (visit.discussionNotes.isNotBlank()) Text("Discussion: ${visit.discussionNotes}", style = MaterialTheme.typography.bodySmall)
                if (visit.optionalLocationText.isNotBlank()) Text("Location Note: ${visit.optionalLocationText}", style = MaterialTheme.typography.bodySmall)
                if (visit.followUpRequired) {
                    StatusPill(text = "Follow-up Date: ${visit.followUpDate.ifBlank { "Pending" }}", bgColor = StatusWarningBg, textColor = StatusWarning)
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onDismiss) { Text("Close") } }
    )
}
