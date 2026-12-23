package com.example

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiChoreParseResult
import com.example.data.AiChoreScorer
import com.example.data.AllTimeStats
import com.example.data.AppSettingsRecord
import com.example.data.ChoreCategory
import com.example.data.ChoreRecord
import com.example.data.ChoreRepository
import com.example.data.DayGroup
import com.example.data.HouseholdRecord
import com.example.data.HouseholdRepository
import com.example.data.JoinCodeHelper
import com.example.data.PartnerId
import com.example.data.ThemeMode
import com.example.data.WeekCelebrationData
import com.example.data.WeekScheduleHelper
import com.example.data.WeekSummaryRecord
import com.example.data.WeeklySnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "MainViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

enum class AppTab(val label: String) {
    BOARD("Board"),
    HISTORY("History"),
    SETTINGS("Settings")
}

sealed interface AiScoringState {
    data object Idle : AiScoringState
    data class Scoring(val query: String) : AiScoringState
    data class Error(val message: String, val query: String) : AiScoringState
}

sealed interface PendingSheetState {
    data object None : PendingSheetState
    data class ConfirmNew(val parsed: AiChoreParseResult) : PendingSheetState
    data class EditExisting(val chore: ChoreRecord) : PendingSheetState
}

data class ChoreDuelUiState(
    val settings: AppSettingsRecord = AppSettingsRecord(),
    val household: HouseholdRecord? = null,
    val activeChores: List<ChoreRecord> = emptyList(),
    val dayGroups: List<DayGroup> = emptyList(),
    val currentWeekSnapshot: WeeklySnapshot = WeeklySnapshot(0, 0, 0, 50, 50, 0, 0, null, emptyList()),
    val weekSummaries: List<WeekSummaryRecord> = emptyList(),
    val allTimeStats: AllTimeStats = AllTimeStats(0, 0, 0, 0, 0, 0, 0, emptyList(), null, 0),
    val nextResetMillis: Long = WeekScheduleHelper.computeNextResetMillis(
        nowMillis = System.currentTimeMillis(),
        resetDayOfWeek = Calendar.SUNDAY,
        resetHour = 20,
        resetMinute = 0
    ),
    val isLoading: Boolean = false,
    val syncError: String? = null,
    val accessRevoked: Boolean = false
)

sealed interface UiMessage {
    data class Info(val text: String) : UiMessage
    data class UndoDelete(val chore: ChoreRecord, val text: String) : UiMessage
}

