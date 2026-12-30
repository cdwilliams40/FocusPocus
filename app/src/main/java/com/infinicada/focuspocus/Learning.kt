package com.infinicada.focuspocus

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.WellApps
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** One day's time in the learning apps, with the goal that applied. */
@Serializable
data class LearningDay(
    val minutes: Int = 0,
    val goalMinutes: Int = 0,
    /** Met at some point that day. Stays true if the goal is raised later. */
    val met: Boolean = false
)

/** The learning goal and how it is going, for display. */
data class LearningStatus(
    val todayKey: String = DayKey.today(),
    val goal: LearningGoal = LearningGoal(),
    val metToday: Boolean = false,
    val restDays: Set<String> = emptySet(),
    val days: Map<String, LearningDay> = emptyMap(),
    /** Apps added to the goal that don't count yet, and when they will. */
    val waitingApps: Set<String> = emptySet(),
    val waitingUntilMillis: Long = 0L,
    /** Minutes today in productive apps that aren't part of the goal, so the user can see why it didn't move. */
    val uncounted: Map<String, Int> = emptyMap()
) {
    val minutesToday: Int get() = days[todayKey]?.minutes ?: 0
    val restDayToday: Boolean get() = todayKey in restDays

    fun dayState(dayKey: String): GoalDayState = GoalDays.state(
        dayKey, todayKey,
        met = if (dayKey == todayKey && metToday) true else days[dayKey]?.met,
        restDays = restDays
    )

    fun streak(): Int = GoalDays.streak(todayKey, state = ::dayState)
}

/**
 * Measures the learning goal from usage stats, like [ProductiveApps]: the
 * apps themselves are never asked anything. Without usage access nothing is
 * counted and the goal stays unmet.
 */
object Learning {

    fun status(prefs: SharedPreferences, todayKey: String = DayKey.today()): LearningStatus {
        val state = ManaWell.refillGateState(prefs)
        val gate = state.enforced
        // Another app to choose from is an easier goal, so it waits like any other.
        val waiting = state.pending?.takeIf { it.gate.learning.enabled }
        return LearningStatus(
            todayKey = todayKey,
            goal = gate.learning,
            metToday = gate.learningMetDate == todayKey,
            restDays = gate.restDays,
            days = load(prefs),
            waitingApps = waiting?.gate?.learning?.packages.orEmpty() - gate.learning.packages,
            waitingUntilMillis = waiting?.appliesAtMillis ?: 0L
        )
    }

    /** Counts today's minutes and judges the goal. Walks the day's usage events: off the main thread. */
    fun measure(context: Context, prefs: SharedPreferences) {
        val goal = ManaWell.refillGate(prefs).learning
        if (!goal.enabled || !UsageStatsHelper.hasUsageStatsPermission(context)) return
        // Taken first: a day that ends in between is refused as yesterday's.
        val dayKey = DayKey.today()
        val usage = UsageStatsHelper.getTodayForegroundUsage(context)
        // The system had nothing to say, which isn't the same as no time spent.
        if (usage.isEmpty()) return
        val millis = usage.filterKeys { it in goal.packages }.values.sum()
        note(prefs, dayKey, (millis / 60_000L).toInt())
    }

    /** [status] with the productive time that didn't count. Off the main thread, like [measure]. */
    fun fullStatus(context: Context, prefs: SharedPreferences): LearningStatus {
        val status = status(prefs)
        if (!status.goal.enabled || !UsageStatsHelper.hasUsageStatsPermission(context)) return status
        return status.copy(
            uncounted = uncounted(
                status, ProductiveApps.load(prefs).toSet() - WellApps.packages(prefs),
                UsageStatsHelper.getTodayForegroundUsage(context)
            )
        )
    }

    internal fun uncounted(status: LearningStatus, productive: Set<String>, usage: Map<String, Long>): Map<String, Int> =
        (productive - status.goal.packages - status.waitingApps)
            .associateWith { ((usage[it] ?: 0L) / 60_000L).toInt() }
            .filterValues { it > 0 }

    /** Records [minutes] for [dayKey] and tells the Well when they meet the goal. */
    @Synchronized
    internal fun note(
        prefs: SharedPreferences,
        dayKey: String,
        minutes: Int,
        now: Long = System.currentTimeMillis(),
        todayKey: String = DayKey.today()
    ) {
        if (dayKey != todayKey) return
        val goal = ManaWell.refillGate(prefs, now).learning
        if (!goal.enabled) return
        val met = minutes >= goal.minutes
        val days = load(prefs)
        val day = LearningDay(minutes, goal.minutes, met || days[dayKey]?.met == true)
        if (days[dayKey] != day) {
            val oldest = GoalDays.lastDays(todayKey, GoalDays.KEEP_DAYS).first()
            val kept = days.filterKeys { it >= oldest } + (dayKey to day)
            prefs.edit { putString(Constants.PrefsKeys.LEARNING_HISTORY, AppJson.json.encodeToString(kept)) }
        }
        if (met && ManaWell.onLearningGoalMet(prefs, dayKey, now, todayKey)) {
            EnforcementLog.record(prefs, EnforcementLog.CAT_PACT, "Learning goal met")
        }
    }

    private fun load(prefs: SharedPreferences): Map<String, LearningDay> =
        prefs.getString(Constants.PrefsKeys.LEARNING_HISTORY, null)
            ?.let { runCatching { AppJson.json.decodeFromString<Map<String, LearningDay>>(it) }.getOrNull() }
            .orEmpty()
}
