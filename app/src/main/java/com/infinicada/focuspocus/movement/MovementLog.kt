package com.infinicada.focuspocus.movement

import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import kotlinx.serialization.Serializable
import java.time.format.DateTimeFormatter

/** One day's movement as Garmin reported it. */
@Serializable
data class MovementDay(
    val steps: Int = 0,
    /** Minutes of recorded workouts; hand-typed ones are left out. */
    val workoutMinutes: Int = 0,
    /** The goal that applied that day; 0 when none was on or it isn't known. */
    val goalSteps: Int = 0,
    val goalWorkoutMinutes: Int = 0,
    /** Met at some point that day. Stays true if the goal is raised later. */
    val met: Boolean = false
) {
    /** Judged by the day's own goal, or by [current] for days from before there was one. */
    fun isMet(current: MovementGoal): Boolean = met ||
        if (goalSteps > 0) steps >= goalSteps || workoutMinutes >= goalWorkoutMinutes
        else current.isMetBy(steps, workoutMinutes)
}

@Serializable
data class MovementWorkout(
    val id: Long = 0L,
    /** "yyyyMMdd" */
    val dayKey: String = "",
    /** What Garmin calls it, such as "Morning Run"; may be empty. */
    val name: String = "",
    val minutes: Int = 0,
    /** Typed in by hand, so it doesn't count. Null until Garmin has said. */
    val manual: Boolean? = null
)

enum class MovementDayState { MET, MISSED, REST, TODAY_OPEN, UNKNOWN }

/** The last weeks of movement, kept on the phone. Keys are "yyyyMMdd". */
@Serializable
data class MovementLog(
    val days: Map<String, MovementDay> = emptyMap(),
    /** Newest first. */
    val workouts: List<MovementWorkout> = emptyList()
) {
    fun state(
        dayKey: String,
        todayKey: String,
        goal: MovementGoal,
        restDays: Set<String>,
        metToday: Boolean
    ): MovementDayState {
        val day = days[dayKey]
        return when {
            dayKey == todayKey && metToday -> MovementDayState.MET
            day?.isMet(goal) == true -> MovementDayState.MET
            dayKey in restDays -> MovementDayState.REST
            dayKey == todayKey -> MovementDayState.TODAY_OPEN
            day == null -> MovementDayState.UNKNOWN
            else -> MovementDayState.MISSED
        }
    }

    /**
     * Days in a row the goal was met, up to today. Rest days neither count nor
     * break it, and today only counts once it is met.
     */
    fun streak(todayKey: String, goal: MovementGoal, restDays: Set<String>, metToday: Boolean): Int {
        var count = 0
        for (key in lastDays(todayKey, KEEP_DAYS).asReversed()) {
            when (state(key, todayKey, goal, restDays, metToday)) {
                MovementDayState.MET -> count++
                MovementDayState.REST, MovementDayState.TODAY_OPEN -> Unit
                MovementDayState.MISSED, MovementDayState.UNKNOWN -> return count
            }
        }
        return count
    }

    /** Average steps of the known days in [keys]. Today is still running, so it is left out. */
    fun averageSteps(keys: List<String>, todayKey: String): Int? =
        keys.filter { it != todayKey }.mapNotNull { days[it]?.steps }
            .takeIf { it.isNotEmpty() }?.average()?.toInt()

    fun pruned(todayKey: String): MovementLog {
        val oldest = lastDays(todayKey, KEEP_DAYS).firstOrNull() ?: return this
        return MovementLog(
            days.filterKeys { it >= oldest },
            workouts.filter { it.dayKey >= oldest }.sortedByDescending { it.dayKey }
        )
    }

    companion object {
        /** How far back Garmin answers in one request. */
        const val FETCH_DAYS = 28
        const val KEEP_DAYS = 90

        /** The [count] days up to and including [todayKey], oldest first. */
        fun lastDays(todayKey: String, count: Int): List<String> {
            val today = RestDays.parse(todayKey) ?: return emptyList()
            return (count - 1 downTo 0).map {
                today.minusDays(it.toLong()).format(DateTimeFormatter.BASIC_ISO_DATE)
            }
        }
    }
}
