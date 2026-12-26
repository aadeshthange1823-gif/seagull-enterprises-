package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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

class SeagullOperationsRepository(
    private val core: SeagullRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val db = core.db

    private fun <T> Flow<T>.logAndRethrow(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- ATTENDANCE ---
    fun observeAttendance(isAdmin: Boolean): Flow<List<AttendanceRecord>> = flow {
        val uid = core.requireUserId()
        val query = if (isAdmin) {
            db.collection("attendance")
        } else {
            db.collection("attendance").whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<AttendanceRecord> { it.dateKey }.thenByDescending { it.inTimeMillis })
                }
                .logAndRethrow(uid, "attendance")
        )
    }

    suspend fun markAttendanceIn(actor: StaffMember): Result<Unit> = try {
        val uid = core.requireUserId()
        val dateKey = DateFormatUtils.todayKey()
        val docId = "${uid}_${dateKey}"
        val ref = db.collection("attendance").document(docId)
        val snap = ref.get().await()
        if (snap.exists()) {
            return Result.failure(IllegalStateException("You have already marked IN for today ($dateKey)."))
        }
        val now = System.currentTimeMillis()
        val isLate = DateFormatUtils.isLateArrival(now)
        val timeLabel = DateFormatUtils.formatTimeLabel(now)
        ref.set(
            mapOf(
                "employeeUid" to uid,
                "employeeStaffId" to actor.id,
                "employeeName" to actor.fullName,
                "employeeRole" to actor.role,
                "dateKey" to dateKey,
                "inTimeMillis" to now,
                "outTimeMillis" to 0L,
                "inTimeLabel" to timeLabel,
                "outTimeLabel" to "",
                "status" to if (isLate) "LATE" else "IN",
                "lateArrival" to isLate,
                "workingDurationMinutes" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.createNotification(
            targetRole = "ADMIN",
            targetUid = "",
            type = "ATTENDANCE_IN",
            title = "Employee IN",
            message = "${actor.fullName} marked IN at $timeLabel${if (isLate) " (Late)" else ""}",
            actorName = actor.fullName
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "attendance")
        Result.failure(e)
    }

    suspend fun markAttendanceOut(todayRecord: AttendanceRecord, actor: StaffMember): Result<Unit> = try {
        val uid = core.requireUserId()
        if (todayRecord.inTimeMillis <= 0L) {
            return Result.failure(IllegalStateException("Please mark IN first before marking OUT."))
        }
        if (todayRecord.outTimeMillis > 0L) {
            return Result.failure(IllegalStateException("You have already marked OUT for today."))
        }
        val now = System.currentTimeMillis().coerceAtLeast(todayRecord.inTimeMillis + 1000L)
        val durationMin = ((now - todayRecord.inTimeMillis) / 60_000L).coerceIn(0L, 1440L)
        val timeLabel = DateFormatUtils.formatTimeLabel(now)
        db.collection("attendance").document(todayRecord.id).update(
            mapOf(
                "outTimeMillis" to now,
                "outTimeLabel" to timeLabel,
                "status" to "OUT",
                "workingDurationMinutes" to durationMin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.createNotification(
            targetRole = "ADMIN",
            targetUid = "",
            type = "ATTENDANCE_OUT",
            title = "Employee OUT",
            message = "${actor.fullName} marked OUT at $timeLabel (${DateFormatUtils.formatDuration(durationMin)})",
            actorName = actor.fullName
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "attendance/${todayRecord.id}")
        Result.failure(e)
    }

    suspend fun correctAttendanceByAdmin(
        record: AttendanceRecord,
        newStatus: String,
        newInLabel: String,
        newOutLabel: String,
        newDurationMinutes: Long,
        reason: String,
        actor: StaffMember
    ): Result<Unit> = try {
        val uid = core.requireUserId()
        require(reason.trim().length >= 3) { "A correction reason is required for audit logging." }
        db.collection("attendance").document(record.id).update(
            mapOf(
                "status" to newStatus,
                "inTimeLabel" to newInLabel.trim(),
                "outTimeLabel" to newOutLabel.trim(),
                "workingDurationMinutes" to newDurationMinutes.coerceIn(0L, 1440L),
                "correctionReason" to reason.trim(),
                "correctedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.recordAuditLog(
            action = "ATTENDANCE_CORRECT",
            entityType = "AttendanceRecord",
            entityId = record.id,
            summary = "Corrected ${record.employeeName} (${record.dateKey}) to $newStatus. Reason: ${reason.trim()}",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "attendance/${record.id}")
        Result.failure(e)
    }

    // --- MARKETING FIELD VISITS ---
    fun observeMarketingVisits(isAdmin: Boolean): Flow<List<MarketingVisit>> = flow {
        val uid = core.requireUserId()
        val query = if (isAdmin) {
            db.collection("marketing_visits")
        } else {
            db.collection("marketing_visits").whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MarketingVisit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "marketing_visits")
        )
    }

    suspend fun saveMarketingVisit(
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
        actor: StaffMember
    ): Result<Unit> = try {
        val uid = core.requireUserId()
        require(shopName.trim().length >= 2) { "Shop / Business name is required." }
        require(area.trim().length >= 2) { "Area / Locality is required." }
        require(address.trim().length >= 2) { "Shop address or landmark is required." }
        require(purpose.trim().length >= 2) { "Visit purpose is required." }

        val timeLabel = DateFormatUtils.formatTimeLabel()
        val hasPhoto = photoBase64.isNotBlank()
        val safeMobile = if (mobileConsent) mobile.trim() else ""
        val ref = if (existingId.isNullOrBlank()) db.collection("marketing_visits").document() else db.collection("marketing_visits").document(existingId)
        val isCreate = existingId.isNullOrBlank()

        if (isCreate) {
            val payload = mutableMapOf<String, Any>(
                "employeeUid" to uid,
                "employeeStaffId" to actor.id,
                "employeeName" to actor.fullName,
                "shopName" to shopName.trim(),
                "ownerName" to ownerName.trim(),
                "mobile" to safeMobile,
                "mobileConsent" to mobileConsent,
                "area" to area.trim(),
                "address" to address.trim(),
                "visitDate" to visitDate.ifBlank { DateFormatUtils.todayKey() },
                "visitTimeLabel" to timeLabel,
                "purpose" to purpose.trim(),
                "discussionNotes" to discussionNotes.trim(),
                "followUpRequired" to followUpRequired,
                "followUpDate" to if (followUpRequired) followUpDate.trim() else "",
                "hasPhoto" to hasPhoto,
                "optionalLocationText" to optionalLocationText.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasPhoto) payload["photoBase64"] = photoBase64
            ref.set(payload).await()

            core.createNotification(
                targetRole = "ADMIN",
                targetUid = "",
                type = "MARKETING_VISIT",
                title = "New Marketing Visit",
                message = "${actor.fullName} visited ${shopName.trim()} (${area.trim()}) at $timeLabel",
                actorName = actor.fullName
            )
            if (hasPhoto) {
                core.createNotification(
                    targetRole = "ADMIN",
                    targetUid = "",
                    type = "VISIT_PHOTO",
                    title = "Visit Photo Uploaded",
                    message = "Shop photo uploaded for ${shopName.trim()} by ${actor.fullName}",
                    actorName = actor.fullName
                )
            }
        } else {
            val updates = mutableMapOf<String, Any>(
                "shopName" to shopName.trim(),
                "ownerName" to ownerName.trim(),
                "mobile" to safeMobile,
                "mobileConsent" to mobileConsent,
                "area" to area.trim(),
                "address" to address.trim(),
                "purpose" to purpose.trim(),
                "discussionNotes" to discussionNotes.trim(),
                "followUpRequired" to followUpRequired,
                "followUpDate" to if (followUpRequired) followUpDate.trim() else "",
                "hasPhoto" to hasPhoto,
                "optionalLocationText" to optionalLocationText.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasPhoto) updates["photoBase64"] = photoBase64
            ref.update(updates).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "marketing_visits")
        Result.failure(e)
    }

    suspend fun deleteMarketingVisit(visit: MarketingVisit, actor: StaffMember): Result<Unit> = try {
        val uid = core.requireUserId()
        db.collection("marketing_visits").document(visit.id).delete().await()
        core.recordAuditLog(
            action = "VISIT_DELETE",
            entityType = "MarketingVisit",
            entityId = visit.id,
            summary = "Deleted marketing visit ${visit.shopName} (${visit.area})",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "marketing_visits/${visit.id}")
        Result.failure(e)
    }

    // --- PAYMENTS ---
    fun observePayments(isAdmin: Boolean): Flow<List<PaymentRecord>> = flow {
        val uid = core.requireUserId()
        val query = if (isAdmin) {
            db.collection("payments")
        } else {
            db.collection("payments").whereEqualTo("createdByUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "payments")
        )
    }

    suspend fun addPaymentEntry(
        customer: Customer,
        amountReceived: Double,
        paymentDate: String,
        mode: PaymentMode,
        referenceNumber: String,
        notes: String,
        actor: StaffMember
    ): Result<PaymentRecord> = try {
        val uid = core.requireUserId()
        require(amountReceived > 0.0) { "Amount received must be greater than zero." }
        val ref = db.collection("payments").document()
        val rcptNo = "RCP-${DateFormatUtils.todayKey().replace("-", "")}-${ref.id.take(4).uppercase(Locale.ROOT)}"
        val initialStatus = if (actor.staffRole.isAdmin) VerificationStatus.VERIFIED else VerificationStatus.PENDING
        ref.set(
            mapOf(
                "receiptNumber" to rcptNo,
                "customerId" to customer.id,
                "customerName" to customer.fullName,
                "mobile" to customer.mobile,
                "amountReceived" to amountReceived,
                "paymentDate" to paymentDate.ifBlank { DateFormatUtils.todayKey() },
                "paymentMode" to mode.name,
                "referenceNumber" to referenceNumber.trim(),
                "notes" to notes.trim(),
                "verificationStatus" to initialStatus.name,
                "verifiedByUid" to if (actor.staffRole.isAdmin) uid else "",
                "verifiedByName" to if (actor.staffRole.isAdmin) actor.fullName else "",
                "createdByUid" to uid,
                "createdByName" to actor.fullName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.createNotification(
            targetRole = "ADMIN",
            targetUid = "",
            type = "PAYMENT_SUBMITTED",
            title = "Payment Entry Submitted",
            message = "${DateFormatUtils.formatInr(amountReceived)} from ${customer.fullName} (${mode.label}) by ${actor.fullName}",
            actorName = actor.fullName
        )
        core.recordAuditLog(
            action = "PAYMENT_CREATE",
            entityType = "PaymentRecord",
            entityId = ref.id,
            summary = "Payment $rcptNo: ${DateFormatUtils.formatInr(amountReceived)} from ${customer.fullName} (${mode.label})",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(
            PaymentRecord(
                id = ref.id,
                receiptNumber = rcptNo,
                customerId = customer.id,
                customerName = customer.fullName,
                mobile = customer.mobile,
                amountReceived = amountReceived,
                paymentDate = paymentDate.ifBlank { DateFormatUtils.todayKey() },
                paymentMode = mode.name,
                referenceNumber = referenceNumber.trim(),
                notes = notes.trim(),
                verificationStatus = initialStatus.name,
                verifiedByUid = if (actor.staffRole.isAdmin) uid else "",
                verifiedByName = if (actor.staffRole.isAdmin) actor.fullName else "",
                createdByUid = uid,
                createdByName = actor.fullName
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payments")
        Result.failure(e)
    }

    suspend fun verifyPayment(payment: PaymentRecord, newStatus: VerificationStatus, actor: StaffMember): Result<Unit> = try {
        val uid = core.requireUserId()
        db.collection("payments").document(payment.id).update(
            mapOf(
                "verificationStatus" to newStatus.name,
                "verifiedByUid" to uid,
                "verifiedByName" to actor.fullName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.recordAuditLog(
            action = "PAYMENT_VERIFY",
            entityType = "PaymentRecord",
            entityId = payment.id,
            summary = "Marked payment ${payment.receiptNumber} as ${newStatus.label}",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payments/${payment.id}")
        Result.failure(e)
    }

    // --- NOTIFICATIONS, AUDIT LOGS, BACKUPS ---
    fun observeNotifications(isAdmin: Boolean): Flow<List<AppNotification>> = flow {
        val uid = core.requireUserId()
        if (isAdmin) {
            emitAll(
                db.collection("notifications").snapshots()
                    .map { snap ->
                        snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .logAndRethrow(uid, "notifications")
            )
        } else {
            val directFlow = db.collection("notifications").whereEqualTo("targetUid", uid).snapshots()
                .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            val roleFlow = db.collection("notifications").whereIn("targetRole", listOf("ALL", "EMPLOYEE")).snapshots()
                .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            emitAll(
                combine(directFlow, roleFlow) { d, r ->
                    (d + r).distinctBy { it.id }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }.logAndRethrow(uid, "notifications")
            )
        }
    }

    suspend fun markNotificationRead(notification: AppNotification): Result<Unit> = try {
        val uid = core.requireUserId()
        if (uid in notification.readByUids) return Result.success(Unit)
        db.collection("notifications").document(notification.id).update(
            mapOf(
                "readByUids" to (notification.readByUids + uid).distinct().take(25),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/${notification.id}")
        Result.failure(e)
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = core.requireUserId()
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "audit_logs")
        )
    }

    fun observeBackups(): Flow<List<BackupRecord>> = flow {
        val uid = core.requireUserId()
        emitAll(
            db.collection("backups").snapshots()
                .map { snap ->
                    snap.toObjects(BackupRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, "backups")
        )
    }

    suspend fun logBackupEvent(label: String, summary: String, type: String, actor: StaffMember): Result<Unit> = try {
        val uid = core.requireUserId()
        db.collection("backups").document().set(
            mapOf(
                "backupLabel" to label.take(140),
                "recordCountsSummary" to summary.take(400),
                "backupType" to type,
                "createdByUid" to uid,
                "createdByName" to actor.fullName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("company_config").document("main").update(
            mapOf(
                "lastBackupAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        core.recordAuditLog(
            action = if (type == "RESTORE") "RESTORE" else "BACKUP_EXPORT",
            entityType = "BackupRecord",
            entityId = "main",
            summary = "$label • $summary",
            actorUid = uid,
            actorName = actor.fullName,
            actorRole = actor.role
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "backups")
        Result.failure(e)
    }
}