class MainViewModel(
    private val repository: ChoreRepository,
    private val householdRepository: HouseholdRepository,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val householdId: String,
    defaultPartnerSlot: PartnerId
) : ViewModel() {

    private val aiScorer = AiChoreScorer()

    // Per-device active logger toggle so two phones don't flip each other's selection
    private val _localActivePartner = MutableStateFlow(defaultPartnerSlot)

    val uiState: StateFlow<ChoreDuelUiState> = combine(
        repository.observeSettings(householdId),
        householdRepository.observeHousehold(householdId),
        repository.observeAllChores(householdId),
        repository.observeWeekSummaries(householdId),
        _localActivePartner
    ) { settings, household, allChores, summaries, localPartner ->
        val activeChores = allChores.filter { it.weekId.isEmpty() }
        val snapshot = ChoreRepository.computeWeeklySnapshot(activeChores)
        val grouped = ChoreRepository.groupChoresByDay(activeChores)
        val allTime = ChoreRepository.computeAllTimeStats(
            summaries = summaries,
            allChores = allChores,
            partnerAName = settings.partnerAName,
            partnerBName = settings.partnerBName
        )
        val nextReset = WeekScheduleHelper.computeNextResetMillis(
            nowMillis = System.currentTimeMillis(),
            resetDayOfWeek = settings.resetDayOfWeek,
            resetHour = settings.resetHour,
            resetMinute = settings.resetMinute
        )
        ChoreDuelUiState(
            settings = settings.copy(activePartnerId = localPartner.key),
            household = household,
            activeChores = activeChores,
            dayGroups = grouped,
            currentWeekSnapshot = snapshot,
            weekSummaries = summaries,
            allTimeStats = allTime,
            nextResetMillis = nextReset,
            isLoading = false,
            syncError = null,
            accessRevoked = false
        )
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        val revoked = firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        Log.w(TAG, "Error observing ChoreDuel household Firestore streams", rootError)
        emit(
            ChoreDuelUiState(
                isLoading = false,
                syncError = if (revoked) {
                    "You no longer have access to this household."
                } else {
                    rootError.localizedMessage ?: "Failed to sync with Cloud Firestore."
                },
                accessRevoked = revoked
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ChoreDuelUiState(isLoading = true)
    )

    private val _quickInput = MutableStateFlow("")
    val quickInput: StateFlow<String> = _quickInput.asStateFlow()

    private val _aiState = MutableStateFlow<AiScoringState>(AiScoringState.Idle)
    val aiState: StateFlow<AiScoringState> = _aiState.asStateFlow()

    private val _sheetState = MutableStateFlow<PendingSheetState>(PendingSheetState.None)
    val sheetState: StateFlow<PendingSheetState> = _sheetState.asStateFlow()

    private val _isSavingChore = MutableStateFlow(false)
    val isSavingChore: StateFlow<Boolean> = _isSavingChore.asStateFlow()

    private val _saveChoreError = MutableStateFlow<String?>(null)
    val saveChoreError: StateFlow<String?> = _saveChoreError.asStateFlow()

    private val _celebrationData = MutableStateFlow<WeekCelebrationData?>(null)
    val celebrationData: StateFlow<WeekCelebrationData?> = _celebrationData.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSettingsInitialized(householdId)
                .onFailure { e ->
                    Log.w(TAG, "Failed to initialize household settings document", e)
                }
            checkScheduledReset()
        }
    }

    fun checkScheduledReset() {
        if (householdId.isBlank()) return
        viewModelScope.launch {
            repository.checkAndPerformAutoReset(householdId)
                .onSuccess { archived ->
                    if (archived != null) {
                        _celebrationData.value = archived
                    }
                }
                .onFailure { e ->
                    Log.w(TAG, "Scheduled reset check failed", e)
                }
        }
    }

    fun onQuickInputChanged(value: String) {
        _quickInput.value = value
        if (_aiState.value is AiScoringState.Error) {
            _aiState.value = AiScoringState.Idle
        }
    }

    fun setVoiceInputText(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isNotEmpty()) {
            _quickInput.value = cleaned
            submitChoreForAiScoring(cleaned)
        }
    }

    fun dismissAiError() {
        _aiState.value = AiScoringState.Idle
    }

    fun openManualEntry(initialText: String = _quickInput.value) {
        val activePartner = _localActivePartner.value
        val cleaned = initialText.trim().ifBlank { "Household chore" }
        _saveChoreError.value = null
        _aiState.value = AiScoringState.Idle
        _sheetState.value = PendingSheetState.ConfirmNew(
            AiChoreParseResult(
                rawInput = cleaned,
                title = cleaned.replaceFirstChar { it.uppercaseChar() }.take(45),
                durationMinutes = 20,
                category = ChoreCategory.CLEANING,
                effortScore = 25,
                reasoning = "Manually logged and editable before saving.",
                partnerId = activePartner
            )
        )
    }

    fun submitChoreForAiScoring(overrideText: String? = null) {
        val phrase = (overrideText ?: _quickInput.value).trim()
        if (phrase.isEmpty()) return
        if (_aiState.value is AiScoringState.Scoring) return

        val activePartner = _localActivePartner.value
        _saveChoreError.value = null
        _aiState.value = AiScoringState.Scoring(phrase)

        viewModelScope.launch {
            try {
                val result = aiScorer.scoreChore(rawPhrase = phrase, partnerId = activePartner)
                _aiState.value = AiScoringState.Idle
                _sheetState.value = PendingSheetState.ConfirmNew(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chore scoring timed out", e)
                _aiState.value = AiScoringState.Error(
                    message = "Scoring timed out. Please try again or log it manually.",
                    query = phrase
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chore scoring failed", e)
                _aiState.value = AiScoringState.Error(
                    message = e.localizedMessage?.take(120)
                        ?: "AI scoring failed. Check your connection and try again.",
                    query = phrase
                )
            }
        }
    }

    fun openEditChore(chore: ChoreRecord) {
        _saveChoreError.value = null
        _sheetState.value = PendingSheetState.EditExisting(chore)
    }

    fun dismissSheet() {
        if (_isSavingChore.value) return
        _saveChoreError.value = null
        _sheetState.value = PendingSheetState.None
    }

    fun saveNewChore(
        title: String,
        rawInput: String,
        category: ChoreCategory,
        durationMinutes: Int,
        effortScore: Int,
        reasoning: String,
        partnerId: PartnerId
    ) {
        if (_isSavingChore.value) return
        _isSavingChore.value = true
        _saveChoreError.value = null
        viewModelScope.launch {
            try {
                val cleanTitle = title.trim().ifBlank { rawInput.trim().ifBlank { "Chore" } }
                val record = ChoreRecord(
                    householdId = householdId,
                    userId = currentUserId,
                    weekId = "",
                    partnerId = partnerId.key,
                    title = cleanTitle,
                    rawInput = rawInput.trim(),
                    category = category.key,
                    durationMinutes = durationMinutes.coerceIn(1, 480),
                    effortScore = effortScore.coerceIn(1, 100),
                    aiReasoning = reasoning.trim(),
                    completedAtMillis = System.currentTimeMillis()
                )
                repository.addChore(householdId, record)
                    .onSuccess {
                        _quickInput.value = ""
                        _saveChoreError.value = null
                        _sheetState.value = PendingSheetState.None
                        val partnerName = if (partnerId == PartnerId.A) {
                            uiState.value.settings.partnerAName
                        } else {
                            uiState.value.settings.partnerBName
                        }
                        _messages.tryEmit(UiMessage.Info("+$effortScore pts for $partnerName!"))
                    }
                    .onFailure { e ->
                        _saveChoreError.value = e.localizedMessage ?: "Couldn't save chore. Check your connection and try again."
                    }
            } finally {
                _isSavingChore.value = false
            }
        }
    }

    fun updateExistingChore(
        original: ChoreRecord,
        title: String,
        category: ChoreCategory,
        durationMinutes: Int,
        effortScore: Int,
        reasoning: String,
        partnerId: PartnerId
    ) {
        if (_isSavingChore.value) return
        _isSavingChore.value = true
        _saveChoreError.value = null
        viewModelScope.launch {
            try {
                val updated = original.copy(
                    title = title.trim().ifBlank { original.title },
                    category = category.key,
                    durationMinutes = durationMinutes.coerceIn(1, 480),
                    effortScore = effortScore.coerceIn(1, 100),
                    aiReasoning = reasoning.trim(),
                    partnerId = partnerId.key
                )
                repository.updateChore(householdId, updated)
                    .onSuccess {
                        _saveChoreError.value = null
                        _sheetState.value = PendingSheetState.None
                        _messages.tryEmit(UiMessage.Info("Updated \"${updated.title}\""))
                    }
                    .onFailure { e ->
                        _saveChoreError.value = e.localizedMessage ?: "Couldn't update chore. Check your connection and try again."
                    }
            } finally {
                _isSavingChore.value = false
            }
        }
    }

    fun deleteChore(chore: ChoreRecord) {
        viewModelScope.launch {
            repository.deleteChore(householdId, chore.id)
                .onSuccess {
                    if (_sheetState.value is PendingSheetState.EditExisting &&
                        (_sheetState.value as PendingSheetState.EditExisting).chore.id == chore.id
                    ) {
                        _sheetState.value = PendingSheetState.None
                    }
                    _messages.tryEmit(UiMessage.UndoDelete(chore, "Deleted \"${chore.title}\""))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't delete chore."))
                }
        }
    }

    fun undoDelete(chore: ChoreRecord) {
        viewModelScope.launch {
            repository.addChore(householdId, chore)
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't restore chore."))
                }
        }
    }

    fun selectActivePartner(partnerId: PartnerId) {
        _localActivePartner.value = partnerId
    }

    fun updatePartnerNames(partnerA: String, partnerB: String) {
        val cleanA = partnerA.trim().ifBlank { "Partner 1" }.take(30)
        val cleanB = partnerB.trim().ifBlank { "Partner 2" }.take(30)
        viewModelScope.launch {
            repository.updateSettingsFields(
                householdId,
                mapOf("partnerAName" to cleanA, "partnerBName" to cleanB)
            ).onSuccess {
                uiState.value.household?.let { hh ->
                    householdRepository.syncInvitePartnerName(hh, currentUserId, cleanA)
                }
                _messages.tryEmit(UiMessage.Info("Saved partner names"))
            }.onFailure { e ->
                _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't save names."))
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateSettingsFields(
                householdId,
                mapOf("themeMode" to mode.key)
            ).onFailure { e ->
                _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't update theme."))
            }
        }
    }

    fun updateResetSchedule(dayOfWeek: Int, hour: Int, minute: Int) {
        viewModelScope.launch {
            val anchoredStart = WeekScheduleHelper.computeMostRecentResetMillis(
                nowMillis = System.currentTimeMillis(),
                resetDayOfWeek = dayOfWeek,
                resetHour = hour,
                resetMinute = minute
            )
            repository.updateSettingsFields(
                householdId,
                mapOf(
                    "resetDayOfWeek" to dayOfWeek,
                    "resetHour" to hour,
                    "resetMinute" to minute,
                    "currentWeekStartMillis" to anchoredStart
                )
            ).onFailure { e ->
                _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't update reset schedule."))
            }
        }
    }

    fun updateWeeklyReward(reward: String) {
        viewModelScope.launch {
            repository.updateSettingsFields(
                householdId,
                mapOf("weeklyReward" to reward.trim().take(120))
            ).onSuccess {
                _messages.tryEmit(UiMessage.Info("Saved weekly reward"))
            }.onFailure { e ->
                _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't save reward."))
            }
        }
    }

    fun invitePartnerByEmail(rawEmail: String) {
        val hh = uiState.value.household ?: return
        val partnerAName = uiState.value.settings.partnerAName
        viewModelScope.launch {
            householdRepository.invitePartnerByEmail(hh, currentUserId, partnerAName, rawEmail)
                .onSuccess { invited ->
                    _messages.tryEmit(UiMessage.Info("Saved in-app invite for $invited. Tap Send Email via Mail App to notify her."))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't save invite."))
                }
        }
    }

    fun cancelEmailInvite() {
        val hh = uiState.value.household ?: return
        viewModelScope.launch {
            householdRepository.cancelEmailInvite(hh)
                .onSuccess {
                    _messages.tryEmit(UiMessage.Info("Cancelled email invite"))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't cancel invite."))
                }
        }
    }

    fun regenerateJoinCode() {
        val hh = uiState.value.household ?: return
        val partnerAName = uiState.value.settings.partnerAName
        viewModelScope.launch {
            householdRepository.regenerateJoinCode(hh, currentUserId, partnerAName)
                .onSuccess { code ->
                    _messages.tryEmit(UiMessage.Info("New code: ${JoinCodeHelper.format(code)}"))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't generate new code."))
                }
        }
    }

    fun joinDifferentHousehold(rawCode: String) {
        viewModelScope.launch {
            householdRepository.joinHouseholdByCode(currentUserId, currentUserEmail, rawCode)
                .onSuccess {
                    _messages.tryEmit(UiMessage.Info("Joined partner's household!"))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't join household."))
                }
        }
    }

    fun removePartner() {
        val hh = uiState.value.household ?: return
        viewModelScope.launch {
            householdRepository.removePartner(hh, currentUserEmail)
                .onSuccess {
                    _messages.tryEmit(UiMessage.Info("Partner removed from household"))
                }
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't remove partner."))
                }
        }
    }

    fun leaveHousehold() {
        val hh = uiState.value.household ?: return
        viewModelScope.launch {
            householdRepository.leaveHousehold(hh, currentUserId, currentUserEmail)
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't leave household."))
                }
        }
    }

    fun returnToHouseholdSetup() {
        viewModelScope.launch {
            householdRepository.resetUserProfileToSetup(currentUserId)
                .onFailure { e ->
                    _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't reset household link."))
                }
        }
    }

    fun endWeekAndCrownWinner() {
        viewModelScope.launch {
            val state = uiState.value
            if (state.activeChores.isEmpty()) {
                _messages.tryEmit(
                    UiMessage.Info("Log at least one chore before crowning a weekly winner.")
                )
                return@launch
            }
            repository.archiveCurrentWeek(
                householdId = householdId,
                settings = state.settings,
                activeChores = state.activeChores,
                isAutomatic = false
            ).onSuccess { data ->
                _celebrationData.value = data
            }.onFailure { e ->
                _messages.tryEmit(UiMessage.Info(e.localizedMessage ?: "Couldn't archive week."))
            }
        }
    }

    fun openPastWeekCelebration(summary: WeekSummaryRecord) {
        val breakdowns = ChoreRepository.decodeCategoryBreakdowns(summary.categoryBreakdowns)
        _celebrationData.value = WeekCelebrationData(
            summary = summary,
            categoryBreakdowns = breakdowns,
            isLiveArchive = false
        )
    }

    fun dismissCelebration() {
        _celebrationData.value = null
    }

    fun postMessage(text: String) {
        _messages.tryEmit(UiMessage.Info(text))
    }
}
