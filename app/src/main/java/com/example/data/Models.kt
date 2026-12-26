package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class StaffRole(val label: String, val labelMr: String) {
    ADMIN_1("Admin 1 (Owner)", "मालक / अ‍ॅडमिन १"),
    ADMIN_2("Admin 2 (Sir)", "सर / अ‍ॅडमिन २"),
    EMPLOYEE("Employee", "कर्मचारी");

    val isAdmin: Boolean get() = this == ADMIN_1 || this == ADMIN_2

    companion object {
        fun fromRaw(raw: String): StaffRole =
            enumValues<StaffRole>().firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class FinanceCategory(val label: String, val labelMr: String) {
    VEHICLE_MORTGAGE("Vehicle Mortgage Finance", "वाहन तारण फायनान्स"),
    PROPERTY_LOCK_KEY("Property Lock & Key Finance", "प्रॉपर्टी लॉक अँड की फायनान्स"),
    PERSONAL_FINANCE("Personal Finance", "पर्सनल फायनान्स"),
    PRIVATE_FINANCE("Private Finance", "प्रायव्हेट फायनान्स");

    companion object {
        fun fromRaw(raw: String): FinanceCategory =
            enumValues<FinanceCategory>().firstOrNull { it.name == raw } ?: PRIVATE_FINANCE
    }
}

enum class EnquiryStatus(val label: String, val labelMr: String) {
    NEW("New", "नवीन"),
    FOLLOW_UP("Follow-up", "फॉलो-अप"),
    CONVERTED("Converted", "रूपांतरित"),
    NOT_INTERESTED("Not Interested", "स्वारस्य नाही");

    companion object {
        fun fromRaw(raw: String): EnquiryStatus =
            enumValues<EnquiryStatus>().firstOrNull { it.name == raw } ?: NEW
    }
}

enum class PaymentMode(val label: String, val labelMr: String) {
    CASH("Cash", "रोख"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("Bank Transfer", "बँक ट्रान्सफर"),
    OTHER("Other", "इतर");

    companion object {
        fun fromRaw(raw: String): PaymentMode =
            enumValues<PaymentMode>().firstOrNull { it.name == raw } ?: CASH
    }
}

enum class VerificationStatus(val label: String, val labelMr: String) {
    PENDING("Pending", "प्रलंबित"),
    VERIFIED("Verified", "पडताळणी पूर्ण"),
    REJECTED("Rejected", "नाकारले");

    companion object {
        fun fromRaw(raw: String): VerificationStatus =
            enumValues<VerificationStatus>().firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class CompanyConfig(
    @DocumentId val id: String = "",
    val companyName: String = "SEAGULL ENTERPRISES PRIVATE FINANCE",
    val publicName: String = "SANTOSH . S. HARCHANDE",
    val contactPhone: String = "9867365562",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val setupCompleted: Boolean = false,
    val preferredLanguage: String = "BOTH",
    val lastBackupAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val username: String = "",
    val fullName: String = "",
    val role: String = StaffRole.EMPLOYEE.name,
    val googleEmail: String = "",
    val authUid: String = "",
    val mobile: String = "",
    val designation: String = "",
    val fieldMarketing: Boolean = false,
    val active: Boolean = true,
    val canGenerateAgreement: Boolean = false,
    val canEditOwnVisit: Boolean = false,
    val canViewAllCustomers: Boolean = false,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val staffRole: StaffRole get() = StaffRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val address: String = "",
    val vehicleNumber: String = "",
    val vehicleDetails: String = "",
    val financeCategory: String = FinanceCategory.PRIVATE_FINANCE.name,
    val notes: String = "",
    val assignedEmployeeUid: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val category: FinanceCategory get() = FinanceCategory.fromRaw(financeCategory)
}

@Keep
@IgnoreExtraProperties
data class Enquiry(
    @DocumentId val id: String = "",
    val customerName: String = "",
    val mobile: String = "",
    val serviceRequired: String = FinanceCategory.PRIVATE_FINANCE.name,
    val enquiryDate: String = "",
    val followUpDate: String = "",
    val notes: String = "",
    val assignedEmployeeUid: String = "",
    val assignedEmployeeName: String = "",
    val status: String = EnquiryStatus.NEW.name,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val category: FinanceCategory get() = FinanceCategory.fromRaw(serviceRequired)
    val enquiryStatus: EnquiryStatus get() = EnquiryStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AgreementDraft(
    @DocumentId val id: String = "",
    val title: String = "Master Security Agreement Draft",
    val bodyText: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgreementRecord(
    @DocumentId val id: String = "",
    val agreementNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val mobile: String = "",
    val vehicleNumber: String = "",
    val financeCategory: String = FinanceCategory.PRIVATE_FINANCE.name,
    val agreementDate: String = "",
    val renderedContent: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val category: FinanceCategory get() = FinanceCategory.fromRaw(financeCategory)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val employeeUid: String = "",
    val employeeStaffId: String = "",
    val employeeName: String = "",
    val employeeRole: String = StaffRole.EMPLOYEE.name,
    val dateKey: String = "",
    val inTimeMillis: Long = 0L,
    val outTimeMillis: Long = 0L,
    val inTimeLabel: String = "",
    val outTimeLabel: String = "",
    val status: String = "IN",
    val lateArrival: Boolean = false,
    val workingDurationMinutes: Long = 0L,
    val correctionReason: String = "",
    val correctedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketingVisit(
    @DocumentId val id: String = "",
    val employeeUid: String = "",
    val employeeStaffId: String = "",
    val employeeName: String = "",
    val shopName: String = "",
    val ownerName: String = "",
    val mobile: String = "",
    val mobileConsent: Boolean = false,
    val area: String = "",
    val address: String = "",
    val visitDate: String = "",
    val visitTimeLabel: String = "",
    val purpose: String = "",
    val discussionNotes: String = "",
    val followUpRequired: Boolean = false,
    val followUpDate: String = "",
    val hasPhoto: Boolean = false,
    val photoBase64: String = "",
    val optionalLocationText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val mobile: String = "",
    val amountReceived: Double = 0.0,
    val paymentDate: String = "",
    val paymentMode: String = PaymentMode.CASH.name,
    val referenceNumber: String = "",
    val notes: String = "",
    val verificationStatus: String = VerificationStatus.PENDING.name,
    val verifiedByUid: String = "",
    val verifiedByName: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val mode: PaymentMode get() = PaymentMode.fromRaw(paymentMode)
    val status: VerificationStatus get() = VerificationStatus.fromRaw(verificationStatus)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val targetRole: String = "ADMIN",
    val targetUid: String = "",
    val type: String = "INFO",
    val title: String = "",
    val message: String = "",
    val actorName: String = "",
    val dateLabel: String = "",
    val timeLabel: String = "",
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BackupRecord(
    @DocumentId val id: String = "",
    val backupLabel: String = "",
    val recordCountsSummary: String = "",
    val backupType: String = "MANUAL_EXPORT",
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Replaces ONLY the four approved agreement placeholders without altering any other text.
 */
object AgreementPlaceholderEngine {
    fun render(
        template: String,
        customerName: String,
        mobile: String,
        agreementDate: String,
        vehicleNumber: String
    ): String {
        return template
            .replace("{CUSTOMER_NAME}", customerName.trim())
            .replace("{MOBILE}", mobile.trim())
            .replace("{AGREEMENT_DATE}", agreementDate.trim())
            .replace("{VEHICLE_NUMBER}", vehicleNumber.trim())
    }
}
