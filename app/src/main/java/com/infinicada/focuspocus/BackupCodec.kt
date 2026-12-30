package com.infinicada.focuspocus

import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.WellApp
import com.infinicada.focuspocus.limit.WellApps
import com.infinicada.focuspocus.limit.WellGroup
import com.infinicada.focuspocus.limit.WellGroupChange
import com.infinicada.focuspocus.limit.WellGroups
import com.infinicada.focuspocus.limit.WellGateState
import com.infinicada.focuspocus.limit.WellRefillGate
import com.infinicada.focuspocus.limit.WellSettings
import com.infinicada.focuspocus.limit.WellSettingsState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/**
 * Grimoire export/import: serializes the app's configuration and history to a
 * self-describing JSON document and restores it with replace semantics.
 */
object BackupCodec {

    const val FORMAT = "focus-pocus-backup"
    const val FORMAT_VERSION = 4

    private val V1_LIMIT_KEYS = setOf(
        Migrations.LegacyKeys.APP_TIME_LIMIT_CONFIGS,
        Migrations.LegacyKeys.PACT_GROUPS
    )
    private val V2_PRESET_KEYS = setOf(Migrations.LegacyKeys.FOCUS_PRESETS)
    private val V3_UNLOCK_KEYS = setOf(Migrations.LegacyKeys.CONDITIONAL_UNLOCKS)

    /** Configuration and history that travels in a backup. */
    val EXPORT_KEYS: Set<String> = setOf(
        Constants.PrefsKeys.BLOCKER_LISTS,
        Constants.PrefsKeys.SCHEDULES,
        Constants.PrefsKeys.NAMED_TAGS,
        Constants.PrefsKeys.WELL_APPS,
        Constants.PrefsKeys.WELL_GROUPS,
        Constants.PrefsKeys.PRODUCTIVE_APPS,
        Constants.PrefsKeys.MANA_HISTORY,
        Constants.PrefsKeys.WELL_HISTORY,
        Constants.PrefsKeys.THEME_MODE,
        Constants.PrefsKeys.COLOR_THEME,
        Constants.PrefsKeys.MUTE_BLOCKED_NOTIFICATIONS,
        Constants.PrefsKeys.BREAK_DURATION_MINUTES,
        Constants.PrefsKeys.MAX_BREAKS_PER_SESSION,
        Constants.PrefsKeys.AUTO_BREAK_ENABLED,
        Constants.PrefsKeys.AUTO_BREAK_INTERVAL_MINUTES,
        Constants.PrefsKeys.EMERGENCY_BREAK_CADENCE_WEEKS,
        Constants.PrefsKeys.HIDE_STOP_BUTTON,
        Constants.PrefsKeys.NFC_LOCK_MODE,
        Constants.PrefsKeys.WELL_ENABLED,
        Constants.PrefsKeys.WELL_CAPACITY_MINUTES,
        Constants.PrefsKeys.WELL_REFILL_INTERVAL_MINUTES,
        Constants.PrefsKeys.WELL_QUIET_HOURS_ENABLED,
        Constants.PrefsKeys.WELL_QUIET_START_MINUTE,
        Constants.PrefsKeys.WELL_QUIET_END_MINUTE,
        Constants.PrefsKeys.WELL_MORNING_FOCUS_REQUIRED,
        Constants.PrefsKeys.WELL_MORNING_FOCUS_MINUTES,
        Constants.PrefsKeys.WELL_MOVEMENT_ENABLED,
        Constants.PrefsKeys.WELL_MOVEMENT_STEPS,
        Constants.PrefsKeys.WELL_MOVEMENT_WORKOUT_MINUTES,
        Constants.PrefsKeys.WELL_MOVEMENT_STRICT,
        Constants.PrefsKeys.WELL_LEARNING_ENABLED,
        Constants.PrefsKeys.WELL_LEARNING_MINUTES,
        Constants.PrefsKeys.WELL_LEARNING_APPS,
        Constants.PrefsKeys.WELL_LEARNING_STRICT,
        Constants.PrefsKeys.LEARNING_HISTORY,
        Constants.PrefsKeys.DEVOTIONAL_ENABLED,
        Constants.PrefsKeys.DEVOTIONAL_FIRST_ENABLED,
        Constants.PrefsKeys.GOAL_REMINDERS,
        Constants.PrefsKeys.WEEKLY_PLANS,
        Constants.PrefsKeys.RITUAL_EXCEPTIONS,
        Constants.PrefsKeys.PROGRESSION_ENABLED,
        Constants.PrefsKeys.TRIAL_ALERTS_ENABLED,
        Constants.PrefsKeys.ANALYTICS_CONSENT,
        Constants.PrefsKeys.ANALYTICS_CONSENT_SHOWN,
        Constants.PrefsKeys.ONBOARDING_COMPLETED,
        Constants.PrefsKeys.ONBOARDING_VERSION,
        Constants.PrefsKeys.PROGRESSION_INTRO_SHOWN,
        Constants.PrefsKeys.PACTS_HOME_INTRO_SHOWN,
        Constants.PrefsKeys.DEVICE_OWNER_ENFORCEMENT,
        Constants.PrefsKeys.DEVICE_OWNER_SUSPEND_PACTS,
        Constants.PrefsKeys.INSIGHTS_TIME_RANGE,
        Constants.PrefsKeys.LAST_MANUAL_BLOCKERS,
        Constants.PrefsKeys.LAST_MANUAL_DURATION_MINUTES,
        Constants.PrefsKeys.LAST_MANUAL_BREAKS_ENABLED,
        Constants.PrefsKeys.FOCUS_SESSIONS,
        Constants.PrefsKeys.LONGEST_STREAK,
        Constants.PrefsKeys.BLOCK_EVENTS,
        Constants.PrefsKeys.APP_OPEN_STATS,
        Constants.PrefsKeys.LAST_EMERGENCY_BREAK_MILLIS,
        Constants.PrefsKeys.MANA_BALANCE,
        Constants.PrefsKeys.MANA_LIFETIME_EARNED,
        Constants.PrefsKeys.MANA_LEDGER,
        Constants.PrefsKeys.TRIALS
    )

