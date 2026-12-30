package com.infinicada.focuspocus

import android.app.usage.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageStatsHelperTest {

    // --- aggregateForegroundTime ---

    private val windowStart = 1_000_000L
    private val windowEnd = windowStart + 60 * 60_000L // one hour window

    private fun resumed(pkg: String, t: Long) =
        ForegroundEvent(pkg, UsageEvents.Event.ACTIVITY_RESUMED, t)

    private fun paused(pkg: String, t: Long) =
        ForegroundEvent(pkg, UsageEvents.Event.ACTIVITY_PAUSED, t)

    private fun stopped(pkg: String, t: Long) =
        ForegroundEvent(pkg, UsageEvents.Event.ACTIVITY_STOPPED, t)

    private fun shutdown(t: Long) =
        ForegroundEvent("", UsageEvents.Event.DEVICE_SHUTDOWN, t)

    @Test
    fun aggregate_resumePausePair_countsSessionDuration() {
        val events = listOf(
            resumed("com.app", windowStart + 5_000),
            paused("com.app", windowStart + 65_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(60_000L, totals["com.app"])
    }

    @Test
    fun aggregate_multipleSessions_accumulate() {
        val events = listOf(
            resumed("com.app", windowStart + 1_000),
            paused("com.app", windowStart + 11_000),
            resumed("com.app", windowStart + 20_000),
            paused("com.app", windowStart + 50_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(40_000L, totals["com.app"])
    }

    @Test
    fun aggregate_stillForegroundAtEnd_countsUpToWindowEnd() {
        val events = listOf(resumed("com.app", windowEnd - 120_000))
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(120_000L, totals["com.app"])
    }

    @Test
    fun aggregate_pauseWithoutResume_countsFromWindowStart() {
        // App was in the foreground when the window began (e.g. in use at midnight).
        val events = listOf(paused("com.app", windowStart + 30_000))
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(30_000L, totals["com.app"])
    }

    @Test
    fun aggregate_preWindowResume_countsFromWindowStart() {
        // App resumed before the window (supplied by the query lookback) and never
        // paused: it was foreground across the whole window despite producing no
        // event inside it (e.g. a video app held open across midnight).
        val events = listOf(resumed("com.app", windowStart - 60_000))
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(windowEnd - windowStart, totals["com.app"])
    }

    @Test
    fun aggregate_preWindowSession_contributesNothing() {
        // A resume/pause pair entirely before the window must not leak time in.
        val events = listOf(
            resumed("com.app", windowStart - 120_000),
            paused("com.app", windowStart - 60_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(0L, totals["com.app"] ?: 0L)
    }

    @Test
    fun aggregate_stopWithoutResume_isIgnored() {
        // App left the foreground before the window; only its late STOPPED landed inside.
        val events = listOf(stopped("com.app", windowStart + 30_000))
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertFalse(totals.containsKey("com.app"))
    }

    @Test
    fun aggregate_pauseAfterStop_doesNotDoubleCount() {
        val events = listOf(
            resumed("com.app", windowStart + 1_000),
            stopped("com.app", windowStart + 11_000),
            paused("com.app", windowStart + 12_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(10_000L, totals["com.app"])
    }

    @Test
    fun aggregate_duplicateResumes_keepEarliestStart() {
        // Two activities of one app resuming back to back must not restart the session.
        val events = listOf(
            resumed("com.app", windowStart + 1_000),
            resumed("com.app", windowStart + 5_000),
            paused("com.app", windowStart + 11_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(10_000L, totals["com.app"])
    }

    @Test
    fun aggregate_deviceShutdown_closesOpenSessions() {
        val events = listOf(
            resumed("com.app", windowStart + 1_000),
            shutdown(windowStart + 31_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(30_000L, totals["com.app"])
    }

    @Test
    fun aggregate_eventsAfterWindowEnd_areIgnored() {
        val events = listOf(
            resumed("com.app", windowStart + 1_000),
            paused("com.app", windowStart + 11_000),
            resumed("com.other", windowEnd + 1_000),
            paused("com.other", windowEnd + 60_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(10_000L, totals["com.app"])
        assertFalse(totals.containsKey("com.other"))
    }

    private fun event(type: Int, activity: String, seconds: Int) =
        ForegroundEvent("com.app", type, windowStart + seconds * 1_000L, activity)

    private fun total(vararg events: ForegroundEvent) =
        UsageStatsHelper.aggregateForegroundTime(events.toList(), windowStart, windowEnd)["com.app"]

    @Test
    fun aggregate_lateStopOfThePreviousScreen_keepsCounting() {
        // What Android reports for splash -> main -> lesson: each screen's stop
        // arrives after the next one has already resumed.
        assertEquals(
            600_000L,
            total(
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Splash", 0),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Splash", 2),
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Main", 2),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Splash", 3),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Main", 30),
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Lesson", 30),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Main", 31),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Lesson", 600),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Lesson", 601)
            )
        )
    }

    @Test
    fun aggregate_lateStopOfTheSameKindOfScreen_keepsCounting() {
        // One lesson after another: both screens have the same name.
        assertEquals(
            600_000L,
            total(
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Lesson", 0),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Lesson", 300),
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Lesson", 300),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Lesson", 301),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Lesson", 600),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Lesson", 601)
            )
        )
    }

    @Test
    fun aggregate_crashWithoutAPause_endsTheSession() {
        // An earlier pause that was resumed from must not swallow this stop.
        assertEquals(
            60_000L,
            total(
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Main", 0),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Main", 20),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Main", 21),
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Main", 30),
                event(UsageEvents.Event.ACTIVITY_STOPPED, "Main", 70)
            )
        )
    }

    @Test
    fun aggregate_twoScreensOpenAtOnce_countOnce() {
        assertEquals(
            90_000L,
            total(
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Left", 0),
                event(UsageEvents.Event.ACTIVITY_RESUMED, "Right", 10),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Left", 40),
                event(UsageEvents.Event.ACTIVITY_PAUSED, "Right", 90)
            )
        )
    }

    @Test
    fun aggregate_independentPackages_trackedSeparately() {
        val events = listOf(
            resumed("com.a", windowStart + 1_000),
            paused("com.a", windowStart + 11_000),
            resumed("com.b", windowStart + 11_000),
            paused("com.b", windowStart + 41_000)
        )
        val totals = UsageStatsHelper.aggregateForegroundTime(events, windowStart, windowEnd)
        assertEquals(10_000L, totals["com.a"])
        assertEquals(30_000L, totals["com.b"])
    }

    @Test
    fun aggregate_emptyEvents_returnsEmptyMap() {
        val totals = UsageStatsHelper.aggregateForegroundTime(emptyList(), windowStart, windowEnd)
        assertTrue(totals.isEmpty())
    }

    // --- lastResumedPackage ---

    @Test
    fun lastResumed_returnsThePackageOfTheLatestResume() {
        // Blocked app closed, launcher and block screen come up, user goes back in.
        val events = listOf(
            resumed("com.example.launcher", 1_000),
            resumed("com.infinicada.focuspocus", 1_100),
            resumed("com.example.feed", 2_050)
        )
        assertEquals("com.example.feed", UsageStatsHelper.lastResumedPackage(events))
    }

    @Test
    fun lastResumed_ignoresPausesAndStops() {
        val events = listOf(
            resumed("com.example.launcher", 1_000),
            paused("com.example.feed", 1_010),
            stopped("com.example.feed", 1_500)
        )
        assertEquals("com.example.launcher", UsageStatsHelper.lastResumedPackage(events))
    }

    @Test
    fun lastResumed_isNullWithoutAResume() {
        assertNull(UsageStatsHelper.lastResumedPackage(emptyList()))
        assertNull(UsageStatsHelper.lastResumedPackage(listOf(paused("com.example.feed", 1_000))))
    }
}
