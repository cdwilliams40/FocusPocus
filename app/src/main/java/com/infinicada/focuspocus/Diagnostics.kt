package com.infinicada.focuspocus

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.infinicada.focuspocus.movement.MovementStatus
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A plain-text report the user can read and then share when something doesn't
 * work: app and device, permissions, settings, the running session and the
 * blocking log. Nothing is sent on its own.
 *
 * Settings come from a list of keys rather than everything stored, so history
 * and anything added later stay out until chosen. The Garmin key lives in
 * another file and is never read here. NFC tag ids, which would let someone
 * copy a tag, are replaced by numbers.
 */
object Diagnostics {
    private const val TAG = "Diagnostics"
    private const val FOLDER = "diagnostics"
    private const val FILENAME = "focus-pocus-diagnostics.txt"

    /** Epoch millis below this (year 2001) are durations, not dates. */
    private const val EARLIEST_DATE_MILLIS = 1_000_000_000_000L

    val SETTING_KEYS: List<String> = with(Constants.PrefsKeys) {
        listOf(
            WELL_ENABLED, WELL_CAPACITY_MINUTES, WELL_REFILL_INTERVAL_MINUTES,
            WELL_LEVEL_MILLIS, WELL_UPDATED_AT_MILLIS, WELL_DRAWN_DATE, WELL_DRAWN_MILLIS,
            WELL_PENDING_APPLIES_AT_MILLIS, WELL_PENDING_ENABLED,
            WELL_PENDING_CAPACITY_MINUTES, WELL_PENDING_REFILL_INTERVAL_MINUTES,
            WELL_QUIET_HOURS_ENABLED, WELL_QUIET_START_MINUTE, WELL_QUIET_END_MINUTE,
            WELL_MORNING_FOCUS_REQUIRED, WELL_MORNING_FOCUS_MINUTES, WELL_MORNING_UNLOCK_DATE,
            WELL_MOVEMENT_ENABLED, WELL_MOVEMENT_STEPS, WELL_MOVEMENT_WORKOUT_MINUTES,
            WELL_MOVEMENT_STRICT, WELL_LEARNING_ENABLED, WELL_LEARNING_MINUTES,
            WELL_LEARNING_APPS, WELL_LEARNING_STRICT, WELL_LEARNING_MET_DATE,
            DEVOTIONAL_ENABLED, DEVOTIONAL_FIRST_ENABLED, GOAL_REMINDERS, GOAL_REMINDERS_SHOWN, WELL_GATE_PENDING_APPLIES_AT_MILLIS,
            WELL_APPS, WELL_APP_REMOVALS, PACT_ALLOWANCES, PACT_COOLDOWNS,
            BLOCKER_LISTS, SCHEDULES, RITUAL_EXCEPTIONS, NAMED_TAGS,
            BREAK_DURATION_MINUTES, MAX_BREAKS_PER_SESSION,
            AUTO_BREAK_ENABLED, AUTO_BREAK_INTERVAL_MINUTES,
            EMERGENCY_BREAK_CADENCE_WEEKS, HIDE_STOP_BUTTON, NFC_LOCK_MODE,
            MUTE_BLOCKED_NOTIFICATIONS, DEVICE_OWNER_ENFORCEMENT, DEVICE_OWNER_SUSPEND_PACTS,
            DEVICE_OWNER_SUSPENDED_PACKAGES, WARDEN_REMOVAL_REQUEST_MILLIS,
            PROGRESSION_ENABLED, PRODUCTIVE_APPS, MANA_BALANCE,
            THEME_MODE, COLOR_THEME, ANALYTICS_CONSENT,
            AUTO_BACKUP_CADENCE, AUTO_BACKUP_LAST_MILLIS, AUTO_BACKUP_LAST_FAILURE_MILLIS,
            SCHEMA_VERSION
        )
    }

    val SESSION_KEYS: List<String> = with(Constants.PrefsKeys) {
        listOf(
            MANUAL_FOCUS_MODE, ACTIVE_BLOCKERS, ACTIVE_SCHEDULE_ID, ACTIVE_TALISMAN_ID,
            SESSION_START_TIME, FOCUS_DURATION_MINUTES, FOCUS_END_TIME_MILLIS,
            SCHEDULE_END_TIME_MILLIS, DISMISSED_RITUALS, SESSION_BREAKS_ENABLED,
            IS_ON_BREAK, BREAKS_USED_THIS_SESSION, BREAK_END_TIME_MILLIS
        )
    }

