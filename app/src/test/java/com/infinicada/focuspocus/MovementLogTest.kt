package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.limit.WellSettings
import com.infinicada.focuspocus.movement.GarminClient
import com.infinicada.focuspocus.movement.GarminFailure
import com.infinicada.focuspocus.movement.HttpReply
import com.infinicada.focuspocus.movement.HttpTransport
import com.infinicada.focuspocus.movement.MovementDay
import com.infinicada.focuspocus.movement.MovementLog
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementStore
import com.infinicada.focuspocus.movement.MovementSync
import com.infinicada.focuspocus.movement.MovementWorkout
import com.infinicada.focuspocus.movement.SecretBox
import com.infinicada.focuspocus.movement.SyncReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class MovementLogTest {
    private val now = System.currentTimeMillis()
    private val today = DayKey.of(now)
    private val goal = MovementGoal(enabled = true, steps = 6_000, workoutMinutes = 20)
    private fun ago(days: Int) = GoalDays.lastDays(today, days + 1).first()
    private fun iso(days: Int) = RestDays.parse(ago(days)).toString()

    // ── The log's own rules ──

    @Test
    fun `days are oldest first and end today`() {
        assertEquals(listOf("20260227", "20260228", "20260301"), GoalDays.lastDays("20260301", 3))
    }

    @Test
    fun `a day is judged by its own goal, and stays met`() {
        assertTrue(MovementDay(steps = 5_000, goalSteps = 4_000, goalWorkoutMinutes = 20).isMet(goal))
        assertFalse(MovementDay(steps = 7_000, goalSteps = 9_000, goalWorkoutMinutes = 20).isMet(goal))
        assertTrue(MovementDay(steps = 100, goalSteps = 9_000, goalWorkoutMinutes = 20, met = true).isMet(goal))
        // From before there was a goal: today's goal is the yardstick.
        assertTrue(MovementDay(workoutMinutes = 25).isMet(goal))
        assertFalse(MovementDay(steps = 5_999).isMet(goal))
    }

    @Test
    fun `a streak skips rest days and an open today, and ends at a missed or unknown day`() {
        val met = MovementDay(steps = 8_000)
        val log = MovementLog(mapOf(ago(1) to met, ago(3) to met, ago(4) to met, ago(5) to MovementDay(100), ago(6) to met))
        assertEquals(3, log.streak(today, goal, restDays = setOf(ago(2)), metToday = false))
        assertEquals(4, log.streak(today, goal, restDays = setOf(ago(2)), metToday = true))
        assertEquals(1, log.streak(today, goal, restDays = emptySet(), metToday = false))
        assertEquals(0, MovementLog().streak(today, goal, emptySet(), metToday = false))
        assertEquals(GoalDayState.UNKNOWN, log.state(ago(2), today, goal, emptySet(), false))
        assertEquals(GoalDayState.MISSED, log.state(ago(5), today, goal, emptySet(), false))
    }

    @Test
    fun `the average leaves out today and days without data`() {
        val log = MovementLog(mapOf(today to MovementDay(10), ago(1) to MovementDay(4_000), ago(3) to MovementDay(8_000)))
        assertEquals(6_000, log.averageSteps(GoalDays.lastDays(today, 7), today))
        assertNull(MovementLog().averageSteps(GoalDays.lastDays(today, 7), today))
    }

    // ── Reading it from Garmin ──

    private object ReversingBox : SecretBox {
        override fun seal(plain: String) = plain.reversed()
        override fun open(sealed: String) = sealed.reversed()
    }

    private class Listed(val id: Long, val daysAgo: Int, val minutes: Int, val manual: Boolean?, val type: String = "running")

    private inner class FakeGarmin : HttpTransport {
        val steps = mutableMapOf<String, Int>()
        val activities = mutableListOf<Listed>()
        var lookups = 0
        var rangeReply: HttpReply? = null

        override fun send(method: String, path: String, authorization: String): HttpReply = when {
            path.endsWith("/token") -> {
                val payload = """{"exp":${(now + 86_400_000L) / 1000}}"""
                HttpReply(200, "h." + Base64.getUrlEncoder().encodeToString(payload.toByteArray()) + ".s")
            }
            "/steps/daily/" in path -> {
                val (from, to) = path.substringAfter("/daily/").split('/')
                if (from != to) assertEquals(iso(MovementLog.FETCH_DAYS - 1) to iso(0), from to to)
                rangeReply?.takeIf { from != to } ?: HttpReply(
                    200,
                    steps.filterKeys { it in from..to }.entries
                        .joinToString(",", "[", "]") { """{"calendarDate":"${it.key}","totalSteps":${it.value}}""" }
                )
            }
            "/usersummary/daily?" in path -> HttpReply(204, "")
            "/activities?" in path -> {
                val from = path.substringAfter("startDate=").take(10)
                HttpReply(
                    200,
                    activities.filter { iso(it.daysAgo) >= from }.joinToString(",", "[", "]") {
                        """{"activityId":${it.id},"activityName":"Run ${it.id}","startTimeLocal":"${iso(it.daysAgo)} 07:00:00",
                            "duration":${it.minutes * 60}.0,"activityType":{"typeKey":"${it.type}"}}"""
                    }
                )
            }
            else -> {
                lookups++
                val manual = activities.first { it.id == path.substringAfterLast('/').toLong() }.manual
                HttpReply(200, """{"metadataDTO":{"manualActivity":$manual}}""")
            }
        }
    }

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var store: MovementStore
    private lateinit var garmin: FakeGarmin
    private lateinit var sync: MovementSync

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        ManaWell.requestSettings(prefs, WellSettings(enabled = true), now)
        ManaWell.updateMovementGoal(prefs, goal, now)
        store = MovementStore(FakeSharedPreferences(), ReversingBox)
        store.saveKey("test-key-123456", now + 90 * MovementStatus.DAY_MS)
        garmin = FakeGarmin()
        sync = MovementSync(prefs, store, GarminClient(garmin))
    }

    private fun check(at: Long = now, force: Boolean = false) {
        sync.run(at, today, everything = true)
        sync.runLog(at, today, force)
    }

    @Test
    fun `past weeks are filled in from Garmin`() {
        garmin.steps += mapOf(iso(0) to 1_000, iso(1) to 7_000, iso(2) to 300)
        garmin.activities += listOf(
            Listed(1, 2, 30, manual = false), Listed(2, 3, 45, manual = true), Listed(3, 0, 5, manual = null),
            Listed(4, 1, 10, manual = false, type = "breathwork")
        )
        check()

        val status = sync.status(today)
        assertEquals(7_000, status.log.days[ago(1)]?.steps)
        assertEquals(MovementDay(steps = 300, workoutMinutes = 30), status.log.days[ago(2)])
        assertNull("a typed-in workout makes no day", status.log.days[ago(3)])
        assertEquals(1_000, status.progress.steps)
        assertEquals(5, status.progress.workoutMinutes)
        assertEquals(2, status.streak(goal))
        assertEquals(
            listOf(
                MovementWorkout(3, today, "Run 3", 5, false),
                MovementWorkout(1, ago(2), "Run 1", 30, false),
                MovementWorkout(2, ago(3), "Run 2", 45, true)
            ),
            status.log.workouts
        )
    }

    @Test
    fun `figures keep growing after the goal is met, but only while someone looks`() {
        garmin.steps[iso(0)] = 6_500
        check()
        assertTrue(sync.status(today).goalMetToday)
        assertFalse(sync.isDue(SyncReason.OPENED, now + 3_600_000L, today))
        assertFalse(sync.isDue(SyncReason.VIEWED, now + 4 * 60_000L, today))
        assertTrue(sync.isDue(SyncReason.VIEWED, now + 6 * 60_000L, today))

        garmin.steps[iso(0)] = 9_000
        check(now + 1)
        assertEquals(9_000, sync.status(today).log.days[today]?.steps)
        assertEquals(true, sync.status(today).log.days[today]?.met)
    }

    @Test
    fun `past days are read again only when due or asked`() {
        check()
        garmin.steps[iso(1)] = 5_000
        check(now + 1)
        assertNull(sync.status(today).log.days[ago(1)])
        check(now + 2, force = true)
        assertEquals(5_000, sync.status(today).log.days[ago(1)]?.steps)
    }

    @Test
    fun `workouts are looked up once each, and many of them over several checks`() {
        garmin.activities += (1L..35L).map { Listed(it, 5, 1, manual = false) }
        check()
        assertEquals(30, garmin.lookups)
        assertEquals(30, sync.status(today).log.days[ago(5)]?.workoutMinutes)
        check(now + 1)
        assertEquals(35, garmin.lookups)
        assertEquals(35, sync.status(today).log.days[ago(5)]?.workoutMinutes)
        check(now + 2, force = true)
        assertEquals(35, garmin.lookups)
    }

    @Test
    fun `trouble with past days doesn't hide today, but rate limits are respected`() {
        garmin.steps[iso(0)] = 2_000
        garmin.rangeReply = HttpReply(500, "")
        check()
        assertEquals(2_000, sync.status(today).progress.steps)
        assertNull(sync.status(today).failure)

        garmin.rangeReply = HttpReply(429, "")
        check(now + 1)
        assertEquals(GarminFailure.RATE_LIMITED, sync.status(today).failure)
        assertFalse(sync.isDue(SyncReason.VIEWED, now + 30 * 60_000L, today))
    }

    @Test
    fun `removing the key forgets the past days`() {
        garmin.steps[iso(1)] = 7_000
        check()
        store.removeKey()
        assertEquals(MovementLog(), sync.status(today).log)
    }
}
