package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AppLabels
import com.example.data.DateFormatUtils
import com.example.data.MarketingVisit
import com.example.data.SeagullOperationsRepository
import com.example.data.SeagullRepository
import com.example.data.StaffMember
import com.example.data.UiState
import com.example.data.signOutGoogle
import com.example.ui.components.CompanyLogoBadge
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPanel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AgreementsScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BackupAndAuditScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.EmployeeDashboardScreen
import com.example.ui.screens.EmployeeManagementScreen
import com.example.ui.screens.EnquiriesScreen
import com.example.ui.screens.FirstTimeSetupScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MarketingVisitsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UnauthorizedScreen
import com.example.ui.theme.GoldBright
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.PureWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun SeagullAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        LoginScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        androidx.compose.runtime.key(user.uid) {
            val vm: MainViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        val core = SeagullRepository(db)
                        val ops = SeagullOperationsRepository(core)
                        MainViewModel(
                            coreRepo = core,
                            opsRepo = ops,
                            currentUserId = user.uid,
                            currentUserEmail = user.email.orEmpty()
                        )
                    }
                }
            )
            AuthenticatedAppShell(vm = vm)
        }
    }
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector, val adminOnly: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionState by vm.sessionState.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()
    val lang by vm.appLang.collectAsStateWithLifecycle()
    val companyConfig by vm.companyConfig.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearSnackbar()
        }
    }

    val performSignOut: () -> Unit = {
        signOutGoogle(credentialManager, scope)
    }

    when (val state = sessionState) {
        is SessionState.Checking -> LoadingPanel("Verifying Seagull Finance account...")
        is SessionState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            ErrorBanner(message = state.message, onRetry = { vm.refreshSession() })
        }
        is SessionState.NeedsSetup -> FirstTimeSetupScreen(
            signedInEmail = vm.currentUserEmail,
            isBusy = isBusy,
            onSubmit = { name, pub, phone, l, accounts -> vm.completeSetup(name, pub, phone, l, accounts) },
            onSignOut = performSignOut
        )
        is SessionState.Unauthorized -> UnauthorizedScreen(
            email = state.email,
            reason = state.reason,
            onRetry = { vm.refreshSession() },
            onSignOut = performSignOut
        )
        is SessionState.PinLocked -> PinLockScreen(
            staff = state.staff,
            onUnlock = { vm.unlockWithPin(it) },
            onSignOut = performSignOut
        )
        is SessionState.Ready -> MainWorkspace(
            vm = vm,
            currentStaff = state.staff,
            companyConfig = companyConfig,
            lang = lang,
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onSignOut = performSignOut
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainWorkspace(
    vm: MainViewModel,
    currentStaff: StaffMember,
    companyConfig: com.example.data.CompanyConfig?,
    lang: com.example.data.AppLang,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val isAdmin = currentStaff.staffRole.isAdmin
    var currentRoute by remember { mutableStateOf("dashboard") }
    var selectedVisitDetail by remember { mutableStateOf<MarketingVisit?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val staffState by vm.staffState.collectAsStateWithLifecycle()
    val customersState by vm.customersState.collectAsStateWithLifecycle()
    val enquiriesState by vm.enquiriesState.collectAsStateWithLifecycle()
    val draftState by vm.masterDraftState.collectAsStateWithLifecycle()
    val agreementsState by vm.agreementsState.collectAsStateWithLifecycle()
    val attendanceState by vm.attendanceState.collectAsStateWithLifecycle()
    val visitsState by vm.marketingVisitsState.collectAsStateWithLifecycle()
    val paymentsState by vm.paymentsState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val auditLogsState by vm.auditLogsState.collectAsStateWithLifecycle()
    val backupsState by vm.backupsState.collectAsStateWithLifecycle()

    val staffList = (staffState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val enquiries = (enquiriesState as? UiState.Success)?.data.orEmpty()
    val masterDraft = (draftState as? UiState.Success)?.data
    val agreements = (agreementsState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val visits = (visitsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val backups = (backupsState as? UiState.Success)?.data.orEmpty()

    val unreadCount = remember(notifications, currentStaff.authUid) {
        notifications.count { currentStaff.authUid !in it.readByUids }
    }

    val bottomItems = remember {
        listOf(
            NavItem("dashboard", "Home", Icons.Outlined.Dashboard),
            NavItem("marketing_visits", "Visits", Icons.Outlined.Storefront),
            NavItem("attendance", "IN/OUT", Icons.Outlined.AccessTime),
            NavItem("customers", "Clients", Icons.Outlined.PersonAdd),
            NavItem("payments", "Pay", Icons.Outlined.CurrencyRupee)
        )
    }

    val allDrawerItems = remember(isAdmin) {
        listOf(
            NavItem("dashboard", AppLabels.dashboard(lang), Icons.Outlined.Dashboard),
            NavItem("customers", AppLabels.customers(lang), Icons.Outlined.PersonAdd),
            NavItem("enquiries", AppLabels.enquiries(lang), Icons.Outlined.QuestionAnswer),
            NavItem("marketing_visits", AppLabels.marketingVisits(lang), Icons.Outlined.Storefront),
            NavItem("attendance", AppLabels.attendance(lang), Icons.Outlined.AccessTime),
            NavItem("agreement_draft", AppLabels.agreementDraft(lang), Icons.Outlined.Description),
            NavItem("agreements", AppLabels.agreements(lang), Icons.Outlined.Description),
            NavItem("payments", AppLabels.payments(lang), Icons.Outlined.CurrencyRupee),
            NavItem("receipts", AppLabels.receipts(lang), Icons.Outlined.ReceiptLong),
            NavItem("reports", AppLabels.reports(lang), Icons.Outlined.Assessment, adminOnly = true),
            NavItem("notifications", AppLabels.notifications(lang), Icons.Outlined.Notifications),
            NavItem("employees", AppLabels.employees(lang), Icons.Outlined.Groups, adminOnly = true),
            NavItem("backup", AppLabels.backupRestore(lang), Icons.Outlined.Backup, adminOnly = true),
            NavItem("settings", AppLabels.settings(lang), Icons.Outlined.Settings)
        ).filter { !it.adminOnly || isAdmin }
    }

    BackHandler(enabled = currentRoute != "dashboard") {
        currentRoute = "dashboard"
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompanyLogoBadge(size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("SEAGULL FINANCE", style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                            Text(currentStaff.fullName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                HorizontalDivider()
                Spacer(Modifier.height(6.dp))
                allDrawerItems.forEach { item ->
                    NavigationDrawerItem(
                        icon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = currentRoute == item.route,
                        onClick = {
                            currentRoute = item.route
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(Modifier.height(12.dp))
                        bottomItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { currentRoute = item.route },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = NavyDeep,
                                titleContentColor = PureWhite,
                                navigationIconContentColor = PureWhite,
                                actionIconContentColor = GoldBright
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Open Menu")
                                }
                            },
                            title = {
                                Text(
                                    text = "Seagull Finance",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            actions = {
                                IconButton(onClick = { currentRoute = "notifications" }) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) Badge { Text("$unreadCount") }
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                                    }
                                }
                                IconButton(onClick = { currentRoute = "settings" }) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                bottomItems.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = { currentRoute = item.route },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (currentRoute) {
                            "dashboard" -> {
                                if (isAdmin) {
                                    AdminDashboardScreen(
                                        lang = lang,
                                        companyConfig = companyConfig,
                                        currentStaff = currentStaff,
                                        staffList = staffList,
                                        customers = customers,
                                        enquiries = enquiries,
                                        agreements = agreements,
                                        payments = payments,
                                        attendanceList = attendance,
                                        marketingVisits = visits,
                                        notifications = notifications,
                                        onNavigate = { currentRoute = it },
                                        onOpenVisitDetail = { v ->
                                            selectedVisitDetail = v
                                            currentRoute = "marketing_visits"
                                        }
                                    )
                                } else {
                                    val todayRec = attendance.firstOrNull { it.dateKey == DateFormatUtils.todayKey() && it.employeeUid == currentStaff.authUid }
                                    EmployeeDashboardScreen(
                                        lang = lang,
                                        currentStaff = currentStaff,
                                        todayAttendance = todayRec,
                                        myVisits = visits,
                                        myEnquiries = enquiries,
                                        myCustomers = customers,
                                        onMarkIn = { vm.markIn() },
                                        onMarkOut = { vm.markOut(it) },
                                        onNavigate = { currentRoute = it },
                                        onOpenVisitDetail = { v ->
                                            selectedVisitDetail = v
                                            currentRoute = "marketing_visits"
                                        }
                                    )
                                }
                            }
                            "customers" -> CustomersScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                customers = customers,
                                agreements = agreements,
                                payments = payments,
                                isBusy = isBusy,
                                onSaveCustomer = { id, name, mob, addr, vNo, vDet, cat, notes, done ->
                                    vm.saveCustomer(id, name, mob, addr, vNo, vDet, cat, notes, done)
                                },
                                onDeleteCustomer = { vm.deleteCustomer(it) }
                            )
                            "enquiries" -> EnquiriesScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                enquiries = enquiries,
                                staffList = staffList,
                                isBusy = isBusy,
                                onSaveEnquiry = { id, name, mob, cat, eDate, fDate, notes, empUid, empName, st, done ->
                                    vm.saveEnquiry(id, name, mob, cat, eDate, fDate, notes, empUid, empName, st, done)
                                }
                            )
                            "agreement_draft" -> AgreementsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                masterDraft = masterDraft,
                                customers = customers,
                                agreements = agreements,
                                isBusy = isBusy,
                                initialTab = 0,
                                onSaveDraft = { title, body -> vm.saveMasterDraft(title, body) },
                                onCreateAgreement = { cust, date, veh, rendered, onCreated ->
                                    vm.createAgreement(cust, date, veh, rendered, onCreated)
                                },
                                onMessage = { vm.showMessage(it) }
                            )
                            "agreements" -> AgreementsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                masterDraft = masterDraft,
                                customers = customers,
                                agreements = agreements,
                                isBusy = isBusy,
                                initialTab = 1,
                                onSaveDraft = { title, body -> vm.saveMasterDraft(title, body) },
                                onCreateAgreement = { cust, date, veh, rendered, onCreated ->
                                    vm.createAgreement(cust, date, veh, rendered, onCreated)
                                },
                                onMessage = { vm.showMessage(it) }
                            )
                            "attendance" -> AttendanceScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                attendanceList = attendance,
                                isBusy = isBusy,
                                onMarkIn = { vm.markIn() },
                                onMarkOut = { vm.markOut(it) },
                                onCorrect = { rec, st, inL, outL, dur, reason, done ->
                                    vm.correctAttendance(rec, st, inL, outL, dur, reason, done)
                                },
                                onMessage = { vm.showMessage(it) }
                            )
                            "marketing_visits" -> MarketingVisitsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                visits = visits,
                                isBusy = isBusy,
                                initialDetailVisit = selectedVisitDetail,
                                onClearInitialDetail = { selectedVisitDetail = null },
                                onSaveVisit = { id, shop, owner, mob, consent, area, addr, vDate, purp, notes, fReq, fDate, photo, loc, done ->
                                    vm.saveMarketingVisit(id, shop, owner, mob, consent, area, addr, vDate, purp, notes, fReq, fDate, photo, loc, done)
                                },
                                onDeleteVisit = { vm.deleteMarketingVisit(it) },
                                onMessage = { vm.showMessage(it) }
                            )
                            "payments" -> PaymentsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                customers = customers,
                                payments = payments,
                                isBusy = isBusy,
                                initialTab = 0,
                                onAddPayment = { cust, amt, pDate, mode, ref, notes, onCreated ->
                                    vm.addPayment(cust, amt, pDate, mode, ref, notes, onCreated)
                                },
                                onVerifyPayment = { pay, st -> vm.verifyPayment(pay, st) },
                                onMessage = { vm.showMessage(it) }
                            )
                            "receipts" -> PaymentsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                customers = customers,
                                payments = payments,
                                isBusy = isBusy,
                                initialTab = 1,
                                onAddPayment = { cust, amt, pDate, mode, ref, notes, onCreated ->
                                    vm.addPayment(cust, amt, pDate, mode, ref, notes, onCreated)
                                },
                                onVerifyPayment = { pay, st -> vm.verifyPayment(pay, st) },
                                onMessage = { vm.showMessage(it) }
                            )
                            "reports" -> if (isAdmin) {
                                ReportsScreen(
                                    lang = lang,
                                    customers = customers,
                                    enquiries = enquiries,
                                    agreements = agreements,
                                    attendance = attendance,
                                    visits = visits,
                                    payments = payments,
                                    onMessage = { vm.showMessage(it) }
                                )
                            } else {
                                Text("Admin access required.", modifier = Modifier.padding(24.dp))
                            }
                            "notifications" -> NotificationsScreen(
                                lang = lang,
                                currentUid = currentStaff.authUid,
                                notifications = notifications,
                                onMarkRead = { vm.markNotificationRead(it) }
                            )
                            "employees" -> if (isAdmin) {
                                EmployeeManagementScreen(
                                    lang = lang,
                                    staffList = staffList,
                                    isBusy = isBusy,
                                    onSaveStaff = { id, input, active, done -> vm.saveStaffMember(id, input, active, done) }
                                )
                            } else {
                                Text("Admin access required.", modifier = Modifier.padding(24.dp))
                            }
                            "backup" -> if (isAdmin) {
                                BackupAndAuditScreen(
                                    lang = lang,
                                    companyConfig = companyConfig,
                                    staffList = staffList,
                                    customers = customers,
                                    enquiries = enquiries,
                                    masterDraft = masterDraft,
                                    agreements = agreements,
                                    attendance = attendance,
                                    visits = visits,
                                    payments = payments,
                                    backups = backups,
                                    auditLogs = auditLogs,
                                    onLogBackup = { lbl, sum, type -> vm.logBackupEvent(lbl, sum, type) },
                                    onMessage = { vm.showMessage(it) }
                                )
                            } else {
                                Text("Admin access required.", modifier = Modifier.padding(24.dp))
                            }
                            "settings" -> SettingsScreen(
                                lang = lang,
                                currentStaff = currentStaff,
                                companyConfig = companyConfig,
                                onSetLang = { vm.setLanguage(it) },
                                onChangePin = { vm.changeOwnPin(it) },
                                onQuickLock = { vm.lockWithPin() },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
