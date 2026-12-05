package com.infinicada.focuspocus

import com.infinicada.focuspocus.limit.PactManager
import com.infinicada.focuspocus.limit.WellApp
import com.infinicada.focuspocus.limit.WellApps
import com.infinicada.focuspocus.limit.WellGroups
import com.infinicada.focuspocus.limit.WellMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WellGroupsTest {

    private lateinit var prefs: FakeSharedPreferences
    private val t0 = 1_000_000_000_000L
    private val min = 60 * 1000L
    private val day = WellApps.REMOVAL_DELAY_MS

    private val tiktok = "com.tiktok"
    private val insta = "com.insta"
    private val youtube = "com.youtube"

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        WellApps.save(prefs, listOf(WellApp(tiktok), WellApp(insta), WellApp(youtube)))
    }

    private fun groupOf(pkg: String) = WellApps.find(prefs, pkg)?.groupId

    // ── Membership ──

    @Test
    fun `joining a full-rate group from no group applies at once`() {
        val feeds = WellGroups.create(prefs, "Feeds", 100)
        assertTrue(WellGroups.requestMembership(prefs, tiktok, feeds.id, t0))
        assertEquals(feeds.id, groupOf(tiktok))
        assertTrue(WellGroups.pendingChanges(prefs).isEmpty())
    }

    @Test
    fun `joining a cheaper group waits a day`() {
        val video = WellGroups.create(prefs, "Video", 50)
        assertFalse(WellGroups.requestMembership(prefs, youtube, video.id, t0))
        assertNull(groupOf(youtube))
        assertEquals(100, WellGroups.ratePercentFor(prefs, youtube))

        WellGroups.applyDue(prefs, t0 + day - 1)
        assertNull(groupOf(youtube))
        assertTrue(WellGroups.applyDue(prefs, t0 + day))
        assertEquals(video.id, groupOf(youtube))
        assertEquals(50, WellGroups.ratePercentFor(prefs, youtube))
    }

    @Test
    fun `leaving or switching groups waits a day and can be called off`() {
        val feeds = WellGroups.create(prefs, "Feeds", 100)
        val other = WellGroups.create(prefs, "Other", 150)
        WellGroups.requestMembership(prefs, tiktok, feeds.id, t0)

        assertFalse(WellGroups.requestMembership(prefs, tiktok, null, t0))
        assertEquals(feeds.id, groupOf(tiktok))
        // Asking for the group it is already in calls the move off.
        assertTrue(WellGroups.requestMembership(prefs, tiktok, feeds.id, t0))
        assertTrue(WellGroups.pendingChanges(prefs).isEmpty())

        assertFalse(WellGroups.requestMembership(prefs, tiktok, other.id, t0))
        WellGroups.applyDue(prefs, t0 + day)
        assertEquals(other.id, groupOf(tiktok))
    }

    @Test
    fun `wellApps applyDueRemovals also applies due group changes`() {
        val video = WellGroups.create(prefs, "Video", 50)
        WellGroups.requestMembership(prefs, youtube, video.id, t0)
        assertTrue(WellApps.applyDueRemovals(prefs, t0 + day))
        assertEquals(video.id, groupOf(youtube))
    }

    @Test
    fun `a queued move is dropped when the app leaves the Well`() {
        val video = WellGroups.create(prefs, "Video", 50)
        WellGroups.requestMembership(prefs, youtube, video.id, t0)
        WellApps.save(prefs, WellApps.load(prefs).filterNot { it.packageName == youtube })
        WellGroups.applyDue(prefs, t0)
        assertTrue(WellGroups.pendingChanges(prefs).isEmpty())
    }

    // ── Rates ──

    @Test
    fun `raising a rate applies at once, lowering it waits`() {
        val feeds = WellGroups.create(prefs, "Feeds", 100)
        assertTrue(WellGroups.requestRate(prefs, feeds.id, 150, t0))
        assertEquals(150, WellGroups.find(prefs, feeds.id)!!.ratePercent)

        assertFalse(WellGroups.requestRate(prefs, feeds.id, 50, t0))
        assertEquals(150, WellGroups.find(prefs, feeds.id)!!.ratePercent)
        assertEquals(50, WellGroups.pendingRates(prefs)[feeds.id]!!.ratePercent)

        // A raise meanwhile drops the queued cut.
        assertTrue(WellGroups.requestRate(prefs, feeds.id, 200, t0))
        assertTrue(WellGroups.pendingRates(prefs).isEmpty())

        WellGroups.requestRate(prefs, feeds.id, 75, t0)
        WellGroups.applyDue(prefs, t0 + day)
        assertEquals(75, WellGroups.find(prefs, feeds.id)!!.ratePercent)
    }

    @Test
    fun `ratePercents covers every Well app`() {
        val feeds = WellGroups.create(prefs, "Feeds", 150)
        WellGroups.requestMembership(prefs, tiktok, feeds.id, t0)
        assertEquals(mapOf(tiktok to 150, insta to 100, youtube to 100), WellGroups.ratePercents(prefs))
    }

    @Test
    fun `odd stored rates snap to an offered one`() {
        assertEquals(50, WellGroups.sanitizeRate(55))
        assertEquals(200, WellGroups.sanitizeRate(9_999))
        assertEquals(25, WellGroups.sanitizeRate(0))
    }

    // ── Deleting ──

    @Test
    fun `a group can be deleted only when nothing is in it or on its way in`() {
        val feeds = WellGroups.create(prefs, "Feeds", 100)
        val video = WellGroups.create(prefs, "Video", 50)
        WellGroups.requestMembership(prefs, tiktok, feeds.id, t0)
        WellGroups.requestMembership(prefs, youtube, video.id, t0)

        assertFalse(WellGroups.delete(prefs, feeds.id))
        assertFalse(WellGroups.delete(prefs, video.id))
        WellGroups.cancelPendingMembership(prefs, youtube)
        assertTrue(WellGroups.delete(prefs, video.id))
        assertNull(WellGroups.find(prefs, video.id))
    }

    // ── Shared cooldown ──

    @Test
    fun `a pact on one app rests its whole group but not other apps`() {
        val feeds = WellGroups.create(prefs, "Feeds", 100)
        WellGroups.requestMembership(prefs, tiktok, feeds.id, t0)
        WellGroups.requestMembership(prefs, insta, feeds.id, t0)
        val pacts = PactManager(prefs)

        pacts.grantAllowance(tiktok, 10, t0)
        pacts.takeLapsedAllowances(t0 + 10 * min)

        assertEquals(t0 + 20 * min, pacts.cooldownUntil(tiktok, t0 + 10 * min))
        assertEquals(t0 + 20 * min, pacts.cooldownUntil(insta, t0 + 10 * min))
        assertNull(pacts.cooldownUntil(youtube, t0 + 10 * min))
        assertEquals(setOf(tiktok, insta), pacts.activeCooldowns(t0 + 10 * min).keys)
    }

    @Test
    fun `joining a group keeps the app's own running cooldown`() {
        val pacts = PactManager(prefs)
        pacts.grantAllowance(tiktok, 10, t0)
        pacts.takeLapsedAllowances(t0 + 10 * min)

        val feeds = WellGroups.create(prefs, "Feeds", 100)
        WellGroups.requestMembership(prefs, tiktok, feeds.id, t0 + 10 * min)
        assertEquals(t0 + 20 * min, pacts.cooldownUntil(tiktok, t0 + 10 * min))
        // Its earlier rest doesn't spill onto the rest of the group.
        WellGroups.requestMembership(prefs, insta, feeds.id, t0 + 10 * min)
        assertNull(pacts.cooldownUntil(insta, t0 + 10 * min))
    }

    // ── Draw rates ──

    @Test
    fun `cost and choices follow the rate`() {
        assertEquals(5 * min, WellMath.costMillis(10, 50))
        assertEquals(20 * min, WellMath.costMillis(10, 200))
        assertEquals(listOf(2, 5), WellMath.limitChoices(listOf(2, 5, 10, 15, 30), 5))
        assertEquals(listOf(2, 5, 10), WellMath.limitChoices(listOf(2, 5, 10, 15, 30), 5, 50))
        assertEquals(listOf(2), WellMath.limitChoices(listOf(2, 5, 10, 15, 30), 5, 200))
    }

    @Test
    fun `an early end refunds at the rate the pact was paid at`() {
        val pacts = PactManager(prefs)
        pacts.grantAllowance(youtube, 30, t0, ratePercent = 50)
        assertEquals(mapOf(youtube to 50), pacts.pactRates())
        val refund = WellMath.refundableMillis(
            revoked = mapOf(youtube to t0 + 30 * min),
            ratePercents = pacts.pactRates(),
            stillRunning = emptyList(),
            now = t0 + 10 * min
        )
        assertEquals(10 * min, refund)

        pacts.takeAllActiveAllowances(t0 + 10 * min)
        assertTrue(pacts.pactRates().isEmpty())
    }
}
