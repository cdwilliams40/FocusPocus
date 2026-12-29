package com.infinicada.focuspocus.limit

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The daily movement goal: until it is met, the Mana Well refills at half
 * speed, or not at all when [strict]. Either half of the goal meets it.
 */
data class MovementGoal(
    val enabled: Boolean = false,
    val steps: Int = DEFAULT_STEPS,
    /** Minutes of recorded workouts. */
    val workoutMinutes: Int = DEFAULT_WORKOUT_MINUTES,
    /** No refill at all until the goal is met, instead of half speed. */
    val strict: Boolean = false
) {
    fun isMetBy(stepsToday: Int, workoutMinutesToday: Int): Boolean =
        stepsToday >= steps || workoutMinutesToday >= workoutMinutes

    fun sanitized(): MovementGoal = copy(
        steps = steps.coerceIn(MIN_STEPS, MAX_STEPS),
        workoutMinutes = workoutMinutes.coerceIn(MIN_WORKOUT_MINUTES, MAX_WORKOUT_MINUTES)
    )

    /** True when no term of this goal is easier than [other]'s. */
    fun atLeastAsStrictAs(other: MovementGoal): Boolean =
        !other.enabled || (
            enabled && steps >= other.steps && workoutMinutes >= other.workoutMinutes &&
                (strict || !other.strict)
            )

    /**
     * What applies at once when moving from this goal to [wanted]: every
     * term that gets harder. The rest waits with the other Well loosenings.
     */
    fun tightenedBy(wanted: MovementGoal): MovementGoal =
        if (!enabled) wanted
        else MovementGoal(
            enabled = true,
            steps = maxOf(steps, wanted.steps),
            workoutMinutes = maxOf(workoutMinutes, wanted.workoutMinutes),
            strict = strict || wanted.strict
        )

    companion object {
        const val DEFAULT_STEPS = 6_000
        const val MIN_STEPS = 2_000
        const val MAX_STEPS = 20_000
        const val STEPS_INCREMENT = 500

        const val DEFAULT_WORKOUT_MINUTES = 20
        const val MIN_WORKOUT_MINUTES = 10
        const val MAX_WORKOUT_MINUTES = 90
        const val WORKOUT_INCREMENT = 5
    }
}

/**
 * Planned days off from the movement goal: a few a month, for illness or
 * recovery, chosen no later than the day before. Pure date rules; the dates
 * are stored by [ManaWell] as "yyyyMMdd" keys.
 */
object RestDays {
    const val PER_MONTH = 3

    /** How far ahead a rest day can be planned. */
    const val DAYS_AHEAD = 7L

    /** Past days are kept this long: an untouched Well still refills across them. */
    private const val KEEP_DAYS = 40L

    private val KEY: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    /** Rest days left in the month of [dayKey]. */
    fun leftInMonthOf(dayKey: String, planned: Set<String>): Int =
        (PER_MONTH - planned.count { it.take(6) == dayKey.take(6) }).coerceAtLeast(0)

    fun canAdd(dayKey: String, planned: Set<String>, todayKey: String): Boolean {
        val day = parse(dayKey) ?: return false
        val today = parse(todayKey) ?: return false
        return dayKey !in planned &&
            day.isAfter(today) && !day.isAfter(today.plusDays(DAYS_AHEAD)) &&
            leftInMonthOf(dayKey, planned) > 0
    }

    /** The days that can be planned from [todayKey]: tomorrow and the week after. */
    fun plannableFrom(todayKey: String): List<String> {
        val today = parse(todayKey) ?: return emptyList()
        return (1..DAYS_AHEAD).map { today.plusDays(it).format(KEY) }
    }

    fun prune(planned: Set<String>, todayKey: String): Set<String> {
        val oldest = parse(todayKey)?.minusDays(KEEP_DAYS)?.format(KEY) ?: return planned
        return planned.filterTo(sortedSetOf()) { it >= oldest }
    }

    fun parse(dayKey: String): LocalDate? = try {
        LocalDate.parse(dayKey, KEY)
    } catch (_: Exception) {
        null
    }
}
