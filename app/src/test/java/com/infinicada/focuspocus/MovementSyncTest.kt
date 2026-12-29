package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.limit.WellSettings
import com.infinicada.focuspocus.movement.GarminClient
import com.infinicada.focuspocus.movement.GarminFailure
import com.infinicada.focuspocus.movement.HttpReply
import com.infinicada.focuspocus.movement.HttpTransport
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementStore
import com.infinicada.focuspocus.movement.MovementSync
import com.infinicada.focuspocus.movement.SecretBox
import com.infinicada.focuspocus.movement.SyncReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class MovementSyncTest {

    private val today = DayKey.today()
    private val iso = RestDays.parse(today).toString()
    private val now = System.currentTimeMillis()
    private val apiKey = "test-key-123456"

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var garminPrefs: FakeSharedPreferences
    private lateinit var store: MovementStore
    private lateinit var garmin: FakeGarmin
    private lateinit var sync: MovementSync

    private object ReversingBox : SecretBox {
        override fun seal(plain: String) = plain.reversed()
        override fun open(sealed: String) = sealed.reversed()
    }

    private inner class FakeGarmin : HttpTransport {
        val calls = mutableListOf<String>()
        var steps: HttpReply = HttpReply(200, stepsBody(0))
        var activities: HttpReply = HttpReply(200, "[]")
        val details = mutableMapOf<Long, HttpReply>()
        var tokenReply: () -> HttpReply = { HttpReply(200, jwt(now + 24 * 3_600_000L, tokens)) }
        var tokens = 0
        var summary = HttpReply(204, "")
        var refusedTokens = 0
        var offline = false

        override fun send(method: String, path: String, authorization: String): HttpReply {
            calls += "$method ${path.substringBefore('?')}"
            if (offline) throw java.io.IOException("no route")
            if (path.endsWith("/token")) {
                assertEquals("POST", method)
                assertEquals("ApiKey $apiKey", authorization)
                tokens++
                return tokenReply()
            }
            assertEquals("GET", method)
            assertTrue(authorization.startsWith("Bearer "))
            if (refusedTokens > 0) {
                refusedTokens--
                return HttpReply(401, "")
            }
            return when {
                path == "/usersummary-service/stats/steps/daily/$iso/$iso" -> steps
                path == "/usersummary-service/usersummary/daily?calendarDate=$iso" -> summary
                path.startsWith("/activitylist-service/activities/search/activities?") -> {
                    assertTrue(path.contains("startDate=$iso&endDate=$iso"))
                    activities
                }
                path.startsWith("/activity-service/activity/") ->
                    details.getValue(path.substringAfterLast('/').toLong())
                else -> error("unexpected path $path")
            }
        }
    }

    private fun jwt(expiresAt: Long, n: Int = 1): String {
        val payload = """{"exp":${expiresAt / 1000},"n":$n}"""
        return "h." + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray()) + ".s"
    }

    private fun stepsBody(steps: Int) =
        """[{"calendarDate":"$iso","totalSteps":$steps,"totalDistance":100,"stepGoal":7000}]"""

    private fun activity(id: Long, minutes: Int, type: String = "running") =
        """{"activityId":$id,"startTimeLocal":"$iso 07:00:00","duration":${minutes * 60}.93,
            "activityType":{"typeId":1,"typeKey":"$type","parentTypeId":17}}"""

    private fun detail(manual: Boolean?) =
        HttpReply(200, """{"activityId":1,"metadataDTO":{"manualActivity":$manual}}""")

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        ManaWell.requestSettings(prefs, WellSettings(enabled = true), now)
        ManaWell.updateMovementGoal(prefs, MovementGoal(enabled = true), now)
        garminPrefs = FakeSharedPreferences()
        store = MovementStore(garminPrefs, ReversingBox)
        store.saveKey(apiKey, now + 90 * MovementStatus.DAY_MS)
        garmin = FakeGarmin()
        sync = MovementSync(prefs, store, GarminClient(garmin))
    }

    private fun met() = sync.status().goalMetToday

    @Test
    fun `enough steps meet the goal without looking at workouts`() {
        garmin.steps = HttpReply(200, stepsBody(6_100))
        sync.run()

        assertTrue(met())
        assertEquals(6_100, sync.status().progress.steps)
        assertTrue(garmin.calls.none { "activit" in it })
        assertNull(sync.status().failure)
        // Met for the day: Garmin isn't asked again.
        assertFalse(sync.isDue(SyncReason.BACKGROUND, now + 3_600_000L, today))
    }

    @Test
    fun `recorded workouts add up and hand-typed ones don't count`() {
        garmin.activities = HttpReply(200, "[${activity(1, 12)},${activity(2, 60)},${activity(3, 5)}]")
        garmin.details += mapOf(1L to detail(false), 2L to detail(true), 3L to detail(null))
        sync.run()
        assertFalse(met())
        assertEquals(17, sync.status().progress.workoutMinutes)

        garmin.activities = HttpReply(200, "[${activity(1, 12)},${activity(2, 60)},${activity(3, 5)},${activity(4, 10)}]")
        garmin.details[4L] = detail(false)
        garmin.calls.clear()
        sync.run()
        assertTrue(met())
        // Only the new one is looked up.
        assertEquals(listOf("GET /activity-service/activity/4"), garmin.calls.filter { "activity-service" in it })
    }

    @Test
    fun `breathing exercises aren't movement`() {
        garmin.activities = HttpReply(200, "[${activity(1, 30, "breathwork")}]")
        sync.run()
        assertFalse(met())
    }

    @Test
    fun `steps are kept when the workouts can't be read`() {
        garmin.steps = HttpReply(200, stepsBody(4_000))
        garmin.activities = HttpReply(500, "")
        sync.run()
        assertEquals(4_000, sync.status().progress.steps)
        assertEquals(GarminFailure.UNEXPECTED, sync.status().failure)
    }

    @Test
    fun `one unreadable activity doesn't hide the others and is retried`() {
        garmin.activities = HttpReply(200, "[${activity(1, 15)},${activity(2, 25)}]")
        garmin.details += mapOf(1L to detail(false), 2L to HttpReply(403, ""))
        sync.run()
        assertEquals(15, sync.status().progress.workoutMinutes)
        garmin.details[2L] = detail(false)
        sync.run()
        assertTrue(met())
    }

    @Test
    fun `an empty day is zero, not a failure`() {
        garmin.steps = HttpReply(204, "")
        sync.run()
        assertEquals(0, sync.status().progress.steps)
        assertNull(sync.status().failure)
    }

    @Test
    fun `the higher of Garmin's two step counts is used`() {
        garmin.steps = HttpReply(200, stepsBody(1_200))
        garmin.summary = HttpReply(200, """{"totalSteps":6300,"lastSyncTimestampGMT":"2026-12-29T17:20:11.0"}""")
        sync.run()
        assertEquals(6_300, sync.status().progress.steps)
        assertTrue(met())
        assertEquals(java.time.Instant.parse("2026-12-29T17:20:11Z").toEpochMilli(), sync.status().watchSyncedMillis)

        garmin.summary = HttpReply(200, """{"totalSteps":null,"lastSyncTimestampGMT":"soon"}""")
        sync.run()
        assertEquals(6_300, sync.status().progress.steps)
        assertNull(sync.status().failure)
    }

    @Test
    fun `an unreadable summary doesn't stop the check`() {
        garmin.steps = HttpReply(200, stepsBody(2_000))
        garmin.activities = HttpReply(200, "[${activity(1, 25)}]")
        garmin.details[1L] = detail(false)
        listOf(HttpReply(404, ""), HttpReply(200, "<html>")).forEach { reply ->
            garmin.summary = reply
            sync.run()
            assertEquals(2_000, sync.status().progress.steps)
            assertTrue(met())
            assertNull(sync.status().failure)
        }
    }

    @Test
    fun `offline never meets the goal and keeps what was known`() {
        garmin.steps = HttpReply(200, stepsBody(3_000))
        sync.run()
        garmin.offline = true
        sync.run()
        assertFalse(met())
        assertEquals(GarminFailure.OFFLINE, sync.status().failure)
        assertEquals(3_000, sync.status().progress.steps)
    }

    @Test
    fun `the token is reused, and replaced once when refused`() {
        sync.run()
        sync.run()
        assertEquals(1, garmin.tokens)

        garmin.refusedTokens = 1
        sync.run()
        assertEquals(2, garmin.tokens)
        assertNull(sync.status().failure)
    }

    @Test
    fun `an old token is swapped before use`() {
        garmin.tokenReply = { HttpReply(200, jwt(now + 60_000L)) }
        sync.run()
        sync.run()
        assertEquals(2, garmin.tokens)
    }

    @Test
    fun `a refused key is reported and not retried for an hour`() {
        garmin.tokenReply = { HttpReply(401, "") }
        sync.run(now, today)
        assertEquals(GarminFailure.KEY_REJECTED, sync.status().failure)
        assertFalse(sync.isDue(SyncReason.OPENED, now + 30 * 60_000L, today))
        assertTrue(sync.isDue(SyncReason.OPENED, now + 61 * 60_000L, today))
        assertTrue(sync.isDue(SyncReason.ASKED, now, today))
    }

    @Test
    fun `a nonsense token reply is a failure, not a crash`() {
        listOf("", "<html>", "a.b.c").forEach { body ->
            garmin.tokenReply = { HttpReply(200, body) }
            sync.run()
            assertEquals(GarminFailure.UNEXPECTED, sync.status().failure)
        }
    }

    @Test
    fun `checks are spaced out, and skipped when nothing depends on them`() {
        sync.run(now, today)
        assertFalse(sync.isDue(SyncReason.OPENED, now + 60_000L, today))
        assertTrue(sync.isDue(SyncReason.OPENED, now + 4 * 60_000L, today))
        assertFalse(sync.isDue(SyncReason.BACKGROUND, now + 4 * 60_000L, today))

        val tomorrow = RestDays.plannableFrom(today).first()
        ManaWell.addRestDay(prefs, tomorrow)
        assertFalse(sync.isDue(SyncReason.BACKGROUND, now + 86_400_000L, tomorrow))

        store.removeKey()
        assertFalse(sync.isDue(SyncReason.ASKED, now, today))
    }

    @Test
    fun `the key and token are only stored sealed`() {
        sync.run()
        val token = store.token()!!.value
        val saved = garminPrefs.all.values.map { it.toString() }
        assertTrue(saved.none { apiKey in it || token in it })
        assertFalse(store.token().toString().contains(token))
        assertTrue(prefs.all.values.none { apiKey in it.toString() })
    }

    @Test
    fun `keys are cleaned and junk is turned away`() {
        assertEquals("abc.def-123", GarminClient.cleanKey("  abc.def-123\n"))
        assertNull(GarminClient.cleanKey(""))
        assertNull(GarminClient.cleanKey("two words here"))
        assertNull(GarminClient.cleanKey("line\nbreak-inside"))
    }

    @Test
    fun `an expiring key warns in its last week`() {
        fun left(days: Double) =
            MovementStatus(connected = true, keyExpiresAtMillis = now + (days * MovementStatus.DAY_MS).toLong())
                .keyDaysLeftIfSoon(now)
        assertNull(left(8.0))
        assertEquals(6, left(6.5))
        assertEquals(0, left(0.5))
        assertEquals(0, left(-3.0))
    }
}
