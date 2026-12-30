package com.infinicada.focuspocus

import android.content.Context
import android.content.SharedPreferences
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementSync
import com.infinicada.focuspocus.navigation.GoalPage

/** One goal that applies today, for Home, the widget and the reminders. */
data class GoalToday(
    val page: GoalPage,
    val done: Boolean,
    /** Steps or minutes so far, and how many it takes; 0 of 0 when there is nothing to count. */
    val amount: Int = 0,
    val target: Int = 0
)

/** The goals in use that apply today; a rest day leaves only the devotional. */
fun goalsToday(
    movementGoal: MovementGoal,
    movement: MovementStatus,
    learning: LearningStatus,
    devotional: DevotionalStatus
): List<GoalToday> = buildList {
    if (movementGoal.enabled && !(movement.restDayToday && !movement.goalMetToday)) {
        add(GoalToday(GoalPage.MOVEMENT, movement.goalMetToday, movement.progress.steps, movementGoal.steps))
    }
    if (learning.goal.enabled && !(learning.restDayToday && !learning.metToday)) {
        add(GoalToday(GoalPage.LEARNING, learning.metToday, learning.minutesToday, learning.goal.minutes))
    }
    if (devotional.enabled) add(GoalToday(GoalPage.DEVOTIONAL, devotional.today != null))
}

/** The same from what is stored on the phone, for the parts that run without a screen. */
fun readGoalsToday(context: Context, prefs: SharedPreferences): List<GoalToday> {
    val movement = ManaWell.refillGate(prefs).movement
    return goalsToday(
        if (BuildConfig.GARMIN_GOAL) movement else MovementGoal(),
        MovementSync.of(context).status(),
        Learning.status(prefs),
        DevotionalStatus(
            enabled = prefs.getBoolean(Constants.PrefsKeys.DEVOTIONAL_ENABLED, false),
            entries = DevotionalStore.of(context).entry(DayKey.today())
                ?.let { mapOf(DayKey.today() to it) }.orEmpty()
        )
    )
}