    @Serializable
    data class PrefEntry(val type: String? = null, val value: String? = null)

    @Serializable
    data class BackupFile(
        val format: String? = null,
        val formatVersion: Int = 0,
        val appVersionCode: Int = 0,
        val exportedAtMillis: Long = 0L,
        val prefs: Map<String, PrefEntry?>? = null,
        /** The devotional journal, which has a file of its own on the phone. */
        val journal: Map<String, DevotionalEntry>? = null
    )

    sealed class ImportResult {
        data class Success(val restoredKeys: Int) : ImportResult()
        data object InvalidFormat : ImportResult()
        data object UnsupportedVersion : ImportResult()
        data object SessionActive : ImportResult()
    }

    fun export(
        prefs: SharedPreferences,
        appVersionCode: Int,
        now: Long = System.currentTimeMillis(),
        journal: Map<String, DevotionalEntry> = emptyMap()
    ): String {
        val all = prefs.all
        val entries = mutableMapOf<String, PrefEntry>()
        for (key in EXPORT_KEYS) {
            val value = all[key] ?: continue
            val entry = when (value) {
                is String -> PrefEntry("string", value)
                is Boolean -> PrefEntry("boolean", value.toString())
                is Int -> PrefEntry("int", value.toString())
                is Long -> PrefEntry("long", value.toString())
                is Float -> PrefEntry("float", value.toString())
                else -> continue
            }
            entries[key] = entry
        }
        return AppJson.json.encodeToString(
            BackupFile(
                format = FORMAT,
                formatVersion = FORMAT_VERSION,
                appVersionCode = appVersionCode,
                exportedAtMillis = now,
                prefs = entries,
                journal = journal.ifEmpty { null }
            )
        )
    }

