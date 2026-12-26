package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SeagullRepository
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.CompanyLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite

@Composable
fun LoginScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_finance_banner) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(NavyDeep, NavyPrimary, NavyDeep))
            )
    ) {
        AsyncImage(
            model = R.drawable.img_finance_banner,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            modifier = Modifier.fillMaxWidth().height(340.dp).align(Alignment.TopCenter),
            contentScale = ContentScale.Crop,
            alpha = 0.42f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CompanyLogoBadge(size = 92.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "SEAGULL ENTERPRISES",
                style = MaterialTheme.typography.displaySmall,
                color = PureWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = "PRIVATE FINANCE",
                style = MaterialTheme.typography.titleMedium,
                color = GoldBright,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            StatusPill(
                text = "SANTOSH . S. HARCHANDE  •  9867365562",
                bgColor = GoldBright.copy(alpha = 0.16f),
                textColor = GoldBright
            )

            Spacer(Modifier.height(30.dp))

            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Authorized Staff Sign-In",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NavyDeep,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "अधिकृत कर्मचारी व अ‍ॅडमिन लॉगिन",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Sign in securely using your registered company Google account. Role permissions (2 Admins & 5 Employees) are verified against the cloud database.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))

                    if (errorMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = errorMsg!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMsg = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMsg = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_signin_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = PureWhite)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = GoldBright,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Office Support: 9867365562",
                            style = MaterialTheme.typography.labelMedium,
                            color = NavyPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Vehicle Mortgage • Property Lock & Key • Personal • Private Finance",
                style = MaterialTheme.typography.bodySmall,
                color = PureWhite.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
        }
    }
}

private class SetupSlotState(
    val slotTitle: String,
    val role: StaffRole,
    defaultName: String,
    defaultUsername: String,
    defaultEmail: String,
    defaultMobile: String,
    defaultDesignation: String,
    defaultFieldMarketing: Boolean,
    defaultCanGenAgreement: Boolean,
    defaultCanEditVisit: Boolean,
    defaultCanViewAll: Boolean
) {
    var fullName by mutableStateOf(defaultName)
    var username by mutableStateOf(defaultUsername)
    var googleEmail by mutableStateOf(defaultEmail)
    var mobile by mutableStateOf(defaultMobile)
    var designation by mutableStateOf(defaultDesignation)
    var fieldMarketing by mutableStateOf(defaultFieldMarketing)
    var pin by mutableStateOf("")
    var canGenerateAgreement by mutableStateOf(defaultCanGenAgreement)
    var canEditOwnVisit by mutableStateOf(defaultCanEditVisit)
    var canViewAllCustomers by mutableStateOf(defaultCanViewAll)
}

