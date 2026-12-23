package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class ChoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun householdDoc(householdId: String) = db.collection("households").document(householdId)
    private fun settingsDoc(householdId: String) = householdDoc(householdId).collection("settings").document(SETTINGS_DOC_ID)
    private fun choresCollection(householdId: String) = householdDoc(householdId).collection("chores")
    private fun weekSummariesCollection(householdId: String) = householdDoc(householdId).collection("week_summaries")

    fun observeSettings(householdId: String): Flow<AppSettingsRecord> =
        settingsDoc(householdId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        AppSettingsRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AppSettingsRecord(householdId = householdId)
                } else {
                    AppSettingsRecord(householdId = householdId)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(
                        firestoreError ?: error,
                        OperationType.GET,
                        "households/$householdId/settings/$SETTINGS_DOC_ID"
                    )
                }
                throw error
            }

    fun observeAllChores(householdId: String): Flow<List<ChoreRecord>> =
        choresCollection(householdId)
            .orderBy("completedAtMillis", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChoreRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(
                        firestoreError ?: error,
                        OperationType.LIST,
                        "households/$householdId/chores"
                    )
                }
                throw error
            }

    fun observeWeekSummaries(householdId: String): Flow<List<WeekSummaryRecord>> =
        weekSummariesCollection(householdId)
            .orderBy("endMillis", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WeekSummaryRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(
                        firestoreError ?: error,
                        OperationType.LIST,
                        "households/$householdId/week_summaries"
                    )
                }
                throw error
            }

    suspend fun ensureSettingsInitialized(householdId: String): Result<AppSettingsRecord> {
        val path = "households/$householdId/settings/$SETTINGS_DOC_ID"
        return try {
            requireUserId()
            val ref = settingsDoc(householdId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val record = snap.toObject(
                    AppSettingsRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AppSettingsRecord(householdId = householdId)
                return Result.success(record)
            }
            val defaults = AppSettingsRecord(
                householdId = householdId,
                currentWeekStartMillis = WeekScheduleHelper.computeMostRecentResetMillis(
                    nowMillis = System.currentTimeMillis(),
                    resetDayOfWeek = Calendar.SUNDAY,
                    resetHour = 20,
                    resetMinute = 0
                )
            )
            val payload = mapOf(
                "householdId" to householdId,
                "partnerAName" to defaults.partnerAName,
                "partnerBName" to defaults.partnerBName,
                "activePartnerId" to defaults.activePartnerId,
                "themeMode" to defaults.themeMode,
                "resetDayOfWeek" to defaults.resetDayOfWeek,
                "resetHour" to defaults.resetHour,
                "resetMinute" to defaults.resetMinute,
                "weeklyReward" to defaults.weeklyReward,
                "currentWeekStartMillis" to defaults.currentWeekStartMillis,
                "currentWeekNumber" to defaults.currentWeekNumber,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(defaults)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettingsFields(householdId: String, updates: Map<String, Any>): Result<Unit> {
        val path = "households/$householdId/settings/$SETTINGS_DOC_ID"
        return try {
            requireUserId()
            val ref = settingsDoc(householdId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ensureSettingsInitialized(householdId).getOrThrow()
            }
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addChore(householdId: String, chore: ChoreRecord): Result<String> {
        var path = "households/$householdId/chores"
        return try {
            val uid = requireUserId()
            val ref = if (chore.id.isNotBlank()) {
                choresCollection(householdId).document(chore.id)
            } else {
                choresCollection(householdId).document()
            }
            path = ref.path
            val safeTitle = chore.title.trim().ifBlank { "Chore" }.take(100)
            val payload = mapOf(
                "householdId" to householdId,
                "userId" to uid,
                "weekId" to chore.weekId.take(128),
                "partnerId" to PartnerId.fromKey(chore.partnerId).key,
                "title" to safeTitle,
                "rawInput" to chore.rawInput.trim().take(400),
                "category" to ChoreCategory.fromKey(chore.category).key,
                "durationMinutes" to chore.durationMinutes.coerceIn(1, 480),
                "effortScore" to chore.effortScore.coerceIn(1, 100),
                "aiReasoning" to chore.aiReasoning.trim().take(300),
                "completedAtMillis" to chore.completedAtMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChore(householdId: String, chore: ChoreRecord): Result<Unit> {
        val path = "households/$householdId/chores/${chore.id}"
        return try {
            requireUserId()
            require(chore.id.isNotBlank()) { "Chore ID must not be blank for update." }
            val safeTitle = chore.title.trim().ifBlank { "Chore" }.take(100)
            choresCollection(householdId).document(chore.id).update(
                mapOf(
                    "partnerId" to PartnerId.fromKey(chore.partnerId).key,
                    "title" to safeTitle,
                    "category" to ChoreCategory.fromKey(chore.category).key,
                    "durationMinutes" to chore.durationMinutes.coerceIn(1, 480),
                    "effortScore" to chore.effortScore.coerceIn(1, 100),
                    "aiReasoning" to chore.aiReasoning.trim().take(300),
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

    suspend fun deleteChore(householdId: String, choreId: String): Result<Unit> {
        val path = "households/$householdId/chores/$choreId"
        return try {
            requireUserId()
            require(choreId.isNotBlank()) { "Chore ID must not be blank for delete." }
            choresCollection(householdId).document(choreId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun checkAndPerformAutoReset(
        householdId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<WeekCelebrationData?> {
        return try {
            val settings = ensureSettingsInitialized(householdId).getOrThrow()
            val expectedWeekEnd = WeekScheduleHelper.computeNextResetMillis(
                nowMillis = settings.currentWeekStartMillis,
                resetDayOfWeek = settings.resetDayOfWeek,
                resetHour = settings.resetHour,
                resetMinute = settings.resetMinute
            )
            if (nowMillis < expectedWeekEnd) {
                return Result.success(null)
            }

            val activeSnap = choresCollection(householdId)
                .whereEqualTo("weekId", "")
                .get()
                .await()
            val active = activeSnap.toObjects(
                ChoreRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (active.isEmpty()) {
                val newStart = WeekScheduleHelper.computeMostRecentResetMillis(
                    nowMillis = nowMillis,
                    resetDayOfWeek = settings.resetDayOfWeek,
                    resetHour = settings.resetHour,
                    resetMinute = settings.resetMinute
                )
                updateSettingsFields(householdId, mapOf("currentWeekStartMillis" to newStart)).getOrThrow()
                return Result.success(null)
            }

            val celebration = archiveCurrentWeek(
                householdId = householdId,
                settings = settings,
                activeChores = active,
                nowMillis = nowMillis,
                isAutomatic = true
            ).getOrThrow()
            Result.success(celebration)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "households/$householdId/week_summaries")
            Result.failure(e)
        }
    }

    suspend fun archiveCurrentWeek(
        householdId: String,
        settings: AppSettingsRecord,
        activeChores: List<ChoreRecord>,
        nowMillis: Long = System.currentTimeMillis(),
        isAutomatic: Boolean = false
    ): Result<WeekCelebrationData> {
        val path = "households/$householdId/week_summaries"
        return try {
            val uid = requireUserId()

            val snapshot = computeWeeklySnapshot(activeChores)
            val winnerId = when {
                snapshot.partnerAScore > snapshot.partnerBScore -> PartnerId.A.key
                snapshot.partnerBScore > snapshot.partnerAScore -> PartnerId.B.key
                else -> "TIE"
            }
            val biggest = snapshot.biggestChore
            val rewardText = settings.weeklyReward.trim().ifBlank { "Bragging rights for the week" }.take(120)
            val breakdownMaps = encodeCategoryBreakdowns(snapshot.categoryBreakdowns)

            val summaryRef = weekSummariesCollection(householdId).document()
            val summaryPayload = mapOf<String, Any?>(
                "householdId" to householdId,
                "userId" to uid,
                "weekNumber" to settings.currentWeekNumber.coerceAtLeast(1),
                "startMillis" to settings.currentWeekStartMillis.coerceAtLeast(1L),
                "endMillis" to nowMillis.coerceAtLeast(1L),
                "partnerAName" to settings.partnerAName.trim().ifBlank { "Alex" }.take(30),
                "partnerBName" to settings.partnerBName.trim().ifBlank { "Sam" }.take(30),
                "partnerAScore" to snapshot.partnerAScore.coerceAtLeast(0),
                "partnerBScore" to snapshot.partnerBScore.coerceAtLeast(0),
                "winnerId" to winnerId,
                "rewardText" to rewardText,
                "totalChores" to snapshot.choreCount.coerceAtLeast(0),
                "totalMinutes" to snapshot.totalMinutes.coerceAtLeast(0),
                "biggestChoreTitle" to biggest?.title?.take(100),
                "biggestChoreScore" to (biggest?.effortScore ?: 0).coerceIn(0, 100),
                "biggestChorePartnerId" to biggest?.partnerId?.take(10),
                "biggestChoreCategory" to biggest?.category?.take(30),
                "biggestChoreDuration" to (biggest?.durationMinutes ?: 0).coerceIn(0, 480),
                "biggestChoreReasoning" to biggest?.aiReasoning?.take(300),
                "categoryBreakdowns" to breakdownMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val newWeekStart = if (isAutomatic) {
                WeekScheduleHelper.computeMostRecentResetMillis(
                    nowMillis = nowMillis,
                    resetDayOfWeek = settings.resetDayOfWeek,
                    resetHour = settings.resetHour,
                    resetMinute = settings.resetMinute
                )
            } else {
                nowMillis
            }

            ensureSettingsInitialized(householdId).getOrThrow()

            val batch = db.batch()
            batch.set(summaryRef, summaryPayload)
            activeChores.forEach { chore ->
                if (chore.id.isNotBlank()) {
                    batch.update(
                        choresCollection(householdId).document(chore.id),
                        mapOf(
                            "weekId" to summaryRef.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.update(
                settingsDoc(householdId),
                mapOf(
                    "currentWeekStartMillis" to newWeekStart,
                    "currentWeekNumber" to (settings.currentWeekNumber + 1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val record = WeekSummaryRecord(
                id = summaryRef.id,
                householdId = householdId,
                userId = uid,
                weekNumber = settings.currentWeekNumber,
                startMillis = settings.currentWeekStartMillis,
                endMillis = nowMillis,
                partnerAName = settings.partnerAName,
                partnerBName = settings.partnerBName,
                partnerAScore = snapshot.partnerAScore,
                partnerBScore = snapshot.partnerBScore,
                winnerId = winnerId,
                rewardText = rewardText,
                totalChores = snapshot.choreCount,
                totalMinutes = snapshot.totalMinutes,
                biggestChoreTitle = biggest?.title,
                biggestChoreScore = biggest?.effortScore ?: 0,
                biggestChorePartnerId = biggest?.partnerId,
                biggestChoreCategory = biggest?.category,
                biggestChoreDuration = biggest?.durationMinutes ?: 0,
                biggestChoreReasoning = biggest?.aiReasoning,
                categoryBreakdowns = breakdownMaps
            )

            Result.success(
                WeekCelebrationData(
                    summary = record,
                    categoryBreakdowns = snapshot.categoryBreakdowns,
                    isLiveArchive = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val SETTINGS_DOC_ID = "preferences"

        fun computeWeeklySnapshot(chores: List<ChoreRecord>): WeeklySnapshot {
            var aScore = 0
            var bScore = 0
            var totalMin = 0
            val catMap = linkedMapOf<ChoreCategory, Pair<Int, Int>>()

            for (chore in chores) {
                totalMin += chore.durationMinutes
                val category = ChoreCategory.fromKey(chore.category)
                val existing = catMap[category] ?: (0 to 0)
                if (chore.partnerId == PartnerId.B.key) {
                    bScore += chore.effortScore
                    catMap[category] = existing.first to (existing.second + chore.effortScore)
                } else {
                    aScore += chore.effortScore
                    catMap[category] = (existing.first + chore.effortScore) to existing.second
                }
            }

            val total = aScore + bScore
            val aPct = if (total == 0) 50 else ((aScore * 100f) / total).toInt().coerceIn(0, 100)
            val bPct = if (total == 0) 50 else (100 - aPct).coerceIn(0, 100)
            val biggest = chores.maxWithOrNull(
                compareBy<ChoreRecord> { it.effortScore }.thenBy { it.durationMinutes }
            )
            val breakdowns = catMap.map { (cat, pair) ->
                CategoryBreakdown(cat, pair.first, pair.second)
            }.sortedByDescending { it.total }

            return WeeklySnapshot(
                partnerAScore = aScore,
                partnerBScore = bScore,
                totalPoints = total,
                partnerAPercent = aPct,
                partnerBPercent = bPct,
                choreCount = chores.size,
                totalMinutes = totalMin,
                biggestChore = biggest,
                categoryBreakdowns = breakdowns
            )
        }

        fun groupChoresByDay(chores: List<ChoreRecord>): List<DayGroup> {
            val grouped = linkedMapOf<String, MutableList<ChoreRecord>>()
            for (chore in chores.sortedByDescending { it.completedAtMillis }) {
                val key = WeekScheduleHelper.dayBucketKey(chore.completedAtMillis)
                grouped.getOrPut(key) { mutableListOf() }.add(chore)
            }
            return grouped.map { (key, list) ->
                DayGroup(
                    dayKey = key,
                    headerLabel = WeekScheduleHelper.dayHeaderLabel(list.first().completedAtMillis),
                    totalPoints = list.sumOf { it.effortScore },
                    chores = list
                )
            }
        }

        fun computeAllTimeStats(
            summaries: List<WeekSummaryRecord>,
            allChores: List<ChoreRecord>,
            partnerAName: String,
            partnerBName: String
        ): AllTimeStats {
            var aWins = 0
            var bWins = 0
            var ties = 0
            for (w in summaries) {
                when (w.winnerId) {
                    PartnerId.A.key -> aWins++
                    PartnerId.B.key -> bWins++
                    else -> ties++
                }
            }

            val orderedRecent = summaries.sortedByDescending { it.endMillis }
            var streakWinnerId: String? = null
            var streakCount = 0
            for (w in orderedRecent) {
                if (w.winnerId == "TIE") break
                if (streakWinnerId == null) {
                    streakWinnerId = w.winnerId
                    streakCount = 1
                } else if (w.winnerId == streakWinnerId) {
                    streakCount++
                } else {
                    break
                }
            }
            val streakLabel = when (streakWinnerId) {
                PartnerId.A.key -> partnerAName
                PartnerId.B.key -> partnerBName
                else -> null
            }

            val snapshot = computeWeeklySnapshot(allChores)

            return AllTimeStats(
                partnerAWins = aWins,
                partnerBWins = bWins,
                ties = ties,
                totalWeeks = summaries.size,
                partnerALifetimePoints = snapshot.partnerAScore,
                partnerBLifetimePoints = snapshot.partnerBScore,
                totalChoresLogged = snapshot.choreCount,
                categoryBreakdowns = snapshot.categoryBreakdowns,
                currentStreakWinner = streakLabel,
                currentStreakCount = streakCount
            )
        }

        fun encodeCategoryBreakdowns(list: List<CategoryBreakdown>): List<Map<String, Any>> =
            list.take(7).map { item ->
                mapOf(
                    "category" to item.category.key,
                    "partnerAPoints" to item.partnerAPoints,
                    "partnerBPoints" to item.partnerBPoints
                )
            }

        fun decodeCategoryBreakdowns(maps: List<Map<String, Any>>): List<CategoryBreakdown> =
            maps.mapNotNull { m ->
                val catKey = m["category"] as? String ?: return@mapNotNull null
                val aPts = (m["partnerAPoints"] as? Number)?.toInt() ?: 0
                val bPts = (m["partnerBPoints"] as? Number)?.toInt() ?: 0
                CategoryBreakdown(
                    category = ChoreCategory.fromKey(catKey),
                    partnerAPoints = aPts,
                    partnerBPoints = bPts
                )
            }.sortedByDescending { it.total }
    }
}
