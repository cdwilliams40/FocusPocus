package com.infinicada.focuspocus.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementWorkout
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.GOAL_FOUR_WEEKS
import com.infinicada.focuspocus.ui.components.GOAL_WEEK
import com.infinicada.focuspocus.ui.components.GoalBar
import com.infinicada.focuspocus.ui.components.GoalCardHeader
import com.infinicada.focuspocus.ui.components.GoalChartCard
import com.infinicada.focuspocus.ui.components.GoalPageScaffold
import com.infinicada.focuspocus.ui.components.GoalRangeChoice
import com.infinicada.focuspocus.ui.components.GoalWeekStrip
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.StatTile
import com.infinicada.focuspocus.ui.components.metOfDays
import com.infinicada.focuspocus.ui.screens.insights.dayLabel
import com.infinicada.focuspocus.ui.screens.insights.minutesText

private const val MAX_WORKOUTS_SHOWN = 10

/** Older than this, missing steps are probably still on the watch. */
private const val STALE_SYNC_MS = 30 * 60_000L

/** Steps and workouts from Garmin: today, the streak, the past weeks. */
@Composable
fun MovementScreen(
    goal: MovementGoal,
    status: MovementStatus,
    checking: Boolean,
    nowMillis: Long,
    onCheckNow: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    reminder: @Composable () -> Unit = {}
) {
    var fourWeeks by rememberSaveable { mutableStateOf(false) }
    val days = remember(status.todayKey, fourWeeks) {
        GoalDays.lastDays(status.todayKey, if (fourWeeks) GOAL_FOUR_WEEKS else GOAL_WEEK)
    }
    GoalPageScaffold(stringResource(R.string.movement_page_title), onNavigateBack, modifier) {
        item { TodayCard(goal, status, checking, nowMillis, onCheckNow, onOpenSettings) }
        if (goal.enabled) item { reminder() }
        item { GoalRangeChoice(fourWeeks, onChange = { fourWeeks = it }) }
        item { Tiles(goal, status, days) }
        item {
            GoalChartCard(
                title = stringResource(R.string.movement_steps_chart),
                days = days,
                amounts = days.map { status.log.days[it]?.steps ?: 0 },
                goal = goal.steps.takeIf { goal.enabled },
                format = { stringResource(R.string.movement_steps_value, it) }
            )
        }
        item {
            GoalChartCard(
                title = stringResource(R.string.movement_workout_chart),
                days = days,
                amounts = days.map { status.log.days[it]?.workoutMinutes ?: 0 },
                goal = goal.workoutMinutes.takeIf { goal.enabled },
                format = { minutesText(it) }
            )
        }
        item { WorkoutList(status.log.workouts.filter { it.dayKey in days }) }
        item {
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.movement_open_settings))
            }
        }
    }
}

@Composable
private fun TodayCard(
    goal: MovementGoal,
    status: MovementStatus,
    checking: Boolean,
    nowMillis: Long,
    onCheckNow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    AppCard {
        Text(stringResource(R.string.insights_range_today), style = MaterialTheme.typography.titleMedium)
        Hint(movementHeadline(goal, status))
        Spacer(modifier = Modifier.height(12.dp))
        MovementBars(goal, status)
        if (goal.enabled) {
            Spacer(modifier = Modifier.height(16.dp))
            GoalWeekStrip(status.todayKey, { status.dayState(it, goal) })
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (status.connected) {
            MovementTrouble(status, nowMillis)
            if (nowMillis - status.watchSyncedMillis > STALE_SYNC_MS && status.watchSyncedMillis > 0L) {
                Hint(stringResource(R.string.movement_sync_tip))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (status.lastSuccessMillis > 0L) {
                        Hint(stringResource(R.string.movement_updated, ago(status.lastSuccessMillis, nowMillis)))
                    }
                    if (status.watchSyncedMillis > 0L) {
                        Hint(stringResource(R.string.movement_watch_synced, ago(status.watchSyncedMillis, nowMillis)))
                    }
                }
                TextButton(onClick = onCheckNow, enabled = !checking) {
                    Text(
                        stringResource(if (checking) R.string.movement_checking else R.string.movement_check_now)
                    )
                }
            }
        } else {
            Hint(stringResource(R.string.movement_connect_desc))
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onOpenSettings) { Text(stringResource(R.string.movement_connect)) }
        }
    }
}

