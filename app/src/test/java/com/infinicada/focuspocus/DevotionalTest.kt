package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.ui.screens.goalsToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevotionalTest {

    private val prefs = FakeSharedPreferences()
    private val store = DevotionalStore(prefs)
    private val today = "20270110"

    private fun entry(reading: String, notes: String = "") = DevotionalEntry(reading, notes)
    private fun status(vararg days: String) =
        DevotionalStatus(true, today, days.associateWith { entry("Psalm 23") })

    @Test
    fun `an entry is trimmed, kept and deleted`() {
        assertTrue(store.save(today, entry(" John 3:1-21 ", "Born again\n"), today))
        assertEquals(mapOf(today to entry("John 3:1-21", "Born again")), store.entries())
        store.delete(today)
        assertTrue(store.entries().isEmpty())
    }

    @Test
    fun `nothing written, a day to come and a bad day aren't entries`() {
        assertFalse(store.save(today, entry(" ", "\n"), today))
        assertFalse(store.save("20270111", entry("Mark 1"), today))
        assertFalse(store.save("soon", entry("Mark 1"), today))
        assertTrue(store.entries().isEmpty())
    }

    @Test
    fun `the streak runs through today or yesterday`() {
        assertEquals(3, status("20270108", "20270109", "20270110").streak())
        assertEquals(2, status("20270108", "20270109").streak())
        assertEquals(1, status("20270107", "20270109").streak())
        assertEquals(0, status("20270108").streak())
        assertEquals(0, status().streak())
    }

    @Test
    fun `a streak of years isn't cut short`() {
        assertEquals(900, status(*GoalDays.lastDays(today, 900).toTypedArray()).streak())
    }

    @Test
    fun `days before the first entry weren't missed`() {
        val status = status("20270107", "20270109")
        assertEquals(GoalDayState.UNKNOWN, status.dayState("20270106"))
        assertEquals(GoalDayState.MISSED, status.dayState("20270108"))
        assertEquals(GoalDayState.TODAY_OPEN, status.dayState(today))
    }

    @Test
    fun `the journal is newest first and searches readings and notes`() {
        val status = DevotionalStatus(
            true, today,
            mapOf("20270108" to entry("Romans 8"), today to entry("Psalm 23", "Shepherd"), "20270109" to entry("Mark 1"))
        )
        assertEquals(listOf(today, "20270109", "20270108"), status.journal().map { it.first })
        assertEquals(listOf(today), status.journal(" shepherd ").map { it.first })
        assertEquals(listOf("20270108"), status.journal("romans").map { it.first })
    }

    @Test
    fun `a backup carries the journal and a restore never overwrites an entry`() {
        store.save("20270108", entry("Romans 8", "Old"), today)
        store.save("20270109", entry("Mark 1"), today)
        val main = FakeSharedPreferences()
        val backup = BackupCodec.export(main, 1, journal = store.entries())

        val other = DevotionalStore(FakeSharedPreferences())
        other.save("20270108", entry("Romans 8", "Newer"), today)
        assertTrue(BackupCodec.import(main, backup, journal = other) is BackupCodec.ImportResult.Success)
        assertEquals(
            mapOf("20270108" to entry("Romans 8", "Newer"), "20270109" to entry("Mark 1")),
            other.entries()
        )
    }

    @Test
    fun `a backup without a journal leaves it alone`() {
        val main = FakeSharedPreferences()
        val backup = BackupCodec.export(main, 1)
        assertFalse(backup.contains("journal\":{"))
        store.save(today, entry("Mark 1"), today)
        BackupCodec.import(main, backup, journal = store)
        assertEquals(1, store.entries().size)
    }

    @Test
    fun `home counts the goals in use that apply today`() {
        val key = DayKey.today()
        val movement = MovementStatus(todayKey = key)
        val learning = LearningStatus(key, LearningGoal(true, packages = setOf("a")), metToday = true)
        val on = MovementGoal(enabled = true)
        assertTrue(goalsToday(MovementGoal(), movement, LearningStatus(), DevotionalStatus()).isEmpty())
        assertEquals(
            listOf(false, true, false),
            goalsToday(on, movement, learning, DevotionalStatus(enabled = true)).map { it.done }
        )
        assertNull(
            goalsToday(on, movement.copy(restDayToday = true), LearningStatus(), DevotionalStatus()).firstOrNull()
        )
    }
}
