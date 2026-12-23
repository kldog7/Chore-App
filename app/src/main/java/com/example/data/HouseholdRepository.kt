package com.example.data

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class HouseholdRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun householdDoc(householdId: String) = db.collection("households").document(householdId)
    private fun settingsDoc(householdId: String) =
        householdDoc(householdId).collection("settings").document(ChoreRepository.SETTINGS_DOC_ID)
    private fun joinCodeDoc(code: String) = db.collection("join_codes").document(code)
    private fun emailInviteDoc(email: String) = db.collection("email_invites").document(email)

    fun observeUserProfile(userId: String): Flow<UserProfileRecord?> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserProfileRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$userId")
                }
                throw error
            }

    fun observeHousehold(householdId: String): Flow<HouseholdRecord?> =
        householdDoc(householdId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        HouseholdRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "households/$householdId")
                }
                throw error
            }

    suspend fun fetchPendingEmailInvite(rawEmail: String?): Result<EmailInviteRecord?> {
        val normalized = rawEmail?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty() || !emailRegex.matches(normalized) || normalized.length > 120) {
            return Result.success(null)
        }
        val path = "email_invites/$normalized"
        return try {
            requireUserId()
            val snap = emailInviteDoc(normalized).get().await()
            if (!snap.exists()) return Result.success(null)
            val record = snap.toObject(
                EmailInviteRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.success(null)
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Automatically migrates pre-existing single-user data under /users/{uid}/... into a new
     * shared household so existing chores, settings, and week history are preserved seamlessly.
     */
    suspend fun checkAndMigrateLegacyData(
        userId: String,
        rawEmail: String?
    ): Result<UserProfileRecord?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val existingProfile = userDoc(uid).get().await()
            if (existingProfile.exists()) {
                return Result.success(
                    existingProfile.toObject(
                        UserProfileRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
            }

            val legacySettingsSnap = userDoc(uid).collection("settings")
                .document(ChoreRepository.SETTINGS_DOC_ID).get().await()
            val legacyChoresSnap = userDoc(uid).collection("chores").get().await()
            val legacySummariesSnap = userDoc(uid).collection("week_summaries").get().await()

            val hasLegacyData = legacySettingsSnap.exists() ||
                !legacyChoresSnap.isEmpty ||
                !legacySummariesSnap.isEmpty
            if (!hasLegacyData) {
                return Result.success(null)
            }

            val email = rawEmail?.trim()?.lowercase().orEmpty().take(120)
            val hhRef = db.collection("households").document()
            val hhId = hhRef.id
            val joinCode = JoinCodeHelper.generate()

            val oldSettings = legacySettingsSnap.data ?: emptyMap<String, Any>()
            val partnerA = (oldSettings["partnerAName"] as? String)?.trim()?.ifBlank { "Partner 1" }?.take(30) ?: "Partner 1"
            val partnerB = (oldSettings["partnerBName"] as? String)?.trim()?.ifBlank { "Partner 2" }?.take(30) ?: "Partner 2"
            val activePartner = PartnerId.fromKey(oldSettings["activePartnerId"] as? String).key
            val themeMode = ThemeMode.fromKey(oldSettings["themeMode"] as? String).key
            val resetDay = (oldSettings["resetDayOfWeek"] as? Number)?.toInt()?.coerceIn(1, 7) ?: Calendar.SUNDAY
            val resetHour = (oldSettings["resetHour"] as? Number)?.toInt()?.coerceIn(0, 23) ?: 20
            val resetMinute = (oldSettings["resetMinute"] as? Number)?.toInt()?.coerceIn(0, 59) ?: 0
            val weeklyReward = (oldSettings["weeklyReward"] as? String)?.take(120) ?: "Winner picks Friday takeaway"
            val weekStart = (oldSettings["currentWeekStartMillis"] as? Number)?.toLong()?.coerceAtLeast(1L)
                ?: WeekScheduleHelper.computeMostRecentResetMillis(System.currentTimeMillis(), resetDay, resetHour, resetMinute)
            val weekNum = (oldSettings["currentWeekNumber"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1

            val setupBatch = db.batch()
            setupBatch.set(
                hhRef,
                mapOf(
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberEmails" to if (email.isNotEmpty()) listOf(email) else emptyList<String>(),
                    "invitedEmail" to "",
                    "joinCode" to joinCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            setupBatch.set(
                joinCodeDoc(joinCode),
                mapOf(
                    "householdId" to hhId,
                    "ownerUid" to uid,
                    "partnerAName" to partnerA,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            setupBatch.set(
                settingsDoc(hhId),
                mapOf(
                    "householdId" to hhId,
                    "partnerAName" to partnerA,
                    "partnerBName" to partnerB,
                    "activePartnerId" to activePartner,
                    "themeMode" to themeMode,
                    "resetDayOfWeek" to resetDay,
                    "resetHour" to resetHour,
                    "resetMinute" to resetMinute,
                    "weeklyReward" to weeklyReward,
                    "currentWeekStartMillis" to weekStart,
                    "currentWeekNumber" to weekNum,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            setupBatch.set(
                userDoc(uid),
                mapOf(
                    "userId" to uid,
                    "email" to email,
                    "householdId" to hhId,
                    "partnerSlot" to PartnerId.A.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            setupBatch.commit().await()

            // Migrate legacy chores and summaries in chunks of <= 400 writes
            val ops = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
            for (doc in legacyChoresSnap.documents) {
                val d = doc.data ?: continue
                ops.add(
                    householdDoc(hhId).collection("chores").document(doc.id) to mapOf(
                        "householdId" to hhId,
                        "userId" to uid,
                        "weekId" to ((d["weekId"] as? String) ?: "").take(128),
                        "partnerId" to PartnerId.fromKey(d["partnerId"] as? String).key,
                        "title" to ((d["title"] as? String)?.trim()?.ifBlank { "Chore" } ?: "Chore").take(100),
                        "rawInput" to ((d["rawInput"] as? String) ?: "").take(400),
                        "category" to ChoreCategory.fromKey(d["category"] as? String).key,
                        "durationMinutes" to ((d["durationMinutes"] as? Number)?.toInt() ?: 15).coerceIn(1, 480),
                        "effortScore" to ((d["effortScore"] as? Number)?.toInt() ?: 25).coerceIn(1, 100),
                        "aiReasoning" to ((d["aiReasoning"] as? String) ?: "").take(300),
                        "completedAtMillis" to ((d["completedAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()).coerceAtLeast(1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            for (doc in legacySummariesSnap.documents) {
                val d = doc.data ?: continue
                val rawBreakdowns = (d["categoryBreakdowns"] as? List<*>)
                    ?.filterIsInstance<Map<*, *>>()
                    ?.map { entry ->
                        entry.entries.mapNotNull { (k, v) ->
                            val key = k as? String ?: return@mapNotNull null
                            val value = v ?: return@mapNotNull null
                            key to value
                        }.toMap()
                    }
                    ?.take(7)
                    ?: emptyList()
                val summaryMap = mapOf<String, Any?>(
                    "householdId" to hhId,
                    "userId" to uid,
                    "weekNumber" to ((d["weekNumber"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
                    "startMillis" to ((d["startMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()).coerceAtLeast(1L),
                    "endMillis" to ((d["endMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()).coerceAtLeast(1L),
                    "partnerAName" to ((d["partnerAName"] as? String)?.trim()?.ifBlank { partnerA } ?: partnerA).take(30),
                    "partnerBName" to ((d["partnerBName"] as? String)?.trim()?.ifBlank { partnerB } ?: partnerB).take(30),
                    "partnerAScore" to ((d["partnerAScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    "partnerBScore" to ((d["partnerBScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    "winnerId" to when (d["winnerId"] as? String) {
                        "A" -> "A"
                        "B" -> "B"
                        else -> "TIE"
                    },
                    "rewardText" to ((d["rewardText"] as? String) ?: "").take(120),
                    "totalChores" to ((d["totalChores"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    "totalMinutes" to ((d["totalMinutes"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    "biggestChoreTitle" to (d["biggestChoreTitle"] as? String)?.take(100),
                    "biggestChoreScore" to ((d["biggestChoreScore"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
                    "biggestChorePartnerId" to (d["biggestChorePartnerId"] as? String)?.take(10),
                    "biggestChoreCategory" to (d["biggestChoreCategory"] as? String)?.take(30),
                    "biggestChoreDuration" to ((d["biggestChoreDuration"] as? Number)?.toInt() ?: 0).coerceIn(0, 480),
                    "biggestChoreReasoning" to (d["biggestChoreReasoning"] as? String)?.take(300),
                    "categoryBreakdowns" to rawBreakdowns,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ops.add(householdDoc(hhId).collection("week_summaries").document(doc.id) to summaryMap)
            }

            ops.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
                batch.commit().await()
            }

            Result.success(
                UserProfileRecord(
                    id = uid,
                    userId = uid,
                    email = email,
                    householdId = hhId,
                    partnerSlot = PartnerId.A.key
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createHousehold(
        userId: String,
        rawEmail: String?,
        partnerAName: String,
        partnerBName: String
    ): Result<UserProfileRecord> {
        var path = "households"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val email = rawEmail?.trim()?.lowercase().orEmpty().take(120)
            val cleanA = partnerAName.trim().ifBlank { "Partner 1" }.take(30)
            val cleanB = partnerBName.trim().ifBlank { "Partner 2" }.take(30)

            val hhRef = db.collection("households").document()
            val hhId = hhRef.id
            path = hhRef.path
            val joinCode = JoinCodeHelper.generate()
            val weekStart = WeekScheduleHelper.computeMostRecentResetMillis(
                nowMillis = System.currentTimeMillis(),
                resetDayOfWeek = Calendar.SUNDAY,
                resetHour = 20,
                resetMinute = 0
            )

            val existingProfile = userDoc(uid).get().await()
            val batch = db.batch()
            batch.set(
                hhRef,
                mapOf(
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberEmails" to if (email.isNotEmpty()) listOf(email) else emptyList<String>(),
                    "invitedEmail" to "",
                    "joinCode" to joinCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                joinCodeDoc(joinCode),
                mapOf(
                    "householdId" to hhId,
                    "ownerUid" to uid,
                    "partnerAName" to cleanA,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                settingsDoc(hhId),
                mapOf(
                    "householdId" to hhId,
                    "partnerAName" to cleanA,
                    "partnerBName" to cleanB,
                    "activePartnerId" to PartnerId.A.key,
                    "themeMode" to ThemeMode.SYSTEM.key,
                    "resetDayOfWeek" to Calendar.SUNDAY,
                    "resetHour" to 20,
                    "resetMinute" to 0,
                    "weeklyReward" to "Winner picks Friday takeaway",
                    "currentWeekStartMillis" to weekStart,
                    "currentWeekNumber" to 1,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (existingProfile.exists()) {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "email" to email,
                        "householdId" to hhId,
                        "partnerSlot" to PartnerId.A.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "householdId" to hhId,
                        "partnerSlot" to PartnerId.A.key,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            Result.success(
                UserProfileRecord(
                    id = uid,
                    userId = uid,
                    email = email,
                    householdId = hhId,
                    partnerSlot = PartnerId.A.key
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdByCode(
        userId: String,
        rawEmail: String?,
        rawCode: String
    ): Result<UserProfileRecord> {
        val code = JoinCodeHelper.normalize(rawCode)
        if (!JoinCodeHelper.isValid(code)) {
            return Result.failure(
                IllegalArgumentException("Enter the 8-character household code (letters and numbers).")
            )
        }
        var path = "join_codes/$code"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val email = rawEmail?.trim()?.lowercase().orEmpty().take(120)

            val codeSnap = joinCodeDoc(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("We couldn't find a household with code ${JoinCodeHelper.format(code)}.")
                )
            }
            val codeRecord = codeSnap.toObject(JoinCodeRecord::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid household invite code."))
            val targetHouseholdId = codeRecord.householdId
            if (targetHouseholdId.isBlank()) {
                return Result.failure(IllegalArgumentException("Invalid household invite code."))
            }
            if (codeRecord.ownerUid == uid) {
                return Result.failure(IllegalArgumentException("You're already the owner of this household!"))
            }

            path = "households/$targetHouseholdId"
            val existingProfile = userDoc(uid).get().await()
            val batch = db.batch()
            val hhUpdates = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "lastJoinCode" to code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (email.isNotEmpty()) {
                hhUpdates["memberEmails"] = FieldValue.arrayUnion(email)
            }
            batch.update(householdDoc(targetHouseholdId), hhUpdates)
            if (existingProfile.exists()) {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "email" to email,
                        "householdId" to targetHouseholdId,
                        "partnerSlot" to PartnerId.B.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "householdId" to targetHouseholdId,
                        "partnerSlot" to PartnerId.B.key,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            Result.success(
                UserProfileRecord(
                    id = uid,
                    userId = uid,
                    email = email,
                    householdId = targetHouseholdId,
                    partnerSlot = PartnerId.B.key
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            val msg = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "This household already has 2 partners or the code was replaced. Ask your partner for a new code."
            } else {
                e.localizedMessage ?: "Couldn't join household."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptEmailInvite(
        userId: String,
        rawEmail: String?,
        invite: EmailInviteRecord
    ): Result<UserProfileRecord> {
        val email = rawEmail?.trim()?.lowercase().orEmpty().take(120)
        val path = "households/${invite.householdId}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val existingProfile = userDoc(uid).get().await()

            val batch = db.batch()
            val hhUpdates = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "invitedEmail" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (email.isNotEmpty()) {
                hhUpdates["memberEmails"] = FieldValue.arrayUnion(email)
            }
            batch.update(householdDoc(invite.householdId), hhUpdates)
            if (existingProfile.exists()) {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "email" to email,
                        "householdId" to invite.householdId,
                        "partnerSlot" to PartnerId.B.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "householdId" to invite.householdId,
                        "partnerSlot" to PartnerId.B.key,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (invite.invitedEmail.isNotBlank()) {
                batch.delete(emailInviteDoc(invite.invitedEmail.lowercase()))
            }
            batch.commit().await()

            Result.success(
                UserProfileRecord(
                    id = uid,
                    userId = uid,
                    email = email,
                    householdId = invite.householdId,
                    partnerSlot = PartnerId.B.key
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            val msg = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Couldn't accept this invite — check that your Google email matches or use the 8-character join code."
            } else {
                e.localizedMessage ?: "Couldn't join household."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun invitePartnerByEmail(
        household: HouseholdRecord,
        ownerUid: String,
        partnerAName: String,
        rawEmail: String
    ): Result<String> {
        val email = rawEmail.trim().lowercase()
        if (!emailRegex.matches(email) || email.length > 120) {
            return Result.failure(IllegalArgumentException("Enter a valid Gmail address (e.g. name@gmail.com)."))
        }
        if (household.memberEmails.any { it.equals(email, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("That Gmail address is already in your household."))
        }
        val path = "email_invites/$email"
        return try {
            val uid = requireUserId()
            check(uid == ownerUid && household.ownerUid == uid) { "Only the household owner can invite a partner." }
            val cleanA = partnerAName.trim().ifBlank { "Partner 1" }.take(30)

            val batch = db.batch()
            val prevInvited = household.invitedEmail.trim().lowercase()
            if (prevInvited.isNotEmpty() && prevInvited != email) {
                batch.delete(emailInviteDoc(prevInvited))
            }
            batch.update(
                householdDoc(household.id),
                mapOf(
                    "invitedEmail" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                emailInviteDoc(email),
                mapOf(
                    "householdId" to household.id,
                    "ownerUid" to uid,
                    "invitedEmail" to email,
                    "partnerAName" to cleanA,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelEmailInvite(household: HouseholdRecord): Result<Unit> {
        val prev = household.invitedEmail.trim().lowercase()
        if (prev.isEmpty()) return Result.success(Unit)
        val path = "email_invites/$prev"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                householdDoc(household.id),
                mapOf(
                    "invitedEmail" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(emailInviteDoc(prev))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun regenerateJoinCode(
        household: HouseholdRecord,
        ownerUid: String,
        partnerAName: String
    ): Result<String> {
        val newCode = JoinCodeHelper.generate()
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            check(uid == ownerUid && household.ownerUid == uid) { "Only the owner can replace the join code." }
            val cleanA = partnerAName.trim().ifBlank { "Partner 1" }.take(30)

            val batch = db.batch()
            if (JoinCodeHelper.isValid(household.joinCode)) {
                batch.delete(joinCodeDoc(household.joinCode))
            }
            batch.set(
                joinCodeDoc(newCode),
                mapOf(
                    "householdId" to household.id,
                    "ownerUid" to uid,
                    "partnerAName" to cleanA,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                householdDoc(household.id),
                mapOf(
                    "joinCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncInvitePartnerName(
        household: HouseholdRecord,
        ownerUid: String,
        partnerAName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid != ownerUid || household.ownerUid != uid) return Result.success(Unit)
        val cleanA = partnerAName.trim().ifBlank { "Partner 1" }.take(30)
        return try {
            if (JoinCodeHelper.isValid(household.joinCode)) {
                joinCodeDoc(household.joinCode).update(
                    mapOf(
                        "partnerAName" to cleanA,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val invited = household.invitedEmail.trim().lowercase()
            if (invited.isNotEmpty() && emailRegex.matches(invited)) {
                emailInviteDoc(invited).update(
                    mapOf(
                        "partnerAName" to cleanA,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Non-critical metadata refresh
            Result.success(Unit)
        }
    }

    suspend fun removePartner(
        household: HouseholdRecord,
        ownerEmail: String?
    ): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            check(household.ownerUid == uid) { "Only the household owner can remove a partner." }
            val cleanOwnerEmail = ownerEmail?.trim()?.lowercase().orEmpty()
            householdDoc(household.id).update(
                mapOf(
                    "memberUids" to listOf(uid),
                    "memberEmails" to if (cleanOwnerEmail.isNotEmpty()) listOf(cleanOwnerEmail) else emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveHousehold(
        household: HouseholdRecord,
        userId: String,
        rawEmail: String?
    ): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId && household.ownerUid != uid) { "Use Remove Partner instead of leaving your own household." }
            val email = rawEmail?.trim()?.lowercase().orEmpty()
            val batch = db.batch()
            val hhUpdates = mutableMapOf<String, Any>(
                "memberUids" to listOf(household.ownerUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (email.isNotEmpty()) {
                hhUpdates["memberEmails"] = FieldValue.arrayRemove(email)
            }
            batch.update(householdDoc(household.id), hhUpdates)
            batch.delete(userDoc(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetUserProfileToSetup(userId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId")
            Result.failure(e)
        }
    }
}