    fun report(context: Context, movement: MovementStatus?): String = build(
        prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE),
        health = ProtectionHealth.check(context),
        movement = movement,
        appVersion = appVersion(context),
        device = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        strictMode = DeviceOwnerManager.isDeviceOwner(context)
    )

    fun build(
        prefs: SharedPreferences,
        health: ProtectionHealth.Status,
        movement: MovementStatus?,
        appVersion: String,
        device: String,
        strictMode: Boolean,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val clock = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zone)
        fun time(millis: Long) = clock.format(Instant.ofEpochMilli(millis))
        fun allowed(on: Boolean) = if (on) "on" else "OFF"

        val text = buildString {
            appendLine("Focus Pocus diagnostics")
            appendLine("Created: ${time(now)} ($zone)")
            appendLine("App: $appVersion")
            appendLine("Phone: $device")

            appendLine("\n== Permissions ==")
            appendLine("App blocking (accessibility): ${allowed(health.accessibilityEnabled)}")
            appendLine("Usage access: ${allowed(health.usageAccessGranted)}")
            appendLine("Notifications: ${allowed(health.notificationsEnabled)}")
            appendLine("Unrestricted battery: ${allowed(health.batteryUnrestricted)}")
            appendLine("Exact alarms: ${allowed(health.exactAlarmsAllowed)}")
            appendLine("Strict mode set up: ${if (strictMode) "yes" else "no"}")

            if (movement != null) {
                appendLine("\n== Garmin ==")
                appendLine("Connected: ${if (movement.connected) "yes" else "no"}")
                appendLine("Goal met today: ${if (movement.goalMetToday) "yes" else "no"}")
                appendLine("Last answer: ${if (movement.lastSuccessMillis > 0) time(movement.lastSuccessMillis) else "never"}")
                appendLine("Watch synced: ${if (movement.watchSyncedMillis > 0) time(movement.watchSyncedMillis) else "not known"}")
                appendLine("Last problem: ${movement.failure ?: "none"}")
                if (movement.keyExpiresAtMillis > 0) appendLine("Key expires: ${time(movement.keyExpiresAtMillis)}")
            }

            val stored = prefs.all
            fun section(title: String, keys: List<String>) {
                appendLine("\n== $title ==")
                for (key in keys) {
                    val value = stored[key] ?: continue
                    val date = (value as? Long)?.takeIf { it > EARLIEST_DATE_MILLIS }
                    appendLine("$key: ${if (date != null) time(date) else value}")
                }
            }
            section("Session", SESSION_KEYS)
            section("Settings (anything not listed is at its default)", SETTING_KEYS)

            appendLine("\n== Blocking log (newest first) ==")
            val log = EnforcementLog.load(prefs)
            if (log.isEmpty()) appendLine("Empty")
            log.forEach { appendLine("${time(it.timestampMillis)} [${it.category}] ${it.message}") }
        }
        return hideTagIds(text, prefs)
    }

    private fun hideTagIds(text: String, prefs: SharedPreferences): String {
        val keys = Constants.PrefsKeys
        val named = try {
            prefs.getString(keys.NAMED_TAGS, null)?.let { AppJson.decodeListLenient<Talisman>(it) }.orEmpty()
        } catch (e: Exception) {
            Log.e(TAG, "Stored tags can't be read", e)
            emptyList()
        }.map { it.id }
        return (named + listOfNotNull(prefs.getString(keys.ACTIVE_TALISMAN_ID, null)))
            .filter { it.isNotBlank() }
            .distinct()
            .foldIndexed(text) { i, shown, id -> shown.replace(id, "tag-${i + 1}", ignoreCase = true) }
    }

    /** Opens Android's share sheet with [report] as a text file. False if that failed. */
    fun share(context: Context, report: String): Boolean = try {
        val file = File(File(context.cacheDir, FOLDER).apply { mkdirs() }, FILENAME)
        file.writeText(report)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Focus Pocus diagnostics")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(FILENAME, uri)
        context.startActivity(Intent.createChooser(send, null))
        true
    } catch (e: Exception) {
        Log.e(TAG, "Couldn't share diagnostics", e)
        false
    }

    private fun appVersion(context: Context): String = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (${info.longVersionCode})"
    } catch (e: Exception) {
        Log.e(TAG, "App version unavailable", e)
        "unknown"
    }
}
