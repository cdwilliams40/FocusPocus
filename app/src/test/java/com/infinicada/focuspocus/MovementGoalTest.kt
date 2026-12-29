package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RefillPauseReason
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.limit.WellMath
import com.infinicada.focuspocus.limit.WellRefillGate
import com.infinicada.focuspocus.limit.WellSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MovementGoalTest {

    private val zone = ZoneId.systemDefault()
    private val hour = 3_600_000L
    private lateinit var prefs: FakeSharedPreferences

    // Monday 2027-01-04
    private fun at(day: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(2027, 1, day, h, min, 0, 0, zone).toInstant().toEpochMilli()

    private val on = MovementGoal(enabled = true)

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        ManaWell.requestSettings(prefs, WellSettings(enabled = true, capacityMinutes = 60, refillIntervalMinutes = 20), at(4, 6))
        ManaWell.tryDraw(prefs, 60, at(4, 6), "20270104")
    }

    private fun minutesAt(now: Long) = ManaWell.snapshot(prefs, now).availableMinutesAt(now)

    @Test
    fun `either half meets the goal`() {
        assertTrue(on.isMetBy(6_000, 0))
        assertTrue(on.isMetBy(0, 20))
        assertFalse(on.isMetBy(5_999, 19))
    }

    @Test
    fun `an unmet goal halves the refill and a strict one stops it`() {
        val from = at(4, 8)
        val to = at(4, 10)
        assertEquals(hour, WellMath.effectiveRefillElapsedMillis(from, to, WellRefillGate(movement = on)))
        assertEquals(0L, WellMath.effectiveRefillElapsedMillis(from, to, WellRefillGate(movement = on.copy(strict = true))))
        assertEquals(
            2 * hour,
            WellMath.effectiveRefillElapsedMillis(from, to, WellRefillGate(movement = on, movementMetDate = "20270104"))
        )
        assertEquals(
            2 * hour,
            WellMath.effectiveRefillElapsedMillis(from, to, WellRefillGate(movement = on.copy(strict = true), restDays = setOf("20270104")))
        )
    }

    @Test
    fun `it combines with quiet hours`() {
        val gate = WellRefillGate(
            quietHoursEnabled = true, quietStartMinute = 22 * 60, quietEndMinute = 7 * 60, movement = on
        )
        // 06:00-09:00 is two hours outside quiet hours, at half speed.
        assertEquals(hour, WellMath.effectiveRefillElapsedMillis(at(4, 6), at(4, 9), gate))
    }

    @Test
    fun `meeting the goal lifts the brake from then on, not for the hours before`() {
        ManaWell.updateMovementGoal(prefs, on, at(4, 6))
        assertEquals(6, minutesAt(at(4, 10)))

        assertTrue(ManaWell.onMovementGoalMet(prefs, "20270104", at(4, 10), "20270104"))
        assertEquals(6, minutesAt(at(4, 10)))
        assertEquals(12, minutesAt(at(4, 12)))
        // A second report changes nothing.
        assertFalse(ManaWell.onMovementGoalMet(prefs, "20270104", at(4, 12), "20270104"))
    }

    @Test
    fun `yesterday's goal doesn't carry over and a late report is ignored`() {
        ManaWell.updateMovementGoal(prefs, on, at(4, 6))
        ManaWell.onMovementGoalMet(prefs, "20270104", at(4, 22), "20270104")
        val midnight = minutesAt(at(5, 0))
        // Six hours of Tuesday at half speed: 9 minutes.
        assertEquals(midnight + 9, minutesAt(at(5, 6)))
        assertFalse(ManaWell.onMovementGoalMet(prefs, "20270104", at(5, 1), "20270105"))
    }

    @Test
    fun `the snapshot explains the brake`() {
        ManaWell.updateMovementGoal(prefs, on, at(4, 6))
        val slowed = ManaWell.snapshot(prefs, at(4, 6))
        assertTrue(slowed.isSlowedAt(at(4, 6)))
        assertEquals(40, slowed.effectiveRefillIntervalAt(at(4, 6)))
        assertEquals(80 * WellMath.MINUTE_MS, slowed.millisUntilMinutes(2, at(4, 6)))

        ManaWell.updateMovementGoal(prefs, on.copy(strict = true), at(4, 6))
        val paused = ManaWell.snapshot(prefs, at(4, 6))
        assertEquals(RefillPauseReason.MOVEMENT, paused.refillPauseReasonAt(at(4, 6)))
        assertNull(paused.millisUntilMinutes(2, at(4, 6)))
    }

    @Test
    fun `harder terms apply now and easier ones wait a day, each on its own`() {
        ManaWell.updateMovementGoal(prefs, on.copy(strict = true), at(4, 8))
        val state = ManaWell.updateMovementGoal(prefs, on.copy(steps = 9_000, workoutMinutes = 10), at(4, 9))

        assertEquals(MovementGoal(true, 9_000, 20, true), state.enforced.movement)
        assertEquals(MovementGoal(true, 9_000, 10, false), state.pending?.gate?.movement)
        assertEquals(state.enforced.movement, ManaWell.refillGate(prefs, at(5, 8)).movement)
        assertEquals(MovementGoal(true, 9_000, 10, false), ManaWell.refillGate(prefs, at(5, 9)).movement)
    }

    @Test
    fun `turning it off waits a day and can be called off`() {
        ManaWell.updateMovementGoal(prefs, on, at(4, 8))
        ManaWell.updateMovementGoal(prefs, on.copy(enabled = false), at(4, 9))
        assertTrue(ManaWell.refillGate(prefs, at(5, 8)).movement.enabled)

        val kept = ManaWell.updateMovementGoal(prefs, on, at(5, 8))
        assertNull(kept.pending)
        assertTrue(ManaWell.refillGate(prefs, at(9, 8)).movement.enabled)
    }

    @Test
    fun `changing one gate keeps a loosening queued for the other`() {
        ManaWell.updateMovementGoal(prefs, on, at(4, 8))
        ManaWell.updateMovementGoal(prefs, on.copy(enabled = false), at(4, 9))
        val state = ManaWell.updateRefillGate(prefs, true, 22 * 60, 7 * 60, false, 10, at(4, 12))

        assertTrue(state.enforced.quietHoursEnabled)
        assertTrue(state.enforced.movement.enabled)
        assertEquals(false, state.pending?.gate?.movement?.enabled)
        assertEquals(at(5, 9), state.pending?.appliesAtMillis)
    }

    @Test
    fun `rest days are planned ahead, a few a month`() {
        val today = "20270128"
        assertFalse(ManaWell.addRestDay(prefs, today, today))
        assertFalse(ManaWell.addRestDay(prefs, "20270127", today))
        assertFalse(ManaWell.addRestDay(prefs, "20270205", today))
        listOf("20270129", "20270130", "20270131").forEach { assertTrue(ManaWell.addRestDay(prefs, it, today)) }
        assertEquals(0, RestDays.leftInMonthOf(today, ManaWell.refillGate(prefs).restDays))
        // February has its own.
        assertTrue(ManaWell.addRestDay(prefs, "20270201", today))
        assertFalse(ManaWell.addRestDay(prefs, "20270129", today))
    }

    @Test
    fun `only a rest day that hasn't started can be given back`() {
        ManaWell.addRestDay(prefs, "20270105", "20270104")
        assertFalse(ManaWell.removeRestDay(prefs, "20270105", "20270105"))
        assertTrue(ManaWell.removeRestDay(prefs, "20270105", "20270104"))
        assertTrue(ManaWell.refillGate(prefs).restDays.isEmpty())
    }

    @Test
    fun `a backup can't loosen the goal, mark it met or hand out rest days`() {
        // The restore's own clock is used for reading, so work in real time.
        val now = System.currentTimeMillis()
        val clean = BackupCodec.export(prefs, 1, now)
        ManaWell.updateMovementGoal(prefs, on, now)
        ManaWell.addRestDay(prefs, RestDays.plannableFrom(com.infinicada.focuspocus.limit.DayKey.today()).first())
        val json = BackupCodec.export(prefs, 1, now)
        assertFalse(json.contains(Constants.PrefsKeys.WELL_MOVEMENT_REST_DAYS))
        assertTrue(json.contains(Constants.PrefsKeys.WELL_MOVEMENT_ENABLED))

        BackupCodec.import(prefs, clean, now)

        val state = ManaWell.refillGateState(prefs, now)
        assertTrue(state.enforced.movement.enabled)
        assertEquals(false, state.pending?.gate?.movement?.enabled)
    }
}
