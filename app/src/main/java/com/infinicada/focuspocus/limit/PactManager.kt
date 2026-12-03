package com.infinicada.focuspocus.limit

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.infinicada.focuspocus.AppJson
import com.infinicada.focuspocus.Constants
import com.infinicada.focuspocus.PrefsHelper
import kotlinx.serialization.encodeToString

/**
 * Running pacts, and each app's cooldown: when a pact ends — run out or ended
 * early — no new pact can be made for that app for as long as the pact was
 * in use. Other Well apps are unaffected.
 */
class PactManager(
    private val prefs: SharedPreferences
) {
    private val tag = "PactManager"

    /**
     * When [packageName]'s cooldown ends (epoch millis), or null when it
     * isn't cooling down at [now]. Until then no pact may be granted for it.
     */
    fun cooldownUntil(packageName: String, now: Long = System.currentTimeMillis()): Long? {
        val until = loadCooldowns()[packageName] ?: return null
        return if (until > now) until else null
    }

    fun isCoolingDown(packageName: String, now: Long = System.currentTimeMillis()): Boolean =
        cooldownUntil(packageName, now) != null

    /** Every app still cooling down at [now]: package -> epoch millis it ends. */
    fun activeCooldowns(now: Long = System.currentTimeMillis()): Map<String, Long> =
        loadCooldowns().filterValues { it > now }

    fun grantAllowance(packageName: String, minutes: Int, now: Long = System.currentTimeMillis()) =
        grantAllowances(setOf(packageName), minutes, now)

    fun grantAllowances(
        packageNames: Set<String>,
        minutes: Int,
        now: Long = System.currentTimeMillis()
    ) {
        if (packageNames.isEmpty()) return
        val expiry = now + minutes.toLong() * 60 * 1000
        synchronized(lock) {
            val allowances = loadAllowances()
            // A pact extended while still running keeps its first start, so
            // the cooldown covers the whole stretch of use.
            val starts = loadStarts()
            val newStarts = packageNames.associateWith { pkg ->
                val running = (allowances[pkg] ?: 0L) > now
                starts[pkg]?.takeIf { running } ?: now
            }
            saveAllowances(allowances + packageNames.associateWith { expiry })
            saveStarts(starts + newStarts)
        }
        Log.d(tag, "Pact granted for ${packageNames.size} app(s): ${minutes}m")
    }

    fun getAllowanceExpiry(packageName: String, now: Long = System.currentTimeMillis()): Long? {
        val expiry = loadAllowances()[packageName] ?: return null
        return if (expiry > now) expiry else null
    }

    fun getActiveAllowances(now: Long = System.currentTimeMillis()): Map<String, Long> =
        loadAllowances().filterValues { it > now }

    fun takeLapsedAllowance(packageName: String, now: Long = System.currentTimeMillis()): Long? {
        synchronized(lock) {
            val allowances = loadAllowances()
            val expiry = allowances[packageName] ?: return null
            if (expiry > now) return null
            saveAllowances(allowances - packageName)
            endPacts(mapOf(packageName to expiry), now)
            Log.d(tag, "Pact lapsed for $packageName")
            return expiry
        }
    }

    fun takeLapsedAllowances(now: Long = System.currentTimeMillis()): Map<String, Long> {
        synchronized(lock) {
            val allowances = loadAllowances()
            val lapsed = allowances.filterValues { it <= now }
            if (lapsed.isEmpty()) return emptyMap()
            saveAllowances(allowances - lapsed.keys)
            endPacts(lapsed, now)
            Log.d(tag, "Pact lapsed for ${lapsed.size} app(s)")
            return lapsed
        }
    }

    fun revokeAllowance(packageName: String) = revokeAllowances(setOf(packageName))

    fun revokeAllowances(packageNames: Set<String>) {
        if (packageNames.isEmpty()) return
        synchronized(lock) {
            val allowances = loadAllowances()
            val remaining = allowances - packageNames
            if (remaining.size == allowances.size) return
            saveAllowances(remaining)
            endPacts(allowances.filterKeys { it in packageNames }, System.currentTimeMillis())
            Log.d(tag, "Pact allowance revoked for ${allowances.size - remaining.size} app(s)")
        }
    }

    /**
     * Revokes every pact and returns the ones still running at [now], in one
     * step under the lock, so a pact granted meanwhile is either returned
     * (and refunded by the caller) or left running, never revoked unseen.
     */
    fun takeAllActiveAllowances(now: Long = System.currentTimeMillis()): Map<String, Long> {
        synchronized(lock) {
            val allowances = loadAllowances()
            if (allowances.isEmpty()) return emptyMap()
            saveAllowances(emptyMap())
            endPacts(allowances, now)
            Log.d(tag, "Revoked all ${allowances.size} pact allowance(s)")
            return allowances.filterValues { it > now }
        }
    }

    fun revokeAllAllowances() {
        synchronized(lock) {
            val allowances = loadAllowances()
            if (allowances.isEmpty()) return
            saveAllowances(emptyMap())
            endPacts(allowances, System.currentTimeMillis())
            Log.d(tag, "Revoked all ${allowances.size} active pact allowance(s)")
        }
    }

    /**
     * Ends the bookkeeping for [ended] (package -> allowance expiry) and
     * starts each app's cooldown: its pact stopped at its expiry or at
     * [now], whichever came first, and the app rests from then for as long
     * as the pact was in use. A cooldown only ever grows. A pact with no
     * recorded start (granted before cooldowns existed) adds none. Cooldowns
     * already over are dropped here. Call under [lock].
     */
    private fun endPacts(ended: Map<String, Long>, now: Long) {
        if (ended.isEmpty()) return
        val starts = loadStarts()
        val cooldowns = loadCooldowns().filterValues { it > now }.toMutableMap()
        for ((pkg, expiry) in ended) {
            val start = starts[pkg] ?: continue
            val stoppedAt = minOf(expiry, now)
            val used = (stoppedAt - start).coerceAtLeast(0L)
            val until = stoppedAt + used
            if (until > now) cooldowns[pkg] = maxOf(cooldowns[pkg] ?: 0L, until)
        }
        saveStarts(starts - ended.keys)
        saveMap(Constants.PrefsKeys.PACT_COOLDOWNS, cooldowns)
    }

    private fun loadCooldowns(): Map<String, Long> =
        PrefsHelper.load<Map<String, Long>>(prefs, Constants.PrefsKeys.PACT_COOLDOWNS) ?: emptyMap()

    private fun loadStarts(): Map<String, Long> =
        PrefsHelper.load<Map<String, Long>>(prefs, Constants.PrefsKeys.PACT_STARTS) ?: emptyMap()

    private fun saveStarts(starts: Map<String, Long>) = saveMap(Constants.PrefsKeys.PACT_STARTS, starts)

    private fun saveMap(key: String, map: Map<String, Long>) {
        prefs.edit {
            if (map.isEmpty()) remove(key)
            else putString(key, AppJson.json.encodeToString(map))
        }
    }

    private fun loadAllowances(): Map<String, Long> {
        val json = prefs.getString(Constants.PrefsKeys.PACT_ALLOWANCES, null) ?: return emptyMap()
        cachedAllowancesJson?.let { if (it == json) return cachedAllowances }
        val parsed = PrefsHelper.load<Map<String, Long>>(prefs, Constants.PrefsKeys.PACT_ALLOWANCES)
            ?: emptyMap()
        cachedAllowancesJson = json
        cachedAllowances = parsed
        return parsed
    }

    private fun saveAllowances(allowances: Map<String, Long>) {
        val json = AppJson.json.encodeToString(allowances)
        prefs.edit { putString(Constants.PrefsKeys.PACT_ALLOWANCES, json) }
        cachedAllowancesJson = json
        cachedAllowances = allowances
    }

    companion object {
        private val lock = Any()
        @Volatile private var cachedAllowancesJson: String? = null
        @Volatile private var cachedAllowances: Map<String, Long> = emptyMap()
    }
}