    fun import(
        prefs: SharedPreferences,
        json: String,
        now: Long = System.currentTimeMillis(),
        journal: DevotionalStore? = null
    ): ImportResult {
        val file = try {
            AppJson.json.decodeFromString<BackupFile>(json)
        } catch (_: Exception) {
            null
        } ?: return ImportResult.InvalidFormat
        if (file.format != FORMAT || file.prefs == null) return ImportResult.InvalidFormat
        if (file.formatVersion > FORMAT_VERSION) return ImportResult.UnsupportedVersion

        val currentApps = WellApps.load(prefs)
        val currentRemovals = WellApps.pendingRemovals(prefs)
        val currentGroups = WellGroups.load(prefs)
        val heldWell = holdEnforcedWell(prefs, file.prefs, now)
        val heldGate = holdEnforcedGate(prefs, file.prefs, now)
        val currentSkips = RitualExceptions.loadAll(prefs)
        val currentPlans = WeeklyReviews.load(prefs)
        val restoredKeys = EXPORT_KEYS +
            (if (file.formatVersion < 2) V1_LIMIT_KEYS else emptySet()) +
            (if (file.formatVersion < 3) V2_PRESET_KEYS else emptySet()) +
            (if (file.formatVersion < 4) V3_UNLOCK_KEYS else emptySet())

        var restored = 0
        prefs.edit(commit = true) {
            EXPORT_KEYS.forEach { remove(it) }
            for ((key, entry) in file.prefs) {
                if (key !in restoredKeys || entry == null) continue
                val value = entry.value ?: continue
                val applied = when (entry.type) {
                    "string" -> { putString(key, value); true }
                    "boolean" -> value.toBooleanStrictOrNull()
                        ?.let { putBoolean(key, it); true } ?: false
                    "int" -> value.toIntOrNull()?.let { putInt(key, it); true } ?: false
                    "long" -> value.toLongOrNull()?.let { putLong(key, it); true } ?: false
                    "float" -> value.toFloatOrNull()?.let { putFloat(key, it); true } ?: false
                    else -> false
                }
                if (applied) restored++
            }
            heldWell?.let { ManaWell.writeState(this, it) }
            heldGate?.let { ManaWell.writeGateState(this, it) }
            putBoolean(Constants.PrefsKeys.WELL_ENABLED, true)
        }
        if (file.formatVersion < 2) Migrations.migrateToWellApps(prefs)
        if (file.formatVersion < 3) Migrations.migrateTalismans(prefs)
        if (file.formatVersion < 4) {
            Migrations.migrateConditionalUnlocks(prefs)
            Migrations.dropUnfinishedTrials(prefs)
        }
        Migrations.dropReflexTrials(prefs)
        holdWellApps(prefs, currentApps, currentRemovals, now)
        holdWellGroups(prefs, currentApps, currentGroups, now)
        RitualExceptions.holdForRestore(prefs, currentSkips, now)
        WeeklyReviews.keepAfterRestore(prefs, currentPlans)
        file.journal?.let { journal?.restore(it) }
        return ImportResult.Success(restored)
    }

    private fun holdWellApps(
        prefs: SharedPreferences,
        currentApps: List<WellApp>,
        currentRemovals: Map<String, Long>,
        now: Long
    ) {
        if (currentApps.isEmpty()) return
        val restored = WellApps.load(prefs)
        val restoredPackages = restored.mapTo(mutableSetOf()) { it.packageName }
        val kept = currentApps.filter { it.packageName !in restoredPackages }
        WellApps.save(prefs, restored + kept)
        val removals = WellApps.pendingRemovals(prefs).toMutableMap()
        kept.forEach { app ->
            removals[app.packageName] = currentRemovals[app.packageName] ?: (now + WellApps.REMOVAL_DELAY_MS)
        }
        prefs.edit(commit = true) {
            if (removals.isEmpty()) remove(Constants.PrefsKeys.WELL_APP_REMOVALS)
            else putString(Constants.PrefsKeys.WELL_APP_REMOVALS, AppJson.json.encodeToString(removals))
        }
    }

    /**
     * Keeps a restore from loosening Well groups: this device's groups stay
     * (alongside the backup's), a cheaper rate from the backup is queued
     * rather than applied, and so is any group move for an app on both
     * sides that [WellGroups.requestMembership] wouldn't allow at once.
     */
    private fun holdWellGroups(
        prefs: SharedPreferences,
        currentApps: List<WellApp>,
        currentGroups: List<WellGroup>,
        now: Long
    ) {
        // With no groups here, a backup can still drop an app into a cheap group.
        if (currentGroups.isEmpty() && currentApps.isEmpty()) return
        val appliesAt = now + WellApps.REMOVAL_DELAY_MS
        val currentById = currentGroups.associateBy { it.id }
        val restored = WellGroups.load(prefs)
        val restoredIds = restored.mapTo(mutableSetOf()) { it.id }
        val queued = mutableListOf<WellGroupChange>()
        val groups = restored.map { group ->
            val current = currentById[group.id]
            if (current != null && group.ratePercent < current.ratePercent) {
                queued += WellGroupChange(appliesAt, groupId = group.id, ratePercent = group.ratePercent)
                group.copy(ratePercent = current.ratePercent)
            } else {
                group
            }
        } + currentGroups.filter { it.id !in restoredIds }
        WellGroups.save(prefs, groups)

        val groupsById = groups.associateBy { it.id }
        val before = currentApps.associate { it.packageName to it.groupId }
        val apps = WellApps.load(prefs).map { app ->
            if (app.packageName !in before) return@map app
            val wasIn = before[app.packageName]?.takeIf { it in groupsById }
            val nowIn = app.groupId?.takeIf { it in groupsById }
            val stricter = wasIn == null && nowIn != null &&
                groupsById.getValue(nowIn).ratePercent >= WellGroups.DEFAULT_RATE_PERCENT
            if (nowIn == wasIn || stricter) {
                app.copy(groupId = nowIn)
            } else {
                queued += WellGroupChange(appliesAt, packageName = app.packageName, groupId = nowIn)
                app.copy(groupId = wasIn)
            }
        }
        WellApps.save(prefs, apps)
        queued.forEach { WellGroups.queue(prefs, it) }
    }

