package com.infinicada.focuspocus.limit

/**
 * The daily learning goal: minutes spent in the chosen apps. It holds back
 * the Mana Well's refill like the [MovementGoal].
 */
data class LearningGoal(
    val enabled: Boolean = false,
    val minutes: Int = DEFAULT_MINUTES,
    /** Time in any of these counts. Without one the goal can't be on. */
    val packages: Set<String> = emptySet(),
    /** No refill at all until the goal is met, instead of half speed. */
    val strict: Boolean = false
) {
    fun sanitized(): LearningGoal {
        val apps = packages.filterTo(sortedSetOf()) { it.isNotBlank() && ',' !in it }
        return copy(
            enabled = enabled && apps.isNotEmpty(),
            minutes = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES),
            packages = apps
        )
    }

    /** True when no term of this goal is easier than [other]'s. Another app to choose from is easier. */
    fun atLeastAsStrictAs(other: LearningGoal): Boolean =
        !other.enabled || (
            enabled && minutes >= other.minutes && other.packages.containsAll(packages) &&
                (strict || !other.strict)
            )

    /**
     * What applies at once when moving from this goal to [wanted]: every term
     * that gets harder. Swapping every app for others waits as a whole, so
     * there is always one that counts.
     */
    fun tightenedBy(wanted: LearningGoal): LearningGoal =
        if (!enabled) wanted
        else LearningGoal(
            enabled = true,
            minutes = maxOf(minutes, wanted.minutes),
            packages = packages.intersect(wanted.packages).ifEmpty { packages },
            strict = strict || wanted.strict
        )

    companion object {
        const val DEFAULT_MINUTES = 15
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 90
        const val MINUTES_INCREMENT = 5
    }
}
