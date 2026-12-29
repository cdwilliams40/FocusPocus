package com.infinicada.focuspocus

import com.infinicada.focuspocus.movement.GarminFailure
import com.infinicada.focuspocus.movement.MovementStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class DiagnosticsTest {
    private val now = 1_700_000_000_000L
    private val healthy = ProtectionHealth.Status(
        accessibilityEnabled = false,
        usageAccessGranted = true,
        notificationsEnabled = true,
        batteryUnrestricted = true
    )

    private fun report(prefs: FakeSharedPreferences, movement: MovementStatus? = null) = Diagnostics.build(
        prefs, healthy, movement, "2.2.0 (51)", "Test phone", strictMode = false, now = now, zone = ZoneId.of("UTC")
    )

    @Test
    fun `report shows version, permissions, settings and log`() {
        val prefs = FakeSharedPreferences()
        prefs.putInt(Constants.PrefsKeys.WELL_CAPACITY_MINUTES, 30)
        prefs.putLong(Constants.PrefsKeys.FOCUS_END_TIME_MILLIS, now)
        EnforcementLog.record(prefs, EnforcementLog.CAT_SERVICE, "Accessibility service connected", now)

        val text = report(prefs)

        assertTrue("App: 2.2.0 (51)" in text)
        assertTrue("App blocking (accessibility): OFF" in text)
        assertTrue("wellCapacityMinutes: 30" in text)
        assertTrue("focusEndTimeMillis: 2023-11-14 22:13:20" in text)
        assertTrue("2023-11-14 22:13:20 [SERVICE] Accessibility service connected" in text)
        assertFalse("Garmin" in text)
    }

    @Test
    fun `tag ids are hidden everywhere they appear`() {
        val id = "04a1b2c3d4e5f6"
        val prefs = FakeSharedPreferences()
        prefs.putString(Constants.PrefsKeys.NAMED_TAGS, """[{"id":"$id","name":"Desk tag"}]""")
        prefs.putString(
            Constants.PrefsKeys.SCHEDULES,
            """[{"id":"s1","name":"Morning work","unbindingTalismanId":"$id"}]"""
        )
        prefs.putString(Constants.PrefsKeys.ACTIVE_TALISMAN_ID, "0badf00d")

        val text = report(prefs)

        assertFalse(id in text)
        assertFalse("0badf00d" in text)
        assertTrue("Desk tag" in text)
        assertTrue(""""unbindingTalismanId":"tag-1"""" in text)
    }

    @Test
    fun `history and unknown keys stay out`() {
        val prefs = FakeSharedPreferences()
        for (key in listOf(
            Constants.PrefsKeys.FOCUS_SESSIONS, Constants.PrefsKeys.BLOCK_EVENTS,
            Constants.PrefsKeys.APP_OPEN_STATS, Constants.PrefsKeys.MANA_HISTORY,
            Constants.PrefsKeys.WELL_HISTORY, Constants.PrefsKeys.AUTO_BACKUP_TREE_URI, "someNewKey"
        )) prefs.putString(key, "PRIVATE")

        assertFalse("PRIVATE" in report(prefs))
    }

    @Test
    fun `Garmin section says what went wrong but not the figures`() {
        val text = report(
            FakeSharedPreferences(),
            MovementStatus(connected = true, failure = GarminFailure.KEY_REJECTED, lastSuccessMillis = now)
        )
        assertTrue("Last problem: KEY_REJECTED" in text)
        assertTrue("Last answer: 2023-11-14 22:13:20" in text)
        assertFalse("steps" in text.lowercase())
    }
}