    /** The refill gate a restore may write without loosening an enforced Well. */
    private fun holdEnforcedGate(
        prefs: SharedPreferences,
        backup: Map<String, PrefEntry?>,
        now: Long
    ): WellGateState? {
        fun backupValue(key: String, type: String): String? =
            backup[key]?.takeIf { it.type == type }?.value
        val defaults = WellRefillGate()
        val incoming = WellRefillGate(
            quietHoursEnabled = backupValue(Constants.PrefsKeys.WELL_QUIET_HOURS_ENABLED, "boolean")
                ?.toBooleanStrictOrNull() ?: defaults.quietHoursEnabled,
            quietStartMinute = backupValue(Constants.PrefsKeys.WELL_QUIET_START_MINUTE, "int")
                ?.toIntOrNull() ?: defaults.quietStartMinute,
            quietEndMinute = backupValue(Constants.PrefsKeys.WELL_QUIET_END_MINUTE, "int")
                ?.toIntOrNull() ?: defaults.quietEndMinute,
            morningFocusRequired = backupValue(Constants.PrefsKeys.WELL_MORNING_FOCUS_REQUIRED, "boolean")
                ?.toBooleanStrictOrNull() ?: defaults.morningFocusRequired,
            morningFocusMinutes = backupValue(Constants.PrefsKeys.WELL_MORNING_FOCUS_MINUTES, "int")
                ?.toIntOrNull() ?: defaults.morningFocusMinutes,
            movement = MovementGoal(
                enabled = backupValue(Constants.PrefsKeys.WELL_MOVEMENT_ENABLED, "boolean")
                    ?.toBooleanStrictOrNull() ?: defaults.movement.enabled,
                steps = backupValue(Constants.PrefsKeys.WELL_MOVEMENT_STEPS, "int")
                    ?.toIntOrNull() ?: defaults.movement.steps,
                workoutMinutes = backupValue(Constants.PrefsKeys.WELL_MOVEMENT_WORKOUT_MINUTES, "int")
                    ?.toIntOrNull() ?: defaults.movement.workoutMinutes,
                strict = backupValue(Constants.PrefsKeys.WELL_MOVEMENT_STRICT, "boolean")
                    ?.toBooleanStrictOrNull() ?: defaults.movement.strict
            ),
            learning = LearningGoal(
                enabled = backupValue(Constants.PrefsKeys.WELL_LEARNING_ENABLED, "boolean")
                    ?.toBooleanStrictOrNull() ?: defaults.learning.enabled,
                minutes = backupValue(Constants.PrefsKeys.WELL_LEARNING_MINUTES, "int")
                    ?.toIntOrNull() ?: defaults.learning.minutes,
                packages = backupValue(Constants.PrefsKeys.WELL_LEARNING_APPS, "string")
                    ?.split(',')?.toSet() ?: defaults.learning.packages,
                strict = backupValue(Constants.PrefsKeys.WELL_LEARNING_STRICT, "boolean")
                    ?.toBooleanStrictOrNull() ?: defaults.learning.strict
            )
        )
        return ManaWell.holdGateForRestore(prefs, incoming, now)
    }

    private fun holdEnforcedWell(
        prefs: SharedPreferences,
        backup: Map<String, PrefEntry?>,
        now: Long
    ): WellSettingsState? {
        fun backupValue(key: String, type: String): String? =
            backup[key]?.takeIf { it.type == type }?.value
        val defaults = WellSettings()
        val incoming = WellSettings(
            enabled = true,
            capacityMinutes = backupValue(Constants.PrefsKeys.WELL_CAPACITY_MINUTES, "int")
                ?.toIntOrNull() ?: defaults.capacityMinutes,
            refillIntervalMinutes = backupValue(Constants.PrefsKeys.WELL_REFILL_INTERVAL_MINUTES, "int")
                ?.toIntOrNull() ?: defaults.refillIntervalMinutes
        )
        return ManaWell.holdForRestore(prefs, incoming, now)
    }
}
