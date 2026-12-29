package com.infinicada.focuspocus

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.ManaWell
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
    val days: Map<String, LearningDay> = emptyMap()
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
        val gate = ManaWell.refillGate(prefs)
        return LearningStatus(
            todayKey = todayKey,
            goal = gate.learning,
            metToday = gate.learningMetDate == todayKey,
            restDays = gate.restDays,
            days = load(prefs)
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