@Composable
fun FirstTimeSetupScreen(
    signedInEmail: String,
    isBusy: Boolean,
    onSubmit: (
        companyName: String,
        publicName: String,
        contactPhone: String,
        preferredLanguage: String,
        accounts: List<SeagullRepository.SetupStaffInput>
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var companyName by remember { mutableStateOf("SEAGULL ENTERPRISES PRIVATE FINANCE") }
    var publicName by remember { mutableStateOf("SANTOSH . S. HARCHANDE") }
    var contactPhone by remember { mutableStateOf("9867365562") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val slots = remember(signedInEmail) {
        mutableStateListOf(
            SetupSlotState("Admin 1 (Owner / Admin)", StaffRole.ADMIN_1, "SANTOSH . S. HARCHANDE", "owner_admin", signedInEmail, "9867365562", "Owner / Admin", false, true, true, true),
            SetupSlotState("Admin 2 (Sir / Admin)", StaffRole.ADMIN_2, "", "sir_admin", "", "", "Sir / Admin", false, true, true, true),
            SetupSlotState("Employee 1 (Field Marketing)", StaffRole.EMPLOYEE, "", "emp1", "", "", "Field Marketing", true, false, false, false),
            SetupSlotState("Employee 2 (Field Marketing)", StaffRole.EMPLOYEE, "", "emp2", "", "", "Field Marketing", true, false, false, false),
            SetupSlotState("Employee 3 (Field Marketing)", StaffRole.EMPLOYEE, "", "emp3", "", "", "Field Marketing", true, false, false, false),
            SetupSlotState("Employee 4 (Field Marketing)", StaffRole.EMPLOYEE, "", "emp4", "", "", "Field Marketing", true, false, false, false),
            SetupSlotState("Employee 5 (Office Staff)", StaffRole.EMPLOYEE, "", "emp5", "", "", "Office Executive", false, false, false, false)
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompanyLogoBadge(size = 44.dp)
                    Column {
                        Text("First-Time Secure Setup", style = MaterialTheme.typography.headlineSmall, color = NavyDeep)
                        Text("प्रथम सेटअप (2 अ‍ॅडमिन + 5 कर्मचारी)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign Out")
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Company Details", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Company Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = publicName,
                        onValueChange = { publicName = it },
                        label = { Text("Public Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Contact Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = "Register your 2 Admin and 5 Employee accounts below. Admin 1 is linked to your signed-in Google email ($signedInEmail). Leave optional employee slots blank if you prefer to add them later from Employee Management. Passcodes/PINs are stored salted & PBKDF2-hashed (never plain text).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            slots.forEachIndexed { idx, slot ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (slot.role.isAdmin) GoldContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, if (slot.role.isAdmin) GoldPrimary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (slot.role.isAdmin) Icons.Outlined.AdminPanelSettings else Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = if (slot.role.isAdmin) GoldPrimary else NavyPrimary
                            )
                            Text(slot.slotTitle, style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                        }
                        OutlinedTextField(
                            value = slot.fullName,
                            onValueChange = { slot.fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = slot.username,
                                onValueChange = { slot.username = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = slot.mobile,
                                onValueChange = { slot.mobile = it },
                                label = { Text("Mobile") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = slot.googleEmail,
                            onValueChange = { if (idx != 0) slot.googleEmail = it },
                            enabled = idx != 0,
                            label = { Text("Google Account Email (for secure login)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = slot.pin,
                            onValueChange = { slot.pin = it },
                            label = { Text("Optional Staff Quick-Lock PIN (4+ chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!slot.role.isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Field Marketing Employee", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = slot.fieldMarketing, onCheckedChange = { slot.fieldMarketing = it })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = slot.canGenerateAgreement, onCheckedChange = { slot.canGenerateAgreement = it })
                                Text("Can generate agreements", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = slot.canEditOwnVisit, onCheckedChange = { slot.canEditOwnVisit = it })
                                Text("Can edit own marketing visits", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val owner = slots.first()
                    if (owner.fullName.isBlank() || owner.username.isBlank()) {
                        validationError = "Admin 1 (Owner) full name and username are required."
                        return@Button
                    }
                    validationError = null
                    val accounts = slots.map {
                        SeagullRepository.SetupStaffInput(
                            fullName = it.fullName,
                            username = it.username,
                            googleEmail = it.googleEmail,
                            mobile = it.mobile,
                            designation = it.designation,
                            role = it.role,
                            fieldMarketing = it.fieldMarketing,
                            pinOrPassword = it.pin,
                            canGenerateAgreement = it.canGenerateAgreement,
                            canEditOwnVisit = it.canEditOwnVisit,
                            canViewAllCustomers = it.canViewAllCustomers
                        )
                    }
                    onSubmit(companyName, publicName, contactPhone, "BOTH", accounts)
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("complete_setup_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = PureWhite)
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(22.dp), color = GoldBright, strokeWidth = 2.dp)
                else Text("Complete Secure Company Setup", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun UnauthorizedScreen(
    email: String,
    reason: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = NavyDeep) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CompanyLogoBadge(size = 76.dp)
            Spacer(Modifier.height(18.dp))
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(34.dp))
                    Text("Access Restricted", style = MaterialTheme.typography.headlineSmall, color = NavyDeep)
                    Text(reason, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    StatusPill(text = email.ifBlank { "No email" }, bgColor = GoldContainer, textColor = GoldOnContainer)
                    HorizontalDivider()
                    Text(
                        text = "Ask the Owner / Admin (9867365562) to register or reactivate this Google email in Employee Management.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                    ) { Text("Check Access Again") }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
fun PinLockScreen(
    staff: StaffMember,
    onUnlock: (String) -> Boolean,
    onSignOut: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = NavyDeep) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CompanyLogoBadge(size = 72.dp)
            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.LockReset, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(32.dp))
                    Text("Session Locked", style = MaterialTheme.typography.headlineSmall, color = NavyDeep)
                    Text("${staff.fullName} (@${staff.username})", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it; error = null },
                        label = { Text("Enter Staff PIN / Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            if (!onUnlock(pin)) {
                                error = "Incorrect PIN. Please try again."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                    ) { Text("Unlock") }
                    TextButton(onClick = onSignOut) { Text("Sign Out") }
                }
            }
        }
    }
}
