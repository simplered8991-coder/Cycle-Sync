package com.example.data.model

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

enum class UserRole {
    OWNER,
    PARTNER;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: OWNER
    }
}

enum class PeriodFlow(val label: String, val intensity: Int) {
    NONE("No Flow", 0),
    SPOTTING("Spotting", 1),
    LIGHT("Light", 2),
    MEDIUM("Medium", 3),
    HEAVY("Heavy", 4);

    companion object {
        fun fromRaw(raw: String?): PeriodFlow =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MoodType(val label: String) {
    NONE("Not logged"),
    CALM("Calm"),
    HAPPY("Happy"),
    SENSITIVE("Sensitive"),
    ANXIOUS("Anxious"),
    IRRITABLE("Irritable"),
    LOW("Low Energy"),
    ENERGETIC("Energetic");

    companion object {
        fun fromRaw(raw: String?): MoodType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SymptomType(val label: String) {
    CRAMPS("Cramps"),
    HEADACHE("Headache"),
    BLOATING("Bloating"),
    FATIGUE("Fatigue"),
    BACKACHE("Backache"),
    TENDERNESS("Tenderness"),
    NAUSEA("Nausea"),
    INSOMNIA("Insomnia");

    companion object {
        fun fromRaw(raw: String?): SymptomType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class CyclePhase(val title: String, val shortDescription: String) {
    MENSTRUAL("Menstrual Phase", "Rest, warmth, and gentle comfort"),
    FOLLICULAR("Follicular Phase", "Rising energy and fresh momentum"),
    OVULATION("Ovulation Window", "Peak vitality and fertile window"),
    LUTEAL("Luteal Phase", "Winding down, steady care and patience")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val role: String = UserRole.OWNER.name,
    val linkedOwnerUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerInvite(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val active: Boolean = true,
    val claimedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CycleProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val averageCycleLength: Long = 28L,
    val averagePeriodLength: Long = 5L,
    val lastPeriodStart: String = "",
    val partnerUid: String? = null,
    val partnerName: String? = null,
    val activeInviteCode: String? = null,
    val sharePredictions: Boolean = true,
    val shareSymptoms: Boolean = true,
    val shareMoods: Boolean = true,
    val shareNotes: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyLog(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val dateKey: String = "",
    val periodFlow: String = PeriodFlow.NONE.name,
    val symptoms: List<String> = emptyList(),
    val mood: String = MoodType.NONE.name,
    val energyLevel: Long = 3L,
    val painLevel: Long = 0L,
    val privateNote: String? = null,
    val partnerNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedDailyLog(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val dateKey: String = "",
    val allowedUids: List<String> = emptyList(),
    val periodFlow: String = PeriodFlow.NONE.name,
    val symptoms: List<String> = emptyList(),
    val mood: String = MoodType.NONE.name,
    val energyLevel: Long = 0L,
    val painLevel: Long = 0L,
    val partnerNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PartnerCareTip(
    val title: String,
    val detail: String,
    val category: String
)

data class CycleInsights(
    val currentDayOfCycle: Int,
    val cycleLength: Int,
    val periodLength: Int,
    val currentPhase: CyclePhase,
    val daysUntilNextPeriod: Int,
    val nextPeriodStartKey: String,
    val ovulationDateKey: String,
    val fertileStartKey: String,
    val fertileEndKey: String,
    val isInFertileWindow: Boolean,
    val isOnPeriod: Boolean,
    val topSymptoms: List<Pair<SymptomType, Int>>,
    val averageEnergy: Float?,
    val averagePain: Float?,
    val totalLoggedDays: Int,
    val partnerTips: List<PartnerCareTip>
)
