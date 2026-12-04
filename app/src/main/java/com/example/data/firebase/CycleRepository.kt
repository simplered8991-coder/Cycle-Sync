package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CycleDateUtil
import com.example.data.model.CycleProfile
import com.example.data.model.DailyLog
import com.example.data.model.MoodType
import com.example.data.model.PeriodFlow
import com.example.data.model.SharedDailyLog
import com.example.data.model.SymptomType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Locale

class CycleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleListenerErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .handleListenerErrors(uid, OperationType.GET, path)
            .collect { emit(it) }
    }

    fun observeOwnerCycle(ownerUid: String): Flow<CycleProfile?> = flow {
        val uid = requireUserId()
        check(uid == ownerUid) { "Refusing cross-user owner cycle observation." }
        val path = "cycles/$ownerUid"
        db.collection("cycles").document(ownerUid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(CycleProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .handleListenerErrors(uid, OperationType.GET, path)
            .collect { emit(it) }
    }

    fun observePartnerLinkedCycle(partnerUid: String): Flow<CycleProfile?> = flow {
        val uid = requireUserId()
        check(uid == partnerUid) { "Refusing cross-user partner cycle observation." }
        val path = "cycles"
        db.collection("cycles")
            .whereEqualTo("partnerUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CycleProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull()
            }
            .handleListenerErrors(uid, OperationType.LIST, path)
            .collect { emit(it) }
    }

    fun observeOwnerLogs(ownerUid: String): Flow<List<DailyLog>> = flow {
        val uid = requireUserId()
        check(uid == ownerUid) { "Refusing cross-user logs observation." }
        val path = "cycles/$ownerUid/logs"
        db.collection("cycles").document(ownerUid).collection("logs")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dateKey }
            }
            .handleListenerErrors(uid, OperationType.LIST, path)
            .collect { emit(it) }
    }

    fun observeSharedLogs(ownerUid: String, viewerUid: String): Flow<List<SharedDailyLog>> = flow {
        val uid = requireUserId()
        check(uid == viewerUid) { "Refusing cross-user shared logs observation." }
        val path = "cycles/$ownerUid/shared_logs"
        db.collection("cycles").document(ownerUid).collection("shared_logs")
            .whereArrayContains("allowedUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SharedDailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dateKey }
            }
            .handleListenerErrors(uid, OperationType.LIST, path)
            .collect { emit(it) }
    }

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<UserProfile> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid, displayName = sanitizeName(displayName))
                Result.success(existing)
            } else {
                val safeName = sanitizeName(displayName)
                val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("role", UserRole.OWNER.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        email = safeEmail,
                        role = UserRole.OWNER.name
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserRole(role: UserRole, linkedOwnerUid: String? = null): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "role" to role.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (linkedOwnerUid != null && linkedOwnerUid.isNotBlank()) {
                updates["linkedOwnerUid"] = linkedOwnerUid
            } else if (role == UserRole.OWNER) {
                updates["linkedOwnerUid"] = FieldValue.delete()
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCycleProfile(
        ownerName: String,
        averageCycleLength: Int,
        averagePeriodLength: Int,
        lastPeriodStart: String
    ): Result<Unit> {
        var docPath = "cycles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = sanitizeName(ownerName)
            val safeCycleLen = averageCycleLength.coerceIn(20, 45).toLong()
            val safePeriodLen = averagePeriodLength.coerceIn(2, 10).toLong()
            val safeStart = if (CycleDateUtil.parseKey(lastPeriodStart) != null) {
                lastPeriodStart
            } else {
                CycleDateUtil.todayKey()
            }

            val docRef = db.collection("cycles").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "ownerName" to safeName,
                        "averageCycleLength" to safeCycleLen,
                        "averagePeriodLength" to safePeriodLen,
                        "lastPeriodStart" to safeStart,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "ownerName" to safeName,
                        "averageCycleLength" to safeCycleLen,
                        "averagePeriodLength" to safePeriodLen,
                        "lastPeriodStart" to safeStart,
                        "sharePredictions" to true,
                        "shareSymptoms" to true,
                        "shareMoods" to true,
                        "shareNotes" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        cycleProfile: CycleProfile,
        sharePredictions: Boolean,
        shareSymptoms: Boolean,
        shareMoods: Boolean,
        shareNotes: Boolean
    ): Result<Unit> {
        var docPath = "cycles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            check(uid == cycleProfile.ownerUid) { "Only the cycle owner can change privacy settings." }
            val cycleRef = db.collection("cycles").document(uid)
            docPath = cycleRef.path
            val updatedProfile = cycleProfile.copy(
                sharePredictions = sharePredictions,
                shareSymptoms = shareSymptoms,
                shareMoods = shareMoods,
                shareNotes = shareNotes
            )

            // Re-project existing owner logs into shared_logs so privacy changes take effect immediately
            val ownerLogs = db.collection("cycles").document(uid).collection("logs")
                .get().await()
                .toObjects(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingSharedIds = db.collection("cycles").document(uid).collection("shared_logs")
                .get().await().documents.map { it.id }.toSet()

            val batch = db.batch()
            batch.update(
                cycleRef,
                mapOf(
                    "sharePredictions" to sharePredictions,
                    "shareSymptoms" to shareSymptoms,
                    "shareMoods" to shareMoods,
                    "shareNotes" to shareNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val allowedUids = buildAllowedUids(uid, updatedProfile.partnerUid)
            for (log in ownerLogs.take(400)) {
                val sharedRef = cycleRef.collection("shared_logs").document(log.dateKey)
                val sharedPayload = buildSharedLogMap(
                    ownerUid = uid,
                    dateKey = log.dateKey,
                    allowedUids = allowedUids,
                    periodFlow = PeriodFlow.fromRaw(log.periodFlow),
                    symptoms = log.symptoms,
                    mood = MoodType.fromRaw(log.mood),
                    energyLevel = log.energyLevel,
                    painLevel = log.painLevel,
                    partnerNote = log.partnerNote,
                    profile = updatedProfile,
                    isUpdate = log.dateKey in existingSharedIds
                )
                if (log.dateKey in existingSharedIds) {
                    batch.update(sharedRef, sharedPayload)
                } else {
                    batch.set(sharedRef, sharedPayload)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun generateInviteCode(cycleProfile: CycleProfile): Result<String> {
        var docPath = "invites"
        return try {
            val uid = requireUserId()
            check(uid == cycleProfile.ownerUid) { "Only the cycle owner can generate an invite code." }
            val code = randomInviteCode()
            val inviteRef = db.collection("invites").document(code)
            val cycleRef = db.collection("cycles").document(uid)
            docPath = inviteRef.path

            val batch = db.batch()
            val oldCode = cycleProfile.activeInviteCode
            if (!oldCode.isNullOrBlank()) {
                val oldInviteSnap = db.collection("invites").document(oldCode).get().await()
                if (oldInviteSnap.exists() && oldInviteSnap.getBoolean("active") == true) {
                    batch.update(
                        oldInviteSnap.reference,
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.set(
                inviteRef,
                mapOf(
                    "ownerUid" to uid,
                    "ownerName" to sanitizeName(cycleProfile.ownerName),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                cycleRef,
                mapOf(
                    "activeInviteCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimPartnerInvite(partnerName: String, rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase(Locale.US)
        var docPath = "invites/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
                "Invite codes are 6–12 letters or numbers."
            }
            val inviteRef = db.collection("invites").document(code)
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code not found. Please check the code and try again."))
            }
            val isActive = inviteSnap.getBoolean("active") ?: false
            val ownerUid = inviteSnap.getString("ownerUid") ?: ""
            val ownerName = inviteSnap.getString("ownerName") ?: "Partner"
            if (!isActive || ownerUid.isBlank()) {
                return Result.failure(IllegalStateException("This invite code has already been used or expired."))
            }
            if (ownerUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot join your own cycle as a partner."))
            }

            val cycleRef = db.collection("cycles").document(ownerUid)
            val userRef = db.collection("users").document(uid)
            docPath = cycleRef.path

            val batch = db.batch()
            batch.update(
                inviteRef,
                mapOf(
                    "active" to false,
                    "claimedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                cycleRef,
                mapOf(
                    "partnerUid" to uid,
                    "partnerName" to sanitizeName(partnerName),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "role" to UserRole.PARTNER.name,
                    "linkedOwnerUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(ownerName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokePartner(cycleProfile: CycleProfile): Result<Unit> {
        var docPath = "cycles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            check(uid == cycleProfile.ownerUid) { "Only the cycle owner can revoke partner access." }
            val cycleRef = db.collection("cycles").document(uid)
            docPath = cycleRef.path

            val sharedDocs = cycleRef.collection("shared_logs").get().await().documents
            val batch = db.batch()
            batch.update(
                cycleRef,
                mapOf(
                    "partnerUid" to FieldValue.delete(),
                    "partnerName" to FieldValue.delete(),
                    "activeInviteCode" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val oldCode = cycleProfile.activeInviteCode
            if (!oldCode.isNullOrBlank()) {
                val oldInviteSnap = db.collection("invites").document(oldCode).get().await()
                if (oldInviteSnap.exists() && oldInviteSnap.getBoolean("active") == true) {
                    batch.update(
                        oldInviteSnap.reference,
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            for (doc in sharedDocs.take(400)) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "allowedUids" to listOf(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSharedLogsAllowedUids(cycleProfile: CycleProfile): Result<Unit> {
        var docPath = "cycles/${cycleProfile.ownerUid}/shared_logs"
        return try {
            val uid = requireUserId()
            if (uid != cycleProfile.ownerUid) return Result.success(Unit)
            val targetAllowed = buildAllowedUids(uid, cycleProfile.partnerUid)
            val sharedDocs = db.collection("cycles").document(uid)
                .collection("shared_logs")
                .get().await().documents

            val outOfSync = sharedDocs.filter { doc ->
                val current = (doc.get("allowedUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                current.toSet() != targetAllowed.toSet()
            }
            if (outOfSync.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            for (doc in outOfSync.take(450)) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "allowedUids" to targetAllowed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveDailyLog(
        cycleProfile: CycleProfile,
        dateKey: String,
        periodFlow: PeriodFlow,
        symptoms: List<SymptomType>,
        mood: MoodType,
        energyLevel: Int,
        painLevel: Int,
        privateNote: String,
        partnerNote: String,
        markAsCycleStart: Boolean = false
    ): Result<Unit> {
        var docPath = "cycles/${auth.currentUser?.uid ?: "unauthenticated"}/logs/$dateKey"
        return try {
            val uid = requireUserId()
            check(uid == cycleProfile.ownerUid) { "Only the cycle owner can write logs." }
            require(CycleDateUtil.parseKey(dateKey) != null) { "Invalid date key: $dateKey" }

            val cycleRef = db.collection("cycles").document(uid)
            val logRef = cycleRef.collection("logs").document(dateKey)
            val sharedRef = cycleRef.collection("shared_logs").document(dateKey)
            docPath = logRef.path

            val logExists = logRef.get().await().exists()
            val sharedExists = sharedRef.get().await().exists()

            val safeEnergy = energyLevel.coerceIn(1, 5).toLong()
            val safePain = painLevel.coerceIn(0, 5).toLong()
            val symptomCodes = symptoms.distinct().take(15).map { it.name }
            val trimmedPrivate = privateNote.trim().take(500)
            val trimmedPartner = partnerNote.trim().take(300)

            val batch = db.batch()

            if (logExists) {
                val logUpdates = mutableMapOf<String, Any>(
                    "periodFlow" to periodFlow.name,
                    "symptoms" to symptomCodes,
                    "mood" to mood.name,
                    "energyLevel" to safeEnergy,
                    "painLevel" to safePain,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                logUpdates["privateNote"] = if (trimmedPrivate.isNotEmpty()) trimmedPrivate else FieldValue.delete()
                logUpdates["partnerNote"] = if (trimmedPartner.isNotEmpty()) trimmedPartner else FieldValue.delete()
                batch.update(logRef, logUpdates)
            } else {
                val logCreate = buildMap<String, Any> {
                    put("ownerUid", uid)
                    put("dateKey", dateKey)
                    put("periodFlow", periodFlow.name)
                    put("symptoms", symptomCodes)
                    put("mood", mood.name)
                    put("energyLevel", safeEnergy)
                    put("painLevel", safePain)
                    if (trimmedPrivate.isNotEmpty()) put("privateNote", trimmedPrivate)
                    if (trimmedPartner.isNotEmpty()) put("partnerNote", trimmedPartner)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(logRef, logCreate)
            }

            val allowedUids = buildAllowedUids(uid, cycleProfile.partnerUid)
            val sharedPayload = buildSharedLogMap(
                ownerUid = uid,
                dateKey = dateKey,
                allowedUids = allowedUids,
                periodFlow = periodFlow,
                symptoms = symptomCodes,
                mood = mood,
                energyLevel = safeEnergy,
                painLevel = safePain,
                partnerNote = trimmedPartner.takeIf { it.isNotEmpty() },
                profile = cycleProfile,
                isUpdate = sharedExists
            )
            if (sharedExists) {
                batch.update(sharedRef, sharedPayload)
            } else {
                batch.set(sharedRef, sharedPayload)
            }

            if (markAsCycleStart) {
                batch.update(
                    cycleRef,
                    mapOf(
                        "lastPeriodStart" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyLog(ownerUid: String, dateKey: String): Result<Unit> {
        var docPath = "cycles/$ownerUid/logs/$dateKey"
        return try {
            val uid = requireUserId()
            check(uid == ownerUid) { "Only the cycle owner can delete logs." }
            val cycleRef = db.collection("cycles").document(uid)
            val logRef = cycleRef.collection("logs").document(dateKey)
            val sharedRef = cycleRef.collection("shared_logs").document(dateKey)
            docPath = logRef.path

            val batch = db.batch()
            batch.delete(logRef)
            batch.delete(sharedRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildAllowedUids(ownerUid: String, partnerUid: String?): List<String> {
        return if (!partnerUid.isNullOrBlank() && partnerUid != ownerUid) {
            listOf(ownerUid, partnerUid)
        } else {
            listOf(ownerUid)
        }
    }

    private fun buildSharedLogMap(
        ownerUid: String,
        dateKey: String,
        allowedUids: List<String>,
        periodFlow: PeriodFlow,
        symptoms: List<String>,
        mood: MoodType,
        energyLevel: Long,
        painLevel: Long,
        partnerNote: String?,
        profile: CycleProfile,
        isUpdate: Boolean
    ): Map<String, Any> {
        val visibleFlow = if (profile.sharePredictions) periodFlow.name else "HIDDEN"
        val visibleSymptoms = if (profile.shareSymptoms) symptoms.take(15) else emptyList()
        val visibleMood = if (profile.shareMoods) mood.name else "HIDDEN"
        val visibleEnergy = if (profile.shareMoods) energyLevel.coerceIn(1L, 5L) else 0L
        val visiblePain = if (profile.shareSymptoms) painLevel.coerceIn(0L, 5L) else 0L
        val visibleNote = if (profile.shareNotes && !partnerNote.isNullOrBlank()) {
            partnerNote.trim().take(300)
        } else null

        return if (isUpdate) {
            mutableMapOf<String, Any>(
                "allowedUids" to allowedUids,
                "periodFlow" to visibleFlow,
                "symptoms" to visibleSymptoms,
                "mood" to visibleMood,
                "energyLevel" to visibleEnergy,
                "painLevel" to visiblePain,
                "updatedAt" to FieldValue.serverTimestamp()
            ).apply {
                this["partnerNote"] = visibleNote ?: FieldValue.delete()
            }
        } else {
            buildMap {
                put("ownerUid", ownerUid)
                put("dateKey", dateKey)
                put("allowedUids", allowedUids)
                put("periodFlow", visibleFlow)
                put("symptoms", visibleSymptoms)
                put("mood", visibleMood)
                put("energyLevel", visibleEnergy)
                put("painLevel", visiblePain)
                if (visibleNote != null) put("partnerNote", visibleNote)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
        }
    }

    private fun sanitizeName(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) "CycleSync User" else trimmed.take(80)
    }

    private fun randomInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(8) {
            repeat(8) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }
}
