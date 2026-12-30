package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.WellMath
import com.infinicada.focuspocus.limit.WellRefillGate
import com.infinicada.focuspocus.limit.WellSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LearningGoalTest {

    private val hour = 3_600_000L
    private lateinit var prefs: FakeSharedPreferences
    private val babbel = "com.babbel.mobile.android.en"
    private val on = LearningGoal(enabled = true, packages = setOf(babbel))

    // Monday 2027-01-04
    private fun at(day: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(2027, 1, day, h, min, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun day(day: Int) = "2027010$day"

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        ManaWell.requestSettings(prefs, WellSettings(enabled = true, capacityMinutes = 60, refillIntervalMinutes = 20), at(4, 6))
        ManaWell.tryDraw(prefs, 60, at(4, 6), day(4))
    }

    private fun minutesAt(now: Long) = ManaWell.snapshot(prefs, now).availableMinutesAt(now)
    private fun goalAt(now: Long) = ManaWell.refillGate(prefs, now).learning

    @Test
    fun `a goal without an app can't be on`() {
        ManaWell.updateLearningGoal(prefs, LearningGoal(enabled = true), at(4, 6))
        assertFalse(goalAt(at(4, 6)).enabled)
    }

    @Test
    fun `an unmet goal halves the refill once, whichever goals are unmet`() {
        val both = WellRefillGate(movement = MovementGoal(enabled = true), learning = on)
        fun over(gate: WellRefillGate) = WellMath.effectiveRefillElapsedMillis(at(4, 8), at(4, 10), gate)
        assertEquals(hour, over(WellRefillGate(learning = on)))
        assertEquals(hour, over(both))
        assertEquals(hour, over(both.copy(movementMetDate = day(4))))
        assertEquals(2 * hour, over(both.copy(movementMetDate = day(4), learningMetDate = day(4))))
        assertEquals(0L, over(both.copy(learning = on.copy(strict = true))))
        assertEquals(2 * hour, over(both.copy(restDays = setOf(day(4)))))
    }

    @Test
    fun `meeting it lifts the brake from then on`() {
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        Learning.note(prefs, day(4), 14, at(4, 10), day(4))
        assertEquals(6, minutesAt(at(4, 10)))
        Learning.note(prefs, day(4), 15, at(4, 10), day(4))
        assertEquals(12, minutesAt(at(4, 12)))
        assertTrue(Learning.status(prefs, day(4)).metToday)
        assertFalse(Learning.status(prefs, day(5)).metToday)
    }

    @Test
    fun `harder terms apply now and easier ones wait a day`() {
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        ManaWell.updateLearningGoal(prefs, on.copy(minutes = 30, strict = true), at(4, 7))
        assertEquals(on.copy(minutes = 30, strict = true), goalAt(at(4, 7)))
        ManaWell.updateLearningGoal(prefs, on.copy(enabled = false), at(4, 8))
        assertTrue(goalAt(at(5, 7)).enabled)
        assertFalse(goalAt(at(5, 9)).enabled)
    }

    @Test
    fun `another app to choose from waits, and so does a swap`() {
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        ManaWell.updateLearningGoal(prefs, on.copy(packages = setOf("some.other")), at(4, 7))
        assertEquals(setOf(babbel), goalAt(at(4, 8)).packages)
        assertEquals(setOf("some.other"), goalAt(at(5, 8)).packages)
    }

    @Test
    fun `keeping the goal leaves a movement change queued`() {
        val movement = MovementGoal(enabled = true)
        ManaWell.updateMovementGoal(prefs, movement, at(4, 6))
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        ManaWell.updateMovementGoal(prefs, movement.copy(enabled = false), at(4, 7))
        ManaWell.updateLearningGoal(prefs, on.copy(minutes = 5), at(4, 7))
        ManaWell.updateLearningGoal(prefs, on, at(4, 8))
        val later = ManaWell.refillGate(prefs, at(5, 9))
        assertEquals(on, later.learning)
        assertFalse(later.movement.enabled)
    }

    @Test
    fun `a restore can't make the goal easier at once`() {
        val backup = BackupCodec.export(prefs, 1, at(4, 6))
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        BackupCodec.import(prefs, backup, at(4, 7))
        assertTrue(goalAt(at(4, 8)).enabled)
        assertFalse(goalAt(at(5, 8)).enabled)
    }

    @Test
    fun `past days keep what was met and count towards the streak`() {
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        Learning.note(prefs, day(4), 20, at(4, 20), day(4))
        Learning.note(prefs, day(5), 15, at(5, 20), day(5))
        Learning.note(prefs, day(6), 3, at(6, 9), day(6))
        val status = Learning.status(prefs, day(6))
        assertEquals(2, status.streak())
        assertEquals(3, status.minutesToday)
        assertEquals(GoalDayState.MET, status.dayState(day(4)))
        assertEquals(GoalDayState.TODAY_OPEN, status.dayState(day(6)))
        assertEquals(0, Learning.status(prefs, day(7)).streak())
    }

    @Test
    fun `yesterday's count is refused`() {
        ManaWell.updateLearningGoal(prefs, on, at(4, 6))
        Learning.note(prefs, day(4), 60, at(5, 0), day(5))
        assertTrue(Learning.status(prefs, day(5)).days.isEmpty())
        assertFalse(Learning.status(prefs, day(4)).metToday)
    }

    @Test
    fun `time that doesn't count is explained`() {
        val kindle = "com.kindle"
        val duo = "com.duolingo"
        ManaWell.updateLearningGoal(prefs, on)
        ManaWell.updateLearningGoal(prefs, on.copy(packages = setOf(babbel, duo)))
        val status = Learning.status(prefs)
        assertEquals("another app waits a day", setOf(duo), status.waitingApps)
        assertTrue(status.waitingUntilMillis > System.currentTimeMillis())
        val usage = mapOf(babbel to 600_000L, duo to 600_000L, kindle to 1_320_000L, "com.short" to 30_000L, "com.other" to 600_000L)
        assertEquals(
            mapOf(kindle to 22),
            Learning.uncounted(status, setOf(babbel, duo, kindle, "com.short"), usage)
        )
    }
}
