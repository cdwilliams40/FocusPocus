package com.infinicada.focuspocus.limit

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.infinicada.focuspocus.AppJson
import com.infinicada.focuspocus.Constants
import com.infinicada.focuspocus.PrefsHelper
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.UUID

/**
 * A set of Well apps that scratch the same itch. Its apps share one
 * cooldown, so hopping from one to the next doesn't dodge the rest, and a
 * pact on any of them draws [ratePercent] of its length from the Well.
 */
@Serializable
data class WellGroup(
    val id: String,
    val name: String,
    val ratePercent: Int = WellGroups.DEFAULT_RATE_PERCENT
)

/**
 * A queued change that loosens the Well, applied at [appliesAtMillis].
 * With [packageName]: that app moves to [groupId] (null = no group).
 * Without it: group [groupId]'s rate drops to [ratePercent].
 */
@Serializable
data class WellGroupChange(
    val appliesAtMillis: Long,
    val packageName: String? = null,
    val groupId: String? = null,
    val ratePercent: Int? = null
) {
    val isMembership: Boolean get() = packageName != null
}

/**
 * Well app groups. Stricter changes apply at once; anything that loosens
 * the Well waits [WellApps.REMOVAL_DELAY_MS] and can be called off until
 * then:
 *  - raising a group's rate is immediate, lowering it waits;
 *  - an ungrouped app joining a group that draws at least the full rate is
 *    immediate (it only gains cooldown partners); leaving a group, switching
 *    groups or joining a cheaper one waits;
 *  - a group can be deleted only once no app is in it or on its way in.
 */
object WellGroups {
    private const val TAG = "WellGroups"
    const val DEFAULT_RATE_PERCENT = 100
    const val MAX_NAME_LENGTH = 40

    /** Draw rates offered for a group, as a percentage of the pact's length. */
    val RATE_CHOICES = listOf(25, 50, 75, 100, 150, 200)

    private const val GROUP_KEY_PREFIX = "group:"

    // ── Groups ──

    fun load(prefs: SharedPreferences): List<WellGroup> =
        (PrefsHelper.loadListLenient<WellGroup>(prefs, Constants.PrefsKeys.WELL_GROUPS) ?: emptyList())
            .distinctBy { it.id }
            .map { it.copy(ratePercent = sanitizeRate(it.ratePercent)) }

    fun save(prefs: SharedPreferences, groups: List<WellGroup>) {
        prefs.edit {
            if (groups.isEmpty()) remove(Constants.PrefsKeys.WELL_GROUPS)
            else putString(Constants.PrefsKeys.WELL_GROUPS, AppJson.json.encodeToString(groups.distinctBy { it.id }))
        }
    }

    fun find(prefs: SharedPreferences, groupId: String?): WellGroup? =
        groupId?.let { id -> load(prefs).firstOrNull { it.id == id } }

    /** The group [packageName] is in right now, if any. */
    fun groupOf(prefs: SharedPreferences, packageName: String): WellGroup? =
        find(prefs, WellApps.find(prefs, packageName)?.groupId)

    /** What a pact on [packageName] draws from the Well, as a percentage of its length. */
    fun ratePercentFor(prefs: SharedPreferences, packageName: String): Int =
        groupOf(prefs, packageName)?.ratePercent ?: DEFAULT_RATE_PERCENT

    /** Draw rate of every Well app: package -> percent. */
    fun ratePercents(prefs: SharedPreferences): Map<String, Int> {
        val rates = load(prefs).associate { it.id to it.ratePercent }
        return WellApps.load(prefs).associate { app ->
            app.packageName to (app.groupId?.let { rates[it] } ?: DEFAULT_RATE_PERCENT)
        }
    }

    /** The cooldown slot a group's apps share. */
    fun cooldownKey(groupId: String): String = GROUP_KEY_PREFIX + groupId

    fun create(prefs: SharedPreferences, name: String, ratePercent: Int): WellGroup {
        // An empty group loosens nothing: any rate is fine until apps join.
        val group = WellGroup(
            id = UUID.randomUUID().toString(),
            name = sanitizeName(name),
            ratePercent = sanitizeRate(ratePercent)
        )
        save(prefs, load(prefs) + group)
        return group
    }

    fun rename(prefs: SharedPreferences, groupId: String, name: String) {
        save(prefs, load(prefs).map { if (it.id == groupId) it.copy(name = sanitizeName(name)) else it })
    }

    /** False — and nothing changes — while any app is in the group or on its way in. */
    fun delete(prefs: SharedPreferences, groupId: String): Boolean {
        val inUse = WellApps.load(prefs).any { it.groupId == groupId } ||
            pendingChanges(prefs).any { it.isMembership && it.groupId == groupId }
        if (inUse) return false
        save(prefs, load(prefs).filterNot { it.id == groupId })
        savePending(prefs, pendingChanges(prefs).filterNot { !it.isMembership && it.groupId == groupId })
        return true
    }