@Composable
private fun Tiles(goal: MovementGoal, status: MovementStatus, days: List<String>) {
    val average = status.log.averageSteps(days, status.todayKey)
    val workoutMinutes = days.sumOf { status.log.days[it]?.workoutMinutes ?: 0 }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (goal.enabled) {
            val streak = status.streak(goal)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    value = pluralStringResource(R.plurals.insights_streak_days, streak, streak),
                    label = stringResource(R.string.movement_streak),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = metOfDays(days.map { status.dayState(it, goal) }),
                    label = stringResource(R.string.movement_days_met),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                value = average?.let { stringResource(R.string.movement_number, it) } ?: "–",
                label = stringResource(R.string.movement_average_steps),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = minutesText(workoutMinutes),
                label = stringResource(R.string.movement_workout_time),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WorkoutList(workouts: List<MovementWorkout>) {
    SectionHeader(stringResource(R.string.movement_workouts))
    Spacer(modifier = Modifier.height(8.dp))
    AppCard {
        if (workouts.isEmpty()) {
            Hint(stringResource(R.string.movement_no_workouts))
        }
        workouts.take(MAX_WORKOUTS_SHOWN).forEachIndexed { i, workout ->
            if (i > 0) Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        workout.name.ifBlank { stringResource(R.string.movement_workout_unnamed) },
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Hint(
                        dayLabel(workout.dayKey) +
                            if (workout.manual == true) " · " + stringResource(R.string.movement_workout_manual) else ""
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(minutesText(workout.minutes), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Today's movement on the Goals tab; leads to the page. */
@Composable
fun MovementHomeCard(
    goal: MovementGoal,
    status: MovementStatus,
    nowMillis: Long
) {
    GoalCardHeader(
        icon = Icons.AutoMirrored.Filled.DirectionsRun,
        title = stringResource(R.string.movement_page_title),
        headline = movementHeadline(goal, status),
        done = status.goalMetToday
    )
    Spacer(modifier = Modifier.height(12.dp))
    MovementBars(goal, status)
    if (goal.enabled) {
        Spacer(modifier = Modifier.height(16.dp))
        GoalWeekStrip(status.todayKey, { status.dayState(it, goal) })
        if (!goal.strict && !status.goalMetToday && !status.restDayToday) {
            Spacer(modifier = Modifier.height(12.dp))
            Hint(stringResource(R.string.well_slowed_movement))
        }
    }
    if (!status.connected) Trouble(stringResource(R.string.movement_not_connected))
    else {
        MovementTrouble(status, nowMillis)
        if (status.watchSyncedMillis > 0L && nowMillis - status.watchSyncedMillis > STALE_SYNC_MS) {
            Spacer(modifier = Modifier.height(8.dp))
            Hint(stringResource(R.string.movement_watch_synced, ago(status.watchSyncedMillis, nowMillis)))
        }
    }
}

private fun ago(millis: Long, nowMillis: Long): String =
    DateUtils.getRelativeTimeSpanString(millis, maxOf(nowMillis, millis), DateUtils.MINUTE_IN_MILLIS).toString()

/** Where today stands, in one line. */
@Composable
private fun movementHeadline(goal: MovementGoal, status: MovementStatus): String {
    val streak = status.streak(goal)
    return when {
        !goal.enabled -> stringResource(R.string.movement_goal_off)
        status.goalMetToday && streak > 1 -> pluralStringResource(R.plurals.movement_met_streak, streak, streak)
        status.goalMetToday -> stringResource(R.string.movement_met)
        status.restDayToday -> stringResource(R.string.movement_rest_today)
        else -> stringResource(
            R.string.movement_to_go,
            (goal.steps - status.progress.steps).coerceAtLeast(0),
            (goal.workoutMinutes - status.progress.workoutMinutes).coerceAtLeast(0)
        )
    }
}

/** Steps and workout minutes, each against its half of the goal. */
@Composable
private fun MovementBars(goal: MovementGoal, status: MovementStatus) {
    GoalBar(
        label = stringResource(R.string.movement_steps_label),
        value = if (goal.enabled) {
            stringResource(R.string.movement_steps_of, status.progress.steps, goal.steps)
        } else {
            stringResource(R.string.movement_number, status.progress.steps)
        },
        fraction = (status.progress.steps.toFloat() / goal.steps).takeIf { goal.enabled }
    )
    Spacer(modifier = Modifier.height(12.dp))
    GoalBar(
        label = stringResource(R.string.movement_workout_label),
        value = if (goal.enabled) {
            stringResource(R.string.movement_minutes_of, status.progress.workoutMinutes, goal.workoutMinutes)
        } else {
            minutesText(status.progress.workoutMinutes)
        },
        fraction = (status.progress.workoutMinutes.toFloat() / goal.workoutMinutes).takeIf { goal.enabled }
    )
}
