package com.infinicada.focuspocus.movement

import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.MovementGoal
import kotlinx.serialization.Serializable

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
    ): GoalDayState {
        val met = if (dayKey == todayKey && metToday) true else days[dayKey]?.isMet(goal)
        return GoalDays.state(dayKey, todayKey, met, restDays)
    }

    fun streak(todayKey: String, goal: MovementGoal, restDays: Set<String>, metToday: Boolean): Int =
        GoalDays.streak(todayKey) { state(it, todayKey, goal, restDays, metToday) }

    /** Average steps of the known days in [keys]. Today is still running, so it is left out. */
    fun averageSteps(keys: List<String>, todayKey: String): Int? =
        keys.filter { it != todayKey }.mapNotNull { days[it]?.steps }
            .takeIf { it.isNotEmpty() }?.average()?.toInt()

    fun pruned(todayKey: String): MovementLog {
        val oldest = GoalDays.lastDays(todayKey, GoalDays.KEEP_DAYS).firstOrNull() ?: return this
        return MovementLog(
            days.filterKeys { it >= oldest },
            workouts.filter { it.dayKey >= oldest }.sortedByDescending { it.dayKey }
        )
    }

    companion object {
        /** How far back Garmin answers in one request. */
        const val FETCH_DAYS = 28
    }
}
