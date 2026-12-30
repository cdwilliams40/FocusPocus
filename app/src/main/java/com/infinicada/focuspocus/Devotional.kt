package com.infinicada.focuspocus

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.RestDays
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** What was read on one day, and any thoughts on it. */
@Serializable
data class DevotionalEntry(
    /** Such as "John 3:1-21". */
    val reading: String = "",
    val notes: String = ""
) {
    val isBlank: Boolean get() = reading.isBlank() && notes.isBlank()

    fun matches(query: String): Boolean =
        reading.contains(query, ignoreCase = true) || notes.contains(query, ignoreCase = true)
}

/** The journal and how the habit is going. A day with an entry is a day done. */
data class DevotionalStatus(
    val enabled: Boolean = false,
    val todayKey: String = DayKey.today(),
    /** "yyyyMMdd" to entry. */
    val entries: Map<String, DevotionalEntry> = emptyMap(),
    /** Limited apps wait for the entry in the morning ([DevotionalFirst]). */
    val beforeApps: Boolean = false
) {
    val today: DevotionalEntry? get() = entries[todayKey]
    private val firstDay: String? = entries.keys.minOrNull()

    fun dayState(dayKey: String): GoalDayState = GoalDays.state(
        dayKey, todayKey,
        // Days from before the first entry weren't missed.
        met = if (dayKey in entries) true else false.takeIf { firstDay != null && dayKey > firstDay },
        restDays = emptySet()
    )

    fun streak(): Int {
        val first = firstDay?.let(RestDays::parse) ?: return 0
        val today = RestDays.parse(todayKey) ?: return 0
        val span = ChronoUnit.DAYS.between(first, today).toInt() + 1
        return GoalDays.streak(todayKey, span, ::dayState)
    }

    /** Newest first. */
    fun journal(query: String = ""): List<Pair<String, DevotionalEntry>> =
        entries.filterValues { it.matches(query.trim()) }.toList().sortedByDescending { it.first }
}

/**
 * The devotional journal, one entry per day in its own preferences file: it
 * grows for years, and the main file is rewritten every minute or so. Nothing
 * here is ever pruned or sent anywhere; it leaves the phone only in a backup.
 */
class DevotionalStore(private val prefs: SharedPreferences) {

    fun entries(): Map<String, DevotionalEntry> = prefs.all.mapNotNull { (day, value) ->
        if (RestDays.parse(day) == null || value !is String) null else parse(value)?.let { day to it }
    }.toMap()

    fun entry(dayKey: String): DevotionalEntry? = prefs.getString(dayKey, null)?.let(::parse)

    private fun parse(value: String): DevotionalEntry? =
        runCatching { AppJson.json.decodeFromString<DevotionalEntry>(value) }.getOrNull()?.takeIf { !it.isBlank }

    /** False, and nothing changes, for an empty entry or a day that hasn't come. */
    fun save(dayKey: String, entry: DevotionalEntry, todayKey: String = DayKey.today()): Boolean {
        val clean = entry.cleaned()
        if (clean.isBlank || RestDays.parse(dayKey) == null || dayKey > todayKey) return false
        prefs.edit { putString(dayKey, AppJson.json.encodeToString(clean)) }
        return true
    }

    fun delete(dayKey: String) = prefs.edit { remove(dayKey) }

    /** Adds a backup's entries. A day that already has one on this phone keeps it. */
    fun restore(incoming: Map<String, DevotionalEntry>): Int {
        val here = entries()
        val added = incoming.filter { (day, entry) ->
            day !in here && RestDays.parse(day) != null && !entry.isBlank
        }
        prefs.edit(commit = true) {
            added.forEach { (day, entry) -> putString(day, AppJson.json.encodeToString(entry.cleaned())) }
        }
        return added.size
    }

    private fun DevotionalEntry.cleaned() =
        DevotionalEntry(reading.trim().take(MAX_READING), notes.trim().take(MAX_NOTES))

    companion object {
        private const val FILE = "FocusPocusDevotional"
        const val MAX_READING = 200
        const val MAX_NOTES = 10_000

        fun of(context: Context): DevotionalStore =
            DevotionalStore(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))
    }
}

/**
 * Optional: in the morning, limited apps open only once today's entry is
 * written. A nudge rather than a lock, since any entry will do; so it can be
 * turned off at once, unlike the time bank's terms.
 */
object DevotionalFirst {
    /** From here a day counts as begun: a late night isn't tomorrow's morning. */
    private const val FROM_HOUR = 4
    private const val UNTIL_HOUR = 12

    fun holds(context: Context, now: Long = System.currentTimeMillis()): Boolean = opensAt(context, now) != null

    /** When limited apps open even without an entry, or null when they aren't held back. */
    fun opensAt(context: Context, now: Long = System.currentTimeMillis()): Long? = opensAt(
        context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE), DevotionalStore.of(context), now
    )

    fun opensAt(
        prefs: SharedPreferences,
        store: DevotionalStore,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!prefs.getBoolean(Constants.PrefsKeys.DEVOTIONAL_ENABLED, false) ||
            !prefs.getBoolean(Constants.PrefsKeys.DEVOTIONAL_FIRST_ENABLED, false)
        ) return null
        val time = Instant.ofEpochMilli(now).atZone(zone)
        val held = time.hour in FROM_HOUR until UNTIL_HOUR &&
            store.entry(time.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE)) == null
        return if (held) time.toLocalDate().atTime(UNTIL_HOUR, 0).atZone(zone).toInstant().toEpochMilli() else null
    }
}
