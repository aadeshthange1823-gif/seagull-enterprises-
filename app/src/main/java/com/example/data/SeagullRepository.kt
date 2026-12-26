package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SeagullRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    internal fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before continuing.")

    internal fun currentEmail(): String =
        auth.currentUser?.email?.lowercase(Locale.ROOT)?.trim().orEmpty()

    private fun <T> Flow<T>.logAndRethrow(uid: String, path: String, op: OperationType = OperationType.LIST): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- COMPANY SETUP & SESSION ---
    fun observeCompanyConfig(): Flow<CompanyConfig?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("company_config").document("main")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CompanyConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, "company_config/main", OperationType.GET)
        )
    }

    suspend fun getCompanyConfigOnce(): Result<CompanyConfig?> = try {
        requireUserId()
        val snap = db.collection("company_config").document("main").get().await()
        val cfg = if (snap.exists()) {
            snap.toObject(CompanyConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null
        Result.success(cfg)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "company_config/main")
        Result.failure(e)
    }

    /**
     * Resolves the signed-in user's StaffMember record and claims their authUid + role marker doc if needed.
     */
    suspend fun resolveAndClaimCurrentStaff(): Result<StaffMember?> = try {
        val uid = requireUserId()
        val email = currentEmail()
        val emailVerified = auth.currentUser?.isEmailVerified == true

        // 1. Try matching by linked authUid
        val byUid = db.collection("staff")
            .whereEqualTo("authUid", uid)
            .get()
            .await()
            .toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .firstOrNull()

        if (byUid != null) {
            if (byUid.active) ensureRoleMarker(uid, email, byUid)
            return Result.success(byUid)
        }

        // 2. Try claiming pre-registered invite by verified Google email
        if (emailVerified && email.isNotBlank()) {
            val byEmail = db.collection("staff")
                .whereEqualTo("googleEmail", email)
                .get()
                .await()
                .toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()

            if (byEmail != null) {
                if (byEmail.authUid.isBlank()) {
                    db.collection("staff").document(byEmail.id).update(
                        mapOf(
                            "authUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val claimed = byEmail.copy(authUid = uid)
                if (claimed.active) ensureRoleMarker(uid, email, claimed)
                return Result.success(claimed)
            }
        }
        Result.success(null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "staff")
        Result.failure(e)
    }

    private suspend fun ensureRoleMarker(uid: String, email: String, staff: StaffMember) {
        if (staff.staffRole.isAdmin) {
            val docRef = db.collection("admins").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "staffId" to staff.id,
                        "email" to (email.ifBlank { staff.googleEmail }),
                        "displayName" to staff.fullName,
                        "adminSlot" to staff.role,
                        "active" to staff.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } else {
            val docRef = db.collection("active_staff").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "staffId" to staff.id,
                        "email" to (email.ifBlank { staff.googleEmail }),
                        "displayName" to staff.fullName,
                        "active" to staff.active,
                        "fieldMarketing" to staff.fieldMarketing,
                        "canGenerateAgreement" to staff.canGenerateAgreement,
                        "canEditOwnVisit" to staff.canEditOwnVisit,
                        "canViewAllCustomers" to staff.canViewAllCustomers,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    data class SetupStaffInput(
        val fullName: String,
        val username: String,
        val googleEmail: String,
        val mobile: String,
        val designation: String,
        val role: StaffRole,
        val fieldMarketing: Boolean,
        val pinOrPassword: String,
        val canGenerateAgreement: Boolean,
        val canEditOwnVisit: Boolean,
        val canViewAllCustomers: Boolean
    )

    suspend fun completeFirstTimeSetup(
        companyName: String,
        publicName: String,
        contactPhone: String,
        preferredLanguage: String,
        accounts: List<SetupStaffInput>
    ): Result<StaffMember> = try {
        val uid = requireUserId()
        val email = currentEmail()
        val ownerInput = accounts.firstOrNull { it.role == StaffRole.ADMIN_1 }
            ?: error("Admin 1 (Owner) account is required.")

        // Create Admin 1 staff record + marker first (while company_config/main does not exist)
        val ownerStaffRef = db.collection("staff").document("admin_owner_1")
        val ownerSalt = SecurityUtils.generateSalt()
        val ownerHash = if (ownerInput.pinOrPassword.isNotBlank()) SecurityUtils.hashSecret(ownerInput.pinOrPassword, ownerSalt) else ""
        val ownerPayload = mapOf(
            "username" to ownerInput.username.trim().lowercase(Locale.ROOT),
            "fullName" to ownerInput.fullName.trim(),
            "role" to StaffRole.ADMIN_1.name,
            "googleEmail" to email.ifBlank { ownerInput.googleEmail.trim().lowercase(Locale.ROOT) },
            "authUid" to uid,
            "mobile" to ownerInput.mobile.trim(),
            "designation" to ownerInput.designation.trim().ifBlank { "Owner / Admin" },
            "fieldMarketing" to ownerInput.fieldMarketing,
            "active" to true,
            "canGenerateAgreement" to true,
            "canEditOwnVisit" to true,
            "canViewAllCustomers" to true,
            "passwordHash" to ownerHash,
            "passwordSalt" to if (ownerHash.isNotBlank()) ownerSalt else "",
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ownerStaffRef.set(ownerPayload).await()

        db.collection("admins").document(uid).set(
            mapOf(
                "uid" to uid,
                "staffId" to ownerStaffRef.id,
                "email" to email.ifBlank { ownerInput.googleEmail.trim().lowercase(Locale.ROOT) },
                "displayName" to ownerInput.fullName.trim(),
                "adminSlot" to StaffRole.ADMIN_1.name,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Lock company config
        db.collection("company_config").document("main").set(
            mapOf(
                "companyName" to companyName.trim(),
                "publicName" to publicName.trim(),
                "contactPhone" to contactPhone.trim(),
                "ownerUid" to uid,
                "ownerEmail" to email.ifBlank { ownerInput.googleEmail.trim().lowercase(Locale.ROOT) },
                "setupCompleted" to true,
                "preferredLanguage" to preferredLanguage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Create remaining accounts (Admin 2 + 5 employees)
        accounts.filter { it.role != StaffRole.ADMIN_1 }.forEachIndexed { idx, input ->
            if (input.fullName.isBlank() || input.username.isBlank() || input.googleEmail.isBlank()) return@forEachIndexed
            val salt = SecurityUtils.generateSalt()
            val hash = if (input.pinOrPassword.isNotBlank()) SecurityUtils.hashSecret(input.pinOrPassword, salt) else ""
            val docId = if (input.role == StaffRole.ADMIN_2) "admin_sir_2" else "emp_${idx + 1}"
            db.collection("staff").document(docId).set(
                mapOf(
                    "username" to input.username.trim().lowercase(Locale.ROOT),
                    "fullName" to input.fullName.trim(),
                    "role" to input.role.name,
                    "googleEmail" to input.googleEmail.trim().lowercase(Locale.ROOT),
                    "authUid" to "",
                    "mobile" to input.mobile.trim(),
                    "designation" to input.designation.trim().ifBlank {
                        if (input.fieldMarketing) "Field Marketing Executive" else "Office Executive"
                    },
                    "fieldMarketing" to input.fieldMarketing,
                    "active" to true,
                    "canGenerateAgreement" to input.canGenerateAgreement,
                    "canEditOwnVisit" to input.canEditOwnVisit,
                    "canViewAllCustomers" to input.canViewAllCustomers,
                    "passwordHash" to hash,
                    "passwordSalt" to if (hash.isNotBlank()) salt else "",
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Write initial blank agreement draft container ready for admin to paste legal terms
        db.collection("agreement_drafts").document("master").set(
            mapOf(
                "title" to "Master Security Agreement Draft",
                "bodyText" to "Paste or type your authorized agreement draft here. Available placeholders: {CUSTOMER_NAME}, {MOBILE}, {AGREEMENT_DATE}, {VEHICLE_NUMBER}",
                "updatedByUid" to uid,
                "updatedByName" to ownerInput.fullName.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        recordAuditLog(
            action = "COMPANY_SETUP",
            entityType = "CompanyConfig",
            entityId = "main",
            summary = "Completed initial company setup with ${accounts.size} staff accounts.",
            actorUid = uid,
            actorName = ownerInput.fullName.trim(),
            actorRole = StaffRole.ADMIN_1.name
        )

        val ownerObj = ownerStaffRef.get().await()
            .toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: StaffMember(id = ownerStaffRef.id, fullName = ownerInput.fullName, role = StaffRole.ADMIN_1.name, authUid = uid)
        Result.success(ownerObj)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "company_config/main")
        Result.failure(e)
    }

    // --- STAFF MANAGEMENT ---
    fun observeStaff(isAdmin: Boolean): Flow<List<StaffMember>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("staff")
        } else {
            db.collection("staff").whereEqualTo("authUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ !it.staffRole.isAdmin }, { it.fullName.lowercase(Locale.ROOT) }))
                }
                .logAndRethrow(uid, "staff")
        )
    }

    suspend fun saveStaffMember(
        existingId: String?,
        input: SetupStaffInput,
        active: Boolean,
        actor: StaffMember
    ): Result<Unit> = try {
        val uid = requireUserId()
        val ref = if (existingId.isNullOrBlank()) db.collection("staff").document() else db.collection("staff").document(existingId)
        val salt = if (input.pinOrPassword.isNotBlank()) SecurityUtils.generateSalt() else ""
        val hash = if (input.pinOrPassword.isNotBlank()) SecurityUtils.hashSecret(input.pinOrPassword, salt) else ""

        if (existingId.isNullOrBlank()) {
            ref.set(
                mapOf(
                    "username" to input.username.trim().lowercase(Locale.ROOT),
                    "fullName" to input.fullName.trim(),
                    "role" to input.role.name,
                    "googleEmail" to input.googleEmail.trim().lowercase(Locale.ROOT),
                    "authUid" to "",
                    "mobile" to input.mobile.trim(),
                    "designation" to input.designation.trim(),
                    "fieldMarketing" to input.fieldMarketing,
                    "active" to active,
                    "canGenerateAgreement" to input.canGenerateAgreement,
                    "canEditOwnVisit" to input.canEditOwnVisit,
                    "canViewAllCustomers" to input.canViewAllCustomers,
                    "passwordHash" to hash,
                    "passwordSalt" to salt,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "username" to input.username.trim().lowercase(Locale.ROOT),
                "fullName" to input.fullName.trim(),
                "role" to input.role.name,
                "googleEmail" to input.googleEmail.trim().lowercase(Locale.ROOT),
                "mobile" to input.mobile.trim(),
                "designation" to input.designation.trim(),
                "fieldMarketing" to input.fieldMarketing,
                "active" to active,
                "canGenerateAgreement" to input.canGenerateAgreement,
                "canEditOwnVisit" to input.canEditOwnVisit,
                "canViewAllCustomers" to input.canViewAllCustomers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hash.isNotBlank()) {
                updates["passwordHash"] = hash
                updates["passwordSalt"] = salt
            }
            ref.update(updates).await()

            // Sync or revoke active_staff / admins marker immediately
            val existingStaff = ref.get().await()
                .toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (existingStaff != null && existingStaff.authUid.isNotBlank()) {
                if (!active) {
                    db.collection("active_staff").document(existingStaff.authUid).delete().await()
                    if (existingStaff.authUid != uid) {
                        db.collection("admins").document(existingStaff.authUid).delete().await()
                    }
                } else if (!existingStaff.staffRole.isAdmin) {
                    db.collection("active_staff").document(existingStaff.authUid).set(
                        mapOf(
                            "uid" to existingStaff.authUid,
                            "staffId" to existingStaff.id,
                            "email" to existingStaff.googleEmail,
                            "displayName" to input.fullName.trim(),
                            "active" to true,
                            "fieldMarketing" to input.fieldMarketing,
                            "canGenerateAgreement" to input.canGenerateAgreement,
                            "canEditOwnVisit" to input.canEditOwnVisit,
                            "canViewAllCustomers" to input.canViewAllCustomers,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }

        recordAuditLog(
            action = if (existingId.isNullOrBlank()) "STAFF_CREATE" else "STAFF_EDIT",
            entityType = "StaffMember",
            entityId = ref.id,
            summary = "${if (existingId.isNullOrBlank()) "Added" else "Updated"} ${input.fullName} (${input.role.label}, active=$active)",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "staff")
        Result.failure(e)
    }

    suspend fun changeOwnPin(staffId: String, newPin: String): Result<Unit> = try {
        requireUserId()
        require(newPin.length >= 4) { "Passcode/PIN must be at least 4 characters." }
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashSecret(newPin, salt)
        db.collection("staff").document(staffId).update(
            mapOf(
                "passwordHash" to hash,
                "passwordSalt" to salt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "staff/$staffId")
        Result.failure(e)
    }

    // --- CUSTOMERS ---
    fun observeCustomers(isAdmin: Boolean, canViewAll: Boolean): Flow<List<Customer>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin || canViewAll) {
            db.collection("customers")
        } else {
            db.collection("customers").whereEqualTo("createdByUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "customers")
        )
    }

    suspend fun saveCustomer(
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        vehicleNumber: String,
        vehicleDetails: String,
        category: FinanceCategory,
        notes: String,
        actor: StaffMember
    ): Result<String> = try {
        val uid = requireUserId()
        require(fullName.trim().length >= 2) { "Enter valid customer name." }
        require(SecurityUtils.isValidMobile(mobile)) { "Enter valid mobile number." }
        require(address.trim().length >= 2) { "Enter customer address." }

        val ref = if (existingId.isNullOrBlank()) db.collection("customers").document() else db.collection("customers").document(existingId)
        val isCreate = existingId.isNullOrBlank()
        if (isCreate) {
            val payload = mapOf(
                "fullName" to fullName.trim(),
                "mobile" to mobile.trim(),
                "address" to address.trim(),
                "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.ROOT),
                "vehicleDetails" to vehicleDetails.trim(),
                "financeCategory" to category.name,
                "notes" to notes.trim(),
                "createdByUid" to uid,
                "createdByName" to actor.fullName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            createNotification(
                targetRole = "ADMIN",
                targetUid = "",
                type = "NEW_CUSTOMER",
                title = "New Customer Added",
                message = "${fullName.trim()} (${category.label}) added by ${actor.fullName}",
                actorName = actor.fullName
            )
        } else {
            ref.update(
                mapOf(
                    "fullName" to fullName.trim(),
                    "mobile" to mobile.trim(),
                    "address" to address.trim(),
                    "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.ROOT),
                    "vehicleDetails" to vehicleDetails.trim(),
                    "financeCategory" to category.name,
                    "notes" to notes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        recordAuditLog(
            action = if (isCreate) "CUSTOMER_CREATE" else "CUSTOMER_EDIT",
            entityType = "Customer",
            entityId = ref.id,
            summary = "${if (isCreate) "Created" else "Edited"} customer ${fullName.trim()} (${mobile.trim()})",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "customers")
        Result.failure(e)
    }

    suspend fun deleteCustomer(customer: Customer, actor: StaffMember): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("customers").document(customer.id).delete().await()
        recordAuditLog(
            action = "CUSTOMER_DELETE",
            entityType = "Customer",
            entityId = customer.id,
            summary = "Deleted customer ${customer.fullName} (${customer.mobile})",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "customers/${customer.id}")
        Result.failure(e)
    }

    // --- ENQUIRIES ---
    fun observeEnquiries(isAdmin: Boolean): Flow<List<Enquiry>> = flow {
        val uid = requireUserId()
        if (isAdmin) {
            emitAll(
                db.collection("enquiries").snapshots()
                    .map { snap ->
                        snap.toObjects(Enquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .logAndRethrow(uid, "enquiries")
            )
        } else {
            val createdFlow = db.collection("enquiries")
                .whereEqualTo("createdByUid", uid)
                .snapshots()
                .map { it.toObjects(Enquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            val assignedFlow = db.collection("enquiries")
                .whereEqualTo("assignedEmployeeUid", uid)
                .snapshots()
                .map { it.toObjects(Enquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            emitAll(
                combine(createdFlow, assignedFlow) { c, a ->
                    (c + a).distinctBy { it.id }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }.logAndRethrow(uid, "enquiries")
            )
        }
    }

    suspend fun saveEnquiry(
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
        actor: StaffMember
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(customerName.trim().length >= 2) { "Customer name is required." }
        require(SecurityUtils.isValidMobile(mobile)) { "Valid mobile number is required." }

        val ref = if (existingId.isNullOrBlank()) db.collection("enquiries").document() else db.collection("enquiries").document(existingId)
        if (existingId.isNullOrBlank()) {
            ref.set(
                mapOf(
                    "customerName" to customerName.trim(),
                    "mobile" to mobile.trim(),
                    "serviceRequired" to serviceRequired.name,
                    "enquiryDate" to enquiryDate.ifBlank { DateFormatUtils.todayKey() },
                    "followUpDate" to followUpDate.trim(),
                    "notes" to notes.trim(),
                    "assignedEmployeeUid" to assignedEmployeeUid.trim(),
                    "assignedEmployeeName" to assignedEmployeeName.trim(),
                    "status" to status.name,
                    "createdByUid" to uid,
                    "createdByName" to actor.fullName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification(
                targetRole = "ADMIN",
                targetUid = "",
                type = "NEW_ENQUIRY",
                title = "New Enquiry Submitted",
                message = "${customerName.trim()} for ${serviceRequired.label}",
                actorName = actor.fullName
            )
            if (assignedEmployeeUid.isNotBlank() && assignedEmployeeUid != uid) {
                createNotification(
                    targetRole = "EMPLOYEE",
                    targetUid = assignedEmployeeUid,
                    type = "FOLLOW_UP_DUE",
                    title = "New Enquiry Assigned",
                    message = "Follow up with ${customerName.trim()} (${mobile.trim()})",
                    actorName = actor.fullName
                )
            }
        } else {
            val updates = if (actor.staffRole.isAdmin) {
                mapOf(
                    "customerName" to customerName.trim(),
                    "mobile" to mobile.trim(),
                    "serviceRequired" to serviceRequired.name,
                    "followUpDate" to followUpDate.trim(),
                    "notes" to notes.trim(),
                    "assignedEmployeeUid" to assignedEmployeeUid.trim(),
                    "assignedEmployeeName" to assignedEmployeeName.trim(),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "status" to status.name,
                    "followUpDate" to followUpDate.trim(),
                    "notes" to notes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            ref.update(updates).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "enquiries")
        Result.failure(e)
    }

    // --- AGREEMENT DRAFT & GENERATED AGREEMENTS ---
    fun observeMasterDraft(): Flow<AgreementDraft?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("agreement_drafts").document("master")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AgreementDraft::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, "agreement_drafts/master", OperationType.GET)
        )
    }

    suspend fun saveMasterDraft(title: String, bodyText: String, actor: StaffMember): Result<Unit> = try {
        val uid = requireUserId()
        require(bodyText.isNotBlank()) { "Agreement draft text cannot be empty." }
        val ref = db.collection("agreement_drafts").document("master")
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Master Security Agreement Draft" },
                    "bodyText" to bodyText,
                    "updatedByUid" to uid,
                    "updatedByName" to actor.fullName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Master Security Agreement Draft" },
                    "bodyText" to bodyText,
                    "updatedByUid" to uid,
                    "updatedByName" to actor.fullName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        recordAuditLog(
            action = "DRAFT_EDIT",
            entityType = "AgreementDraft",
            entityId = "master",
            summary = "Updated master agreement draft (${bodyText.length} chars)",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "agreement_drafts/master")
        Result.failure(e)
    }

    fun observeAgreements(isAdmin: Boolean): Flow<List<AgreementRecord>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("agreements")
        } else {
            db.collection("agreements").whereEqualTo("createdByUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AgreementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "agreements")
        )
    }

    suspend fun createAgreementRecord(
        customer: Customer,
        agreementDate: String,
        vehicleNumber: String,
        renderedContent: String,
        actor: StaffMember
    ): Result<AgreementRecord> = try {
        val uid = requireUserId()
        val ref = db.collection("agreements").document()
        val agNo = "SG-${DateFormatUtils.todayKey().replace("-", "")}-${ref.id.take(4).uppercase(Locale.ROOT)}"
        ref.set(
            mapOf(
                "agreementNumber" to agNo,
                "customerId" to customer.id,
                "customerName" to customer.fullName,
                "mobile" to customer.mobile,
                "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.ROOT),
                "financeCategory" to customer.financeCategory,
                "agreementDate" to agreementDate.ifBlank { DateFormatUtils.todayKey() },
                "renderedContent" to renderedContent,
                "createdByUid" to uid,
                "createdByName" to actor.fullName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        createNotification(
            targetRole = "ADMIN",
            targetUid = "",
            type = "AGREEMENT_CREATED",
            title = "Agreement Generated",
            message = "$agNo created for ${customer.fullName} by ${actor.fullName}",
            actorName = actor.fullName
        )
        recordAuditLog(
            action = "AGREEMENT_CREATE",
            entityType = "AgreementRecord",
            entityId = ref.id,
            summary = "Generated agreement $agNo for ${customer.fullName}",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(
            AgreementRecord(
                id = ref.id,
                agreementNumber = agNo,
                customerId = customer.id,
                customerName = customer.fullName,
                mobile = customer.mobile,
                vehicleNumber = vehicleNumber.trim().uppercase(Locale.ROOT),
                financeCategory = customer.financeCategory,
                agreementDate = agreementDate.ifBlank { DateFormatUtils.todayKey() },
                renderedContent = renderedContent,
                createdByUid = uid,
                createdByName = actor.fullName
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "agreements")
        Result.failure(e)
    }

    internal suspend fun createNotification(
        targetRole: String,
        targetUid: String,
        type: String,
        title: String,
        message: String,
        actorName: String
    ) {
        try {
            db.collection("notifications").document().set(
                mapOf(
                    "targetRole" to targetRole,
                    "targetUid" to targetUid,
                    "type" to type,
                    "title" to title.take(120),
                    "message" to message.take(400),
                    "actorName" to actorName.take(120),
                    "dateLabel" to DateFormatUtils.todayKey(),
                    "timeLabel" to DateFormatUtils.formatTimeLabel(),
                    "readByUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
        }
    }

    internal suspend fun recordAuditLog(
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        actorUid: String,
        actorName: String,
        actorRole: String
    ) {
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "action" to action.take(60),
                    "entityType" to entityType.take(60),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(500),
                    "actorUid" to actorUid,
                    "actorName" to actorName.take(120),
                    "actorRole" to actorRole.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs")
        }
    }
}
