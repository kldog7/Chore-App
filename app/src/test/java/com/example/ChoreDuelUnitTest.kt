package com.example

import com.example.data.ChoreCategory
import com.example.data.ChoreRecord
import com.example.data.ChoreRepository
import com.example.data.JoinCodeHelper
import com.example.data.PartnerId
import com.example.data.WeekScheduleHelper
import com.example.data.WeekSummaryRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ChoreDuelUnitTest {

    @Test
    fun takeOutTrash_addUpdateAndReassignUpdatesWeeklySnapshot() {
        val trashA = ChoreRecord(
            id = "trash_1",
            partnerId = PartnerId.A.key,
            title = "Take out the trash",
            rawInput = "take trash out",
            category = ChoreCategory.YARD.key,
            durationMinutes = 5,
            effortScore = 8,
            aiReasoning = "Quick errand taking bins to the curb.",
            completedAtMillis = 1_700_000_000_000L
        )

        val initial = ChoreRepository.computeWeeklySnapshot(listOf(trashA))
        assertEquals(8, initial.partnerAScore)
        assertEquals(0, initial.partnerBScore)
        assertEquals(8, initial.totalPoints)
        assertEquals(100, initial.partnerAPercent)
        assertEquals(0, initial.partnerBPercent)
        assertEquals(1, initial.choreCount)
        assertEquals(5, initial.totalMinutes)
        assertEquals("Take out the trash", initial.biggestChore?.title)

        // User edits points (8 -> 15) and reassigns to Partner B
        val trashB = trashA.copy(
            partnerId = PartnerId.B.key,
            effortScore = 15,
            durationMinutes = 10
        )
        val updated = ChoreRepository.computeWeeklySnapshot(listOf(trashB))
        assertEquals(0, updated.partnerAScore)
        assertEquals(15, updated.partnerBScore)
        assertEquals(15, updated.totalPoints)
        assertEquals(0, updated.partnerAPercent)
        assertEquals(100, updated.partnerBPercent)
        assertEquals(10, updated.totalMinutes)
        assertEquals(PartnerId.B.key, updated.biggestChore?.partnerId)
    }

    @Test
    fun computeWeeklySnapshot_emptyListIsEvenSplit() {
        val snap = ChoreRepository.computeWeeklySnapshot(emptyList())
        assertEquals(0, snap.totalPoints)
        assertEquals(50, snap.partnerAPercent)
        assertEquals(50, snap.partnerBPercent)
        assertEquals(null, snap.biggestChore)
    }

    @Test
    fun categoryBreakdowns_roundTripPreservesTotalsAndSorting() {
        val chores = listOf(
            ChoreRecord(id = "1", partnerId = "A", category = "YARD", effortScore = 10, durationMinutes = 5),
            ChoreRecord(id = "2", partnerId = "B", category = "CLEANING", effortScore = 60, durationMinutes = 45),
            ChoreRecord(id = "3", partnerId = "A", category = "CLEANING", effortScore = 20, durationMinutes = 20)
        )
        val snap = ChoreRepository.computeWeeklySnapshot(chores)
        val encoded = ChoreRepository.encodeCategoryBreakdowns(snap.categoryBreakdowns)
        val decoded = ChoreRepository.decodeCategoryBreakdowns(encoded)

        assertEquals(2, decoded.size)
        assertEquals(ChoreCategory.CLEANING, decoded[0].category)
        assertEquals(20, decoded[0].partnerAPoints)
        assertEquals(60, decoded[0].partnerBPoints)
        assertEquals(80, decoded[0].total)
        assertEquals(ChoreCategory.YARD, decoded[1].category)
        assertEquals(10, decoded[1].partnerAPoints)
    }

    @Test
    fun computeAllTimeStats_calculatesWinsTiesAndStreak() {
        val summaries = listOf(
            WeekSummaryRecord(id = "w3", endMillis = 300L, winnerId = "B"),
            WeekSummaryRecord(id = "w2", endMillis = 200L, winnerId = "B"),
            WeekSummaryRecord(id = "w1", endMillis = 100L, winnerId = "A"),
            WeekSummaryRecord(id = "w0", endMillis = 50L, winnerId = "TIE")
        )
        val chores = listOf(
            ChoreRecord(id = "c1", partnerId = "A", effortScore = 40, durationMinutes = 30),
            ChoreRecord(id = "c2", partnerId = "B", effortScore = 55, durationMinutes = 40)
        )
        val stats = ChoreRepository.computeAllTimeStats(summaries, chores, "Alex", "Sam")
        assertEquals(1, stats.partnerAWins)
        assertEquals(2, stats.partnerBWins)
        assertEquals(1, stats.ties)
        assertEquals(4, stats.totalWeeks)
        assertEquals(40, stats.partnerALifetimePoints)
        assertEquals(55, stats.partnerBLifetimePoints)
        assertEquals("Sam", stats.currentStreakWinner)
        assertEquals(2, stats.currentStreakCount)
    }

    @Test
    fun dayHeaderLabel_handlesYearBoundaryRollover() {
        val dec31 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val jan1 = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec30 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 30, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("Today", WeekScheduleHelper.dayHeaderLabel(jan1, jan1))
        assertEquals("Yesterday", WeekScheduleHelper.dayHeaderLabel(dec31, jan1))
        assertTrue(WeekScheduleHelper.dayHeaderLabel(dec30, jan1).contains("Dec 30"))
    }

    @Test
    fun joinCodeHelper_generatesValidCodesAndRejectsInvalidOnes() {
        val code = JoinCodeHelper.generate()
        assertEquals(8, code.length)
        assertTrue(JoinCodeHelper.isValid(code))
        assertEquals("${code.substring(0, 4)}-${code.substring(4)}", JoinCodeHelper.format(code))
        assertEquals(code, JoinCodeHelper.normalize(" ${code.lowercase().substring(0, 4)}-${code.substring(4)} "))

        assertFalse(JoinCodeHelper.isValid("SHORT"))
        assertFalse(JoinCodeHelper.isValid("OO00II11")) // ambiguous chars forbidden
    }

    @Test
    fun choreCategory_fromKeyMatchesNaturalAiDescriptions() {
        assertEquals(ChoreCategory.YARD, ChoreCategory.fromKey("took out the bins"))
        assertEquals(ChoreCategory.CLEANING, ChoreCategory.fromKey("bathroom scrub"))
        assertEquals(ChoreCategory.KITCHEN, ChoreCategory.fromKey("wash dishes"))
        assertEquals(ChoreCategory.LAUNDRY, ChoreCategory.fromKey("fold clothes"))
        assertEquals(ChoreCategory.PETS, ChoreCategory.fromKey("dog hair"))
        assertEquals(ChoreCategory.MAINTENANCE, ChoreCategory.fromKey("fix leaky sink"))
        assertEquals(ChoreCategory.ERRANDS, ChoreCategory.fromKey("grocery run"))
        assertEquals(ChoreCategory.CLEANING, ChoreCategory.fromKey(null))
    }

    @Test
    fun weekScheduleHelper_resetBoundsAndDurationFormatting() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.WEDNESDAY, 16, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val lastReset = WeekScheduleHelper.computeMostRecentResetMillis(now, Calendar.SUNDAY, 20, 0)
        val nextReset = WeekScheduleHelper.computeNextResetMillis(now, Calendar.SUNDAY, 20, 0)

        assertTrue(lastReset <= now)
        assertTrue(nextReset > now)
        assertNotNull(WeekScheduleHelper.formatCountdown(nextReset, now))
        assertEquals("15 min", WeekScheduleHelper.formatDuration(15))
        assertEquals("1h 30m", WeekScheduleHelper.formatDuration(90))
        assertEquals("2h", WeekScheduleHelper.formatDuration(120))
    }
}