    /**
     * Sets [groupId]'s draw rate. A higher rate applies at once (and drops
     * any queued cut); a lower one is queued. True when it applied now.
     */
    fun requestRate(
        prefs: SharedPreferences,
        groupId: String,
        ratePercent: Int,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val group = find(prefs, groupId) ?: return false
        val rate = sanitizeRate(ratePercent)
        val others = pendingChanges(prefs).filterNot { !it.isMembership && it.groupId == groupId }
        if (rate >= group.ratePercent) {
            save(prefs, load(prefs).map { if (it.id == groupId) it.copy(ratePercent = rate) else it })
            savePending(prefs, others)
            return true
        }
        savePending(
            prefs,
            others + WellGroupChange(now + WellApps.REMOVAL_DELAY_MS, groupId = groupId, ratePercent = rate)
        )
        return false
    }

    /**
     * Moves [packageName] to [groupId] (null = no group). Applies at once
     * only when that is stricter in every way; otherwise it is queued.
     * Asking for the group the app is already in calls off a queued move.
     * True when it applied now.
     */
    fun requestMembership(
        prefs: SharedPreferences,
        packageName: String,
        groupId: String?,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val app = WellApps.find(prefs, packageName) ?: return false
        val target = groupId?.let { find(prefs, it) ?: return false }
        val others = pendingChanges(prefs).filterNot { it.packageName == packageName }
        val current = find(prefs, app.groupId)
        if (target?.id == current?.id) {
            savePending(prefs, others)
            return true
        }
        val stricter = current == null && target != null && target.ratePercent >= DEFAULT_RATE_PERCENT
        if (stricter) {
            WellApps.setGroup(prefs, packageName, target!!.id)
            savePending(prefs, others)
            return true
        }
        savePending(
            prefs,
            others + WellGroupChange(now + WellApps.REMOVAL_DELAY_MS, packageName = packageName, groupId = target?.id)
        )
        return false
    }

    // ── Queued loosening ──

    fun pendingChanges(prefs: SharedPreferences): List<WellGroupChange> =
        PrefsHelper.loadListLenient<WellGroupChange>(prefs, Constants.PrefsKeys.WELL_GROUP_CHANGES)
            ?: emptyList()

    fun pendingMembership(prefs: SharedPreferences): Map<String, WellGroupChange> =
        pendingChanges(prefs).filter { it.isMembership }.associateBy { it.packageName!! }

    fun pendingRates(prefs: SharedPreferences): Map<String, WellGroupChange> =
        pendingChanges(prefs).filter { !it.isMembership && it.groupId != null }.associateBy { it.groupId!! }

    fun cancelPendingMembership(prefs: SharedPreferences, packageName: String) {
        savePending(prefs, pendingChanges(prefs).filterNot { it.packageName == packageName })
    }

    fun cancelPendingRate(prefs: SharedPreferences, groupId: String) {
        savePending(prefs, pendingChanges(prefs).filterNot { !it.isMembership && it.groupId == groupId })
    }

    /** Queues [change] in place of any queued change for the same app or group rate. */
    fun queue(prefs: SharedPreferences, change: WellGroupChange) {
        val others = pendingChanges(prefs).filterNot {
            if (change.isMembership) it.packageName == change.packageName
            else !it.isMembership && it.groupId == change.groupId
        }
        savePending(prefs, others + change)
    }

    /**
     * Applies queued changes that have come due, and drops ones that no
     * longer make sense (the app left the Well, the group is gone). True
     * when anything changed.
     */
    fun applyDue(prefs: SharedPreferences, now: Long = System.currentTimeMillis()): Boolean {
        val pending = pendingChanges(prefs)
        if (pending.isEmpty()) return false
        val groupIds = load(prefs).mapTo(mutableSetOf()) { it.id }
        val wellPackages = WellApps.packages(prefs)
        val stale = pending.filter { change ->
            if (change.isMembership) {
                change.packageName !in wellPackages || (change.groupId != null && change.groupId !in groupIds)
            } else {
                change.groupId !in groupIds || change.ratePercent == null
            }
        }
        val due = (pending - stale.toSet()).filter { it.appliesAtMillis <= now }
        if (stale.isEmpty() && due.isEmpty()) return false

        due.filter { !it.isMembership }.forEach { change ->
            val rate = sanitizeRate(change.ratePercent!!)
            save(prefs, load(prefs).map { if (it.id == change.groupId) it.copy(ratePercent = rate) else it })
        }
        due.filter { it.isMembership }.forEach { change ->
            WellApps.setGroup(prefs, change.packageName!!, change.groupId)
        }
        savePending(prefs, pending - stale.toSet() - due.toSet())
        if (due.isNotEmpty()) Log.d(TAG, "Applied ${due.size} queued group change(s)")
        return true
    }

    // ── Helpers ──

    fun sanitizeRate(ratePercent: Int): Int =
        if (ratePercent in RATE_CHOICES) ratePercent
        else RATE_CHOICES.minByOrNull { kotlin.math.abs(it - ratePercent) } ?: DEFAULT_RATE_PERCENT

    private fun sanitizeName(name: String): String =
        name.trim().take(MAX_NAME_LENGTH).ifEmpty { "Group" }

    private fun savePending(prefs: SharedPreferences, changes: List<WellGroupChange>) {
        prefs.edit {
            if (changes.isEmpty()) remove(Constants.PrefsKeys.WELL_GROUP_CHANGES)
            else putString(Constants.PrefsKeys.WELL_GROUP_CHANGES, AppJson.json.encodeToString(changes))
        }
    }
}
