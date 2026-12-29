package com.infinicada.focuspocus.limit

import java.time.format.DateTimeFormatter

enum class GoalDayState { MET, MISSED, REST, TODAY_OPEN, UNKNOWN }

/** What the daily goals' histories have in common. Days are "yyyyMMdd" keys. */
object GoalDays {
    /** How long a goal's history is kept. */
    const val KEEP_DAYS = 400

    /** The [count] days up to and including [todayKey], oldest first. */
    fun lastDays(todayKey: String, count: Int): List<String> {
        val today = RestDays.parse(todayKey) ?: return emptyList()
        return (count - 1 downTo 0).map {
            today.minusDays(it.toLong()).format(DateTimeFormatter.BASIC_ISO_DATE)
        }
    }

    /** [met] is null for a day nothing is known about. */
    fun state(dayKey: String, todayKey: String, met: Boolean?, restDays: Set<String>): GoalDayState = when {
        met == true -> GoalDayState.MET
        dayKey in restDays -> GoalDayState.REST
        dayKey == todayKey -> GoalDayState.TODAY_OPEN
        met == null -> GoalDayState.UNKNOWN
        else -> GoalDayState.MISSED
    }

    /**
     * Days in a row the goal was met, up to today. Rest days neither count nor
     * break it, and today only counts once it is met. Looks back [span] days.
     */
    fun streak(todayKey: String, span: Int = KEEP_DAYS, state: (dayKey: String) -> GoalDayState): Int {
        var count = 0
        for (key in lastDays(todayKey, span).asReversed()) {
            when (state(key)) {
                GoalDayState.MET -> count++
                GoalDayState.REST, GoalDayState.TODAY_OPEN -> Unit
                GoalDayState.MISSED, GoalDayState.UNKNOWN -> return count
            }
        }
        return count
    }
}
