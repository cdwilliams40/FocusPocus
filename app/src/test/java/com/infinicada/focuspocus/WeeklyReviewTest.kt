package com.infinicada.focuspocus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeeklyReviewTest {

    private val prefs = FakeSharedPreferences()
    private fun status(day: String) = WeeklyReviews.status(prefs, day)

    @Test
    fun `the review opens on sunday and stays until the next one`() {
        assertEquals("20270103", WeeklyReviews.sundayOf("20270109")) // Saturday
        assertEquals("20270110", WeeklyReviews.sundayOf("20270110")) // Sunday
        assertEquals("20270110", WeeklyReviews.sundayOf("20270111"))
        assertEquals("20261227", WeeklyReviews.sundayOf("20270101")) // across the year
    }

    @Test
    fun `a plan lasts the week and shows up in the next review`() {
        WeeklyReviews.save(prefs, "20270103", "  Walk after lunch ")
        assertEquals("Walk after lunch", status("20270106").plan)
        val next = status("20270110")
        assertNull(next.plan)
        assertEquals("Walk after lunch", next.previousPlan)
        assertEquals(listOf("20270103" to "Walk after lunch"), next.earlier)
        assertEquals(emptyList<Pair<String, String>>(), status("20270106").earlier)
    }

    @Test
    fun `an emptied plan is removed and a long one cut`() {
        WeeklyReviews.save(prefs, "20270103", "x".repeat(999))
        assertEquals(WeeklyReviews.MAX_PLAN, status("20270103").plan?.length)
        WeeklyReviews.save(prefs, "20270103", " ")
        assertNull(status("20270103").plan)
    }

    @Test
    fun `a restore adds the backup's plans and keeps this phone's`() {
        WeeklyReviews.save(prefs, "20270103", "from the backup")
        WeeklyReviews.save(prefs, "20261227", "older")
        val backup = BackupCodec.export(prefs, 1)
        val phone = FakeSharedPreferences()
        WeeklyReviews.save(phone, "20270103", "from this phone")
        BackupCodec.import(phone, backup)
        assertEquals(
            mapOf("20270103" to "from this phone", "20261227" to "older"), WeeklyReviews.load(phone)
        )
    }
}
