package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatCleaning
import com.example.ui.theme.CatErrands
import com.example.ui.theme.CatKitchen
import com.example.ui.theme.CatLaundry
import com.example.ui.theme.CatMaintenance
import com.example.ui.theme.CatPets
import com.example.ui.theme.CatYard
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

enum class PartnerId(val key: String) {
    A("A"),
    B("B");

    fun other(): PartnerId = if (this == A) B else A

    companion object {
        fun fromKey(key: String?): PartnerId =
            entries.firstOrNull { it.key == key } ?: A
    }
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ChoreCategory(
    val key: String,
    val label: String,
    val accentColor: Color,
    val icon: ImageVector
) {
    CLEANING("CLEANING", "Cleaning", CatCleaning, Icons.Rounded.CleaningServices),
    KITCHEN("KITCHEN", "Kitchen", CatKitchen, Icons.Rounded.Kitchen),
    LAUNDRY("LAUNDRY", "Laundry", CatLaundry, Icons.Rounded.LocalLaundryService),
    PETS("PETS", "Pets", CatPets, Icons.Rounded.Pets),
    YARD("YARD", "Yard & Outside", CatYard, Icons.Rounded.Yard),
    MAINTENANCE("MAINTENANCE", "Maintenance", CatMaintenance, Icons.Rounded.Build),
    ERRANDS("ERRANDS", "Errands & Load", CatErrands, Icons.Rounded.ShoppingBag);

    companion object {
        fun fromKey(key: String?): ChoreCategory {
            if (key.isNullOrBlank()) return CLEANING
            val normalized = key.trim().uppercase()
            return entries.firstOrNull {
                it.key == normalized || it.label.uppercase() == normalized
            } ?: when {
                "CLEAN" in normalized || "BATH" in normalized || "VACUUM" in normalized -> CLEANING
                "KITCH" in normalized || "COOK" in normalized || "DISH" in normalized -> KITCHEN
                "LAUND" in normalized || "WASH" in normalized || "FOLD" in normalized -> LAUNDRY
                "PET" in normalized || "DOG" in normalized || "CAT" in normalized -> PETS
                "YARD" in normalized || "OUT" in normalized || "GARDEN" in normalized || "BIN" in normalized -> YARD
                "MAINT" in normalized || "FIX" in normalized || "REPAIR" in normalized -> MAINTENANCE
                "ERRAND" in normalized || "SHOP" in normalized || "GROCER" in normalized || "MENTAL" in normalized -> ERRANDS
                else -> CLEANING
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val householdId: String = "",
    val partnerSlot: String = PartnerId.A.key,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HouseholdRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    val invitedEmail: String = "",
    val joinCode: String = "",
    val lastJoinCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JoinCodeRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val ownerUid: String = "",
    val partnerAName: String = "Partner 1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmailInviteRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val ownerUid: String = "",
    val invitedEmail: String = "",
    val partnerAName: String = "Partner 1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object JoinCodeHelper {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val CODE_REGEX = Regex("^[A-HJ-NP-Z2-9]{8}$")

    fun generate(): String {
        val random = java.security.SecureRandom()
        return buildString(8) {
            repeat(8) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
        }
    }

    fun normalize(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }

    fun isValid(code: String): Boolean = CODE_REGEX.matches(normalize(code))

    fun format(code: String): String {
        val norm = normalize(code)
        return if (norm.length == 8) "${norm.substring(0, 4)}-${norm.substring(4)}" else norm
    }
}

@Keep
@IgnoreExtraProperties
data class ChoreRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val weekId: String = "",
    val partnerId: String = PartnerId.A.key,
    val title: String = "",
    val rawInput: String = "",
    val category: String = ChoreCategory.CLEANING.key,
    val durationMinutes: Int = 15,
    val effortScore: Int = 25,
    val aiReasoning: String = "",
    val completedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeekSummaryRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val weekNumber: Int = 1,
    val startMillis: Long = System.currentTimeMillis(),
    val endMillis: Long = System.currentTimeMillis(),
    val partnerAName: String = "Alex",
    val partnerBName: String = "Sam",
    val partnerAScore: Int = 0,
    val partnerBScore: Int = 0,
    val winnerId: String = "TIE",
    val rewardText: String = "",
    val totalChores: Int = 0,
    val totalMinutes: Int = 0,
    val biggestChoreTitle: String? = null,
    val biggestChoreScore: Int = 0,
    val biggestChorePartnerId: String? = null,
    val biggestChoreCategory: String? = null,
    val biggestChoreDuration: Int = 0,
    val biggestChoreReasoning: String? = null,
    val categoryBreakdowns: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettingsRecord(
    @DocumentId val id: String = "preferences",
    val householdId: String = "",
    val partnerAName: String = "Alex",
    val partnerBName: String = "Sam",
    val activePartnerId: String = PartnerId.A.key,
    val themeMode: String = ThemeMode.SYSTEM.key,
    val resetDayOfWeek: Int = Calendar.SUNDAY,
    val resetHour: Int = 20,
    val resetMinute: Int = 0,
    val weeklyReward: String = "Winner picks Friday takeaway",
    val currentWeekStartMillis: Long = WeekScheduleHelper.computeMostRecentResetMillis(
        nowMillis = System.currentTimeMillis(),
        resetDayOfWeek = Calendar.SUNDAY,
        resetHour = 20,
        resetMinute = 0
    ),
    val currentWeekNumber: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AiChoreParseResult(
    val rawInput: String,
    val title: String,
    val durationMinutes: Int,
    val category: ChoreCategory,
    val effortScore: Int,
    val reasoning: String,
    val partnerId: PartnerId
)

data class CategoryBreakdown(
    val category: ChoreCategory,
    val partnerAPoints: Int,
    val partnerBPoints: Int
) {
    val total: Int get() = partnerAPoints + partnerBPoints
    val partnerAShare: Float
        get() = if (total == 0) 0.5f else partnerAPoints.toFloat() / total.toFloat()
}

data class DayGroup(
    val dayKey: String,
    val headerLabel: String,
    val totalPoints: Int,
    val chores: List<ChoreRecord>
)

data class WeeklySnapshot(
    val partnerAScore: Int,
    val partnerBScore: Int,
    val totalPoints: Int,
    val partnerAPercent: Int,
    val partnerBPercent: Int,
    val choreCount: Int,
    val totalMinutes: Int,
    val biggestChore: ChoreRecord?,
    val categoryBreakdowns: List<CategoryBreakdown>
)

data class AllTimeStats(
    val partnerAWins: Int,
    val partnerBWins: Int,
    val ties: Int,
    val totalWeeks: Int,
    val partnerALifetimePoints: Int,
    val partnerBLifetimePoints: Int,
    val totalChoresLogged: Int,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val currentStreakWinner: String?,
    val currentStreakCount: Int
)

data class WeekCelebrationData(
    val summary: WeekSummaryRecord,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val isLiveArchive: Boolean
)
