package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgreementDraft
import com.example.data.AgreementRecord
import com.example.data.AppLang
import com.example.data.AppNotification
import com.example.data.AttendanceRecord
import com.example.data.AuditLog
import com.example.data.BackupRecord
import com.example.data.CompanyConfig
import com.example.data.Customer
import com.example.data.DateFormatUtils
import com.example.data.Enquiry
import com.example.data.EnquiryStatus
import com.example.data.FinanceCategory
import com.example.data.MarketingVisit
import com.example.data.PaymentMode
import com.example.data.PaymentRecord
import com.example.data.SeagullOperationsRepository
import com.example.data.SeagullRepository
import com.example.data.SecurityUtils
import com.example.data.StaffMember
import com.example.data.UiState
import com.example.data.VerificationStatus
import com.example.data.friendlyErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SessionState {
    data object Checking : SessionState
    data object NeedsSetup : SessionState
    data class Unauthorized(val email: String, val reason: String) : SessionState
    data class PinLocked(val staff: StaffMember) : SessionState
    data class Ready(val staff: StaffMember) : SessionState
    data class Error(val message: String) : SessionState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    val coreRepo: SeagullRepository,
    val opsRepo: SeagullOperationsRepository,
    val currentUserId: String,
    val currentUserEmail: String
) : ViewModel() {

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Checking)
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val _activeStaff = MutableStateFlow<StaffMember?>(null)
    val activeStaff: StateFlow<StaffMember?> = _activeStaff.asStateFlow()

    private val _companyConfig = MutableStateFlow<CompanyConfig?>(null)
    val companyConfig: StateFlow<CompanyConfig?> = _companyConfig.asStateFlow()

    private val _appLang = MutableStateFlow(AppLang.BOTH)
    val appLang: StateFlow<AppLang> = _appLang.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        refreshSession()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setLanguage(lang: AppLang) {
        _appLang.value = lang
    }

    fun refreshSession() {
        viewModelScope.launch {
            _sessionState.value = SessionState.Checking
            val cfgRes = coreRepo.getCompanyConfigOnce()
            if (cfgRes.isFailure) {
                val err = cfgRes.exceptionOrNull()!!
                _sessionState.value = SessionState.Error(friendlyErrorMessage(err))
                return@launch
            }
            val cfg = cfgRes.getOrNull()
            _companyConfig.value = cfg
            if (cfg == null || !cfg.setupCompleted) {
                _sessionState.value = SessionState.NeedsSetup
                return@launch
            }
            _appLang.value = when (cfg.preferredLanguage) {
                "EN" -> AppLang.EN
                "MR" -> AppLang.MR
                else -> AppLang.BOTH
            }

            val staffRes = coreRepo.resolveAndClaimCurrentStaff()
            if (staffRes.isFailure) {
                val err = staffRes.exceptionOrNull()!!
                _sessionState.value = SessionState.Error(friendlyErrorMessage(err))
                return@launch
            }
            val staff = staffRes.getOrNull()
            when {
                staff == null -> {
                    _activeStaff.value = null
                    _sessionState.value = SessionState.Unauthorized(
                        email = currentUserEmail,
                        reason = "This Google account is not yet registered by the Seagull Finance Admin."
                    )
                }
                !staff.active -> {
                    _activeStaff.value = null
                    _sessionState.value = SessionState.Unauthorized(
                        email = currentUserEmail,
                        reason = "Your staff account has been deactivated. Contact Admin."
                    )
                }
                else -> {
                    _activeStaff.value = staff
                    _sessionState.value = SessionState.Ready(staff)
                }
            }
        }
    }

    fun lockWithPin() {
        val s = _activeStaff.value ?: return
        if (s.passwordHash.isBlank()) {
            showMessage("Set a Staff PIN in Settings first to use Quick Lock.")
            return
        }
        _sessionState.value = SessionState.PinLocked(s)
    }

    fun unlockWithPin(pin: String): Boolean {
        val s = _activeStaff.value ?: return false
        return if (SecurityUtils.verifySecret(pin, s.passwordSalt, s.passwordHash)) {
            _sessionState.value = SessionState.Ready(s)
            true
        } else {
            false
        }
    }

    private fun <T> Flow<T>.toUiState(defaultMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error(fsError?.let { friendlyErrorMessage(it) } ?: error.message ?: defaultMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val staffState: StateFlow<UiState<List<StaffMember>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else coreRepo.observeStaff(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load staff list")

    val customersState: StateFlow<UiState<List<Customer>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else coreRepo.observeCustomers(staff.staffRole.isAdmin, staff.canViewAllCustomers)
        }
        .toUiState("Unable to load customers")

    val enquiriesState: StateFlow<UiState<List<Enquiry>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else coreRepo.observeEnquiries(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load enquiries")

    val masterDraftState: StateFlow<UiState<AgreementDraft?>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(null)
            else coreRepo.observeMasterDraft()
        }
        .toUiState("Unable to load agreement draft")

    val agreementsState: StateFlow<UiState<List<AgreementRecord>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else coreRepo.observeAgreements(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load agreements")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else opsRepo.observeAttendance(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load attendance")

    val marketingVisitsState: StateFlow<UiState<List<MarketingVisit>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else opsRepo.observeMarketingVisits(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load marketing visits")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else opsRepo.observePayments(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load payments")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null) flowOf(emptyList())
            else opsRepo.observeNotifications(staff.staffRole.isAdmin)
        }
        .toUiState("Unable to load notifications")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null || !staff.staffRole.isAdmin) flowOf(emptyList())
            else opsRepo.observeAuditLogs()
        }
        .toUiState("Unable to load audit logs")

    val backupsState: StateFlow<UiState<List<BackupRecord>>> = _activeStaff
        .flatMapLatest { staff ->
            if (staff == null || !staff.staffRole.isAdmin) flowOf(emptyList())
            else opsRepo.observeBackups()
        }
        .toUiState("Unable to load backup history")

    // --- ACTIONS ---
    fun completeSetup(
        companyName: String,
        publicName: String,
        contactPhone: String,
        preferredLanguage: String,
        accounts: List<SeagullRepository.SetupStaffInput>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.completeFirstTimeSetup(companyName, publicName, contactPhone, preferredLanguage, accounts)
            _isBusy.value = false
            res.onSuccess { owner ->
                _activeStaff.value = owner
                _companyConfig.value = CompanyConfig(
                    companyName = companyName,
                    publicName = publicName,
                    contactPhone = contactPhone,
                    ownerUid = currentUserId,
                    ownerEmail = currentUserEmail,
                    setupCompleted = true,
                    preferredLanguage = preferredLanguage
                )
                _sessionState.value = SessionState.Ready(owner)
                showMessage("Company setup completed successfully!")
            }.onFailure {
                showMessage(friendlyErrorMessage(it))
            }
        }
    }

    fun saveCustomer(
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        vehicleNumber: String,
        vehicleDetails: String,
        category: FinanceCategory,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.saveCustomer(existingId, fullName, mobile, address, vehicleNumber, vehicleDetails, category, notes, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage(if (existingId.isNullOrBlank()) "Customer added successfully" else "Customer updated")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun deleteCustomer(customer: Customer) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.deleteCustomer(customer, actor)
            _isBusy.value = false
            res.onSuccess { showMessage("Customer deleted") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun saveEnquiry(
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
        onDone: () -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.saveEnquiry(
                existingId, customerName, mobile, serviceRequired, enquiryDate,
                followUpDate, notes, assignedEmployeeUid, assignedEmployeeName, status, actor
            )
            _isBusy.value = false
            res.onSuccess {
                showMessage(if (existingId.isNullOrBlank()) "Enquiry submitted" else "Enquiry updated")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun saveMasterDraft(title: String, bodyText: String, onDone: () -> Unit = {}) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.saveMasterDraft(title, bodyText, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage("Master Agreement Draft saved")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun createAgreement(
        customer: Customer,
        agreementDate: String,
        vehicleNumber: String,
        renderedContent: String,
        onCreated: (AgreementRecord) -> Unit
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.createAgreementRecord(customer, agreementDate, vehicleNumber, renderedContent, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage("Agreement ${it.agreementNumber} saved")
                onCreated(it)
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun markIn() {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.markAttendanceIn(actor)
            _isBusy.value = false
            res.onSuccess { showMessage("Attendance IN marked at ${DateFormatUtils.formatTimeLabel()}") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun markOut(todayRecord: AttendanceRecord) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.markAttendanceOut(todayRecord, actor)
            _isBusy.value = false
            res.onSuccess { showMessage("Attendance OUT marked at ${DateFormatUtils.formatTimeLabel()}") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun correctAttendance(
        record: AttendanceRecord,
        newStatus: String,
        newInLabel: String,
        newOutLabel: String,
        newDurationMinutes: Long,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.correctAttendanceByAdmin(record, newStatus, newInLabel, newOutLabel, newDurationMinutes, reason, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage("Attendance corrected & logged in audit trail")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun saveMarketingVisit(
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
        onDone: () -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.saveMarketingVisit(
                existingId, shopName, ownerName, mobile, mobileConsent, area, address,
                visitDate, purpose, discussionNotes, followUpRequired, followUpDate,
                photoBase64, optionalLocationText, actor
            )
            _isBusy.value = false
            res.onSuccess {
                showMessage(if (existingId.isNullOrBlank()) "Marketing visit saved!" else "Visit updated")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun deleteMarketingVisit(visit: MarketingVisit) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.deleteMarketingVisit(visit, actor)
            _isBusy.value = false
            res.onSuccess { showMessage("Visit removed") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun addPayment(
        customer: Customer,
        amountReceived: Double,
        paymentDate: String,
        mode: PaymentMode,
        referenceNumber: String,
        notes: String,
        onCreated: (PaymentRecord) -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.addPaymentEntry(customer, amountReceived, paymentDate, mode, referenceNumber, notes, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage("Payment receipt ${it.receiptNumber} saved")
                onCreated(it)
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun verifyPayment(payment: PaymentRecord, newStatus: VerificationStatus) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.verifyPayment(payment, newStatus, actor)
            _isBusy.value = false
            res.onSuccess { showMessage("Payment marked ${newStatus.label}") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun markNotificationRead(notification: AppNotification) {
        viewModelScope.launch {
            opsRepo.markNotificationRead(notification)
        }
    }

    fun saveStaffMember(
        existingId: String?,
        input: SeagullRepository.SetupStaffInput,
        active: Boolean,
        onDone: () -> Unit = {}
    ) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.saveStaffMember(existingId, input, active, actor)
            _isBusy.value = false
            res.onSuccess {
                showMessage(if (existingId.isNullOrBlank()) "Staff account created" else "Staff account updated")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun changeOwnPin(newPin: String, onDone: () -> Unit = {}) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = coreRepo.changeOwnPin(actor.id, newPin)
            _isBusy.value = false
            res.onSuccess {
                val salt = SecurityUtils.generateSalt()
                val hash = SecurityUtils.hashSecret(newPin, salt)
                _activeStaff.value = actor.copy(passwordHash = hash, passwordSalt = salt)
                showMessage("Staff PIN updated securely")
                onDone()
            }.onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }

    fun logBackupEvent(label: String, summary: String, type: String) {
        val actor = _activeStaff.value ?: return
        viewModelScope.launch {
            opsRepo.logBackupEvent(label, summary, type, actor)
                .onSuccess { showMessage("$label recorded") }
                .onFailure { showMessage(friendlyErrorMessage(it)) }
        }
    }
}
