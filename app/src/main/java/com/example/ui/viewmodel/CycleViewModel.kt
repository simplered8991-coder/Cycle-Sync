package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CycleRepository
import com.example.data.model.CycleCalculator
import com.example.data.model.CycleDateUtil
import com.example.data.model.CycleInsights
import com.example.data.model.CycleProfile
import com.example.data.model.DailyLog
import com.example.data.model.MoodType
import com.example.data.model.PeriodFlow
import com.example.data.model.SharedDailyLog
import com.example.data.model.SymptomType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CycleDashboardData(
    val userProfile: UserProfile?,
    val activeRole: UserRole,
    val ownerCycle: CycleProfile?,
    val ownerLogs: List<DailyLog>,
    val partnerCycle: CycleProfile?,
    val partnerSharedLogs: List<SharedDailyLog>,
    val ownerInsights: CycleInsights?,
    val partnerInsights: CycleInsights?
)

@OptIn(ExperimentalCoroutinesApi::class)
class CycleViewModel(
    private val repository: CycleRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(CycleDateUtil.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val userProfileFlow = repository.observeUserProfile(currentUserId)
    private val ownerCycleFlow = repository.observeOwnerCycle(currentUserId)
    private val ownerLogsFlow = repository.observeOwnerLogs(currentUserId)
    private val partnerCycleFlow = repository.observePartnerLinkedCycle(currentUserId)
    private val partnerSharedLogsFlow = partnerCycleFlow.flatMapLatest { linkedCycle ->
        if (linkedCycle == null) {
            flowOf(emptyList())
        } else {
            repository.observeSharedLogs(linkedCycle.ownerUid, currentUserId)
        }
    }

    val uiState: StateFlow<UiState<CycleDashboardData>> = combine(
        userProfileFlow,
        ownerCycleFlow,
        ownerLogsFlow,
        partnerCycleFlow,
        partnerSharedLogsFlow
    ) { userProfile, ownerCycle, ownerLogs, partnerCycle, partnerSharedLogs ->
        val role = UserRole.fromRaw(userProfile?.role)
        val ownerInsights = ownerCycle?.let { CycleCalculator.computeInsights(it, ownerLogs) }
        val partnerInsights = partnerCycle?.let { CycleCalculator.computeSharedInsights(it, partnerSharedLogs) }

        CycleDashboardData(
            userProfile = userProfile,
            activeRole = role,
            ownerCycle = ownerCycle,
            ownerLogs = ownerLogs,
            partnerCycle = partnerCycle,
            partnerSharedLogs = partnerSharedLogs,
            ownerInsights = ownerInsights,
            partnerInsights = partnerInsights
        )
    }
        .map<CycleDashboardData, UiState<CycleDashboardData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing CycleSync data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync cycle data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, initialEmail)
                .onFailure { e ->
                    Log.w(TAG, "Failed to ensure user profile", e)
                    _feedbackMessage.value = e.localizedMessage ?: "Could not initialize account profile."
                }
        }
        viewModelScope.launch {
            var lastSyncedPartner: String? = null
            ownerCycleFlow.collect { cycle ->
                val partner = cycle?.partnerUid
                if (cycle != null && !partner.isNullOrBlank() && partner != lastSyncedPartner) {
                    lastSyncedPartner = partner
                    repository.syncSharedLogsAllowedUids(cycle)
                }
            }
        }
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun switchRole(role: UserRole, linkedOwnerUid: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserRole(role, linkedOwnerUid)
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Could not switch mode." }
            _isBusy.value = false
        }
    }

    fun saveCycleProfile(
        ownerName: String,
        averageCycleLength: Int,
        averagePeriodLength: Int,
        lastPeriodStart: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCycleProfile(
                ownerName = ownerName.ifBlank { initialDisplayName },
                averageCycleLength = averageCycleLength,
                averagePeriodLength = averagePeriodLength,
                lastPeriodStart = lastPeriodStart
            ).onSuccess {
                _feedbackMessage.value = "Cycle baseline saved"
            }.onFailure { e ->
                _feedbackMessage.value = e.localizedMessage ?: "Could not save cycle baseline."
            }
            _isBusy.value = false
        }
    }

    fun saveDailyLog(
        cycleProfile: CycleProfile,
        dateKey: String,
        periodFlow: PeriodFlow,
        symptoms: List<SymptomType>,
        mood: MoodType,
        energyLevel: Int,
        painLevel: Int,
        privateNote: String,
        partnerNote: String,
        markAsCycleStart: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveDailyLog(
                cycleProfile = cycleProfile,
                dateKey = dateKey,
                periodFlow = periodFlow,
                symptoms = symptoms,
                mood = mood,
                energyLevel = energyLevel,
                painLevel = painLevel,
                privateNote = privateNote,
                partnerNote = partnerNote,
                markAsCycleStart = markAsCycleStart
            ).onSuccess {
                _feedbackMessage.value = "Saved log for ${CycleDateUtil.formatShortDisplay(dateKey)}"
                onDone()
            }.onFailure { e ->
                _feedbackMessage.value = e.localizedMessage ?: "Failed to save log."
            }
            _isBusy.value = false
        }
    }

    fun deleteDailyLog(dateKey: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteDailyLog(currentUserId, dateKey)
                .onSuccess {
                    _feedbackMessage.value = "Removed log for ${CycleDateUtil.formatShortDisplay(dateKey)}"
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Failed to delete log."
                }
            _isBusy.value = false
        }
    }

    fun updatePrivacySettings(
        cycleProfile: CycleProfile,
        sharePredictions: Boolean,
        shareSymptoms: Boolean,
        shareMoods: Boolean,
        shareNotes: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePrivacySettings(
                cycleProfile = cycleProfile,
                sharePredictions = sharePredictions,
                shareSymptoms = shareSymptoms,
                shareMoods = shareMoods,
                shareNotes = shareNotes
            ).onSuccess {
                _feedbackMessage.value = "Privacy preferences updated"
            }.onFailure { e ->
                _feedbackMessage.value = e.localizedMessage ?: "Could not update privacy settings."
            }
            _isBusy.value = false
        }
    }

    fun generateInviteCode(cycleProfile: CycleProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.generateInviteCode(cycleProfile)
                .onSuccess { code ->
                    _feedbackMessage.value = "New partner invite code created: $code"
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Could not generate invite code."
                }
            _isBusy.value = false
        }
    }

    fun claimInviteCode(rawCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimPartnerInvite(initialDisplayName, rawCode)
                .onSuccess { ownerName ->
                    _feedbackMessage.value = "Connected with $ownerName's shared cycle"
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Could not connect with invite code."
                }
            _isBusy.value = false
        }
    }

    fun revokePartner(cycleProfile: CycleProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.revokePartner(cycleProfile)
                .onSuccess {
                    _feedbackMessage.value = "Partner access revoked immediately"
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Could not revoke partner access."
                }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "CycleViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
