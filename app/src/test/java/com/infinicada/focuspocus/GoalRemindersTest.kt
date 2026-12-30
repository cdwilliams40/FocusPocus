package com.infinicada.focuspocus

import com.infinicada.focuspocus.navigation.GoalPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class GoalRemindersTest {

    private val prefs = FakeSharedPreferences()
    private val zone: ZoneId = ZoneId.of("America/New_York")

    // Monday 2027-01-04; the 10th is a Sunday
    private fun at(day: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(2027, 1, day, h, min, 0, 0, zone).toInstant().toEpochMilli()

    private fun set(page: GoalPage, minute: Int?, now: Long) = GoalReminders.set(prefs, page, minute, now, zone)
    private fun due(now: Long) = GoalReminders.takeDue(prefs, now, zone)
    private fun next(now: Long) = GoalReminders.nextDueMillis(prefs, now, zone)

    @Test
    fun `nothing is due without a reminder`() {
        assertNull(next(at(4, 6)))
        assertTrue(due(at(4, 6)).isEmpty())
    }

    @Test
    fun `a reminder is handed out once a day at its time`() {
        set(GoalPage.DEVOTIONAL, 7 * 60, at(4, 6))
        assertEquals(at(4, 7), next(at(4, 6)))
        assertTrue(due(at(4, 6, 59)).isEmpty())
        assertEquals(setOf(GoalPage.DEVOTIONAL), due(at(4, 7)))
        assertTrue(due(at(4, 7, 1)).isEmpty())
        assertEquals(at(5, 7), next(at(4, 7, 1)))
        assertEquals(setOf(GoalPage.DEVOTIONAL), due(at(5, 7)))
    }

    @Test
    fun `a reminder missed while the phone was off comes right away, that day only`() {
        set(GoalPage.LEARNING, 19 * 60, at(4, 6))
        assertEquals(at(4, 21) + 1_000L, next(at(4, 21)))
        assertEquals(at(5, 19), next(at(5, 8)))
        assertEquals(setOf(GoalPage.LEARNING), due(at(4, 21)))
    }

    @Test
    fun `setting a time already past starts tomorrow, a later one still counts today`() {
        set(GoalPage.MOVEMENT, 16 * 60, at(4, 18))
        assertTrue(due(at(4, 18)).isEmpty())
        assertEquals(at(5, 16), next(at(4, 18)))
        set(GoalPage.MOVEMENT, 20 * 60, at(4, 18))
        assertEquals(at(4, 20), next(at(4, 18)))
        assertEquals(setOf(GoalPage.MOVEMENT), due(at(4, 20)))
    }

    @Test
    fun `the review only comes on sundays`() {
        set(GoalPage.REVIEW, 18 * 60, at(4, 6))
        assertEquals(at(10, 18), next(at(4, 19)))
        assertTrue(due(at(5, 19)).isEmpty())
        assertEquals(setOf(GoalPage.REVIEW), due(at(10, 18)))
        assertEquals(at(17, 18), next(at(10, 18, 1)))
    }

    @Test
    fun `turning one off leaves the others`() {
        set(GoalPage.DEVOTIONAL, 7 * 60, at(4, 6))
        set(GoalPage.LEARNING, 19 * 60, at(4, 6))
        set(GoalPage.DEVOTIONAL, null, at(4, 6))
        assertEquals(mapOf(GoalPage.LEARNING to 19 * 60), GoalReminders.times(prefs))
    }

    @Test
    fun `stored nonsense and unknown pages are skipped`() {
        prefs.edit().putString(Constants.PrefsKeys.GOAL_REMINDERS, """{"LEARNING":9999,"SLEEP":60,"REVIEW":60}""").apply()
        assertEquals(mapOf(GoalPage.REVIEW to 60), GoalReminders.times(prefs))
        prefs.edit().putString(Constants.PrefsKeys.GOAL_REMINDERS, "oops").apply()
        assertTrue(GoalReminders.times(prefs).isEmpty())
    }

    @Test
    fun `the shared alarm includes the next reminder`() {
        val alarm = RitualAlarmScheduler.computeNextAlarmMillis(
            prefs, 1_000L, emptyList(), listOf(9_000L), emptyList(), null, nextReminderMillis = 5_000L
        )
        assertEquals(5_000L, alarm)
    }

    // ── Devotional before apps ──

    @Test
    fun `limited apps wait in the morning until today's entry is written`() {
        val store = DevotionalStore(FakeSharedPreferences())
        fun holds(now: Long) = DevotionalFirst.opensAt(prefs, store, now, zone) != null
        prefs.edit().putBoolean(Constants.PrefsKeys.DEVOTIONAL_FIRST_ENABLED, true).apply()
        assertFalse("the devotional itself is off", holds(at(4, 8)))
        prefs.edit().putBoolean(Constants.PrefsKeys.DEVOTIONAL_ENABLED, true).apply()
        assertFalse("still last night", holds(at(4, 3, 59)))
        assertTrue(holds(at(4, 4)))
        assertTrue(holds(at(4, 11, 59)))
        assertEquals("opens at noon anyway", at(4, 12), DevotionalFirst.opensAt(prefs, store, at(4, 8), zone))
        assertFalse(holds(at(4, 12)))
        store.save("20270103", DevotionalEntry("Psalm 1"), "20270104")
        assertTrue("yesterday's doesn't count", holds(at(4, 8)))
        store.save("20270104", DevotionalEntry("Psalm 2"), "20270104")
        assertFalse(holds(at(4, 8)))
        assertTrue(holds(at(5, 8)))
    }
}
