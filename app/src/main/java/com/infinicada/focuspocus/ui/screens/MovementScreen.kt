package com.infinicada.focuspocus.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.movement.MovementDayState
import com.infinicada.focuspocus.movement.MovementLog
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementWorkout
import com.infinicada.focuspocus.ui.components.AppBackground
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.IconBadge
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.StatTile
import com.infinicada.focuspocus.ui.screens.insights.DayBarChart
import com.infinicada.focuspocus.ui.screens.insights.dayLabel
import com.infinicada.focuspocus.ui.screens.insights.minutesText
import java.time.format.DateTimeFormatter

private const val WEEK = 7
private const val MAX_WORKOUTS_SHOWN = 10

/** Older than this, missing steps are probably still on the watch. */
private const val STALE_SYNC_MS = 30 * 60_000L

/** Steps and workouts from Garmin: today, the streak, the past weeks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementScreen(
    goal: MovementGoal,
    status: MovementStatus,
    checking: Boolean,
    nowMillis: Long,
    onCheckNow: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var fourWeeks by rememberSaveable { mutableStateOf(false) }
    val days = remember(status.todayKey, fourWeeks) {
        MovementLog.lastDays(status.todayKey, if (fourWeeks) MovementLog.FETCH_DAYS else WEEK)
    }
    AppBackground(modifier = modifier) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(stringResource(R.string.movement_page_title), style = MaterialTheme.typography.headlineSmall)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.nav_back)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { TodayCard(goal, status, checking, nowMillis, onCheckNow, onOpenSettings) }
                item { RangeChoice(fourWeeks, onChange = { fourWeeks = it }) }
                item { Tiles(goal, status, days) }
                item {
                    ChartCard(
                        title = stringResource(R.string.movement_steps_chart),
                        days = days,
                        amounts = days.map { status.log.days[it]?.steps ?: 0 },
                        goal = goal.steps.takeIf { goal.enabled },
                        format = { stringResource(R.string.movement_steps_value, it) }
                    )
                }
                item {
                    ChartCard(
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
            MovementWeekStrip(goal, status)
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
private fun RangeChoice(fourWeeks: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(R.string.insights_range_week, R.string.movement_range_four_weeks).forEachIndexed { i, label ->
            SegmentedButton(
                selected = fourWeeks == (i == 1),
                onClick = { onChange(i == 1) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
                icon = {}
            ) { Text(stringResource(label)) }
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
                    value = metOfDays(goal, status, days),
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

/** "5 of 7": rest days and days without data aren't counted against the user. */
@Composable
private fun metOfDays(goal: MovementGoal, status: MovementStatus, days: List<String>): String {
    val states = days.map { status.dayState(it, goal) }
    val met = states.count { it == MovementDayState.MET }
    val counted = states.count { it != MovementDayState.REST && it != MovementDayState.UNKNOWN }
    return stringResource(R.string.movement_met_of, met, counted)
}

@Composable
private fun ChartCard(
    title: String,
    days: List<String>,
    amounts: List<Int>,
    goal: Int?,
    format: @Composable (Int) -> String
) {
    AppCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        DayBarChart(
            days = days,
            values = amounts.map { intArrayOf(it) },
            seriesNames = listOf(title),
            colors = listOf(MaterialTheme.colorScheme.primary),
            format = format,
            goal = goal
        )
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

/** Today's movement on the home tab; leads to the page. */
@Composable
fun MovementHomeCard(
    goal: MovementGoal,
    status: MovementStatus,
    nowMillis: Long
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            if (status.goalMetToday) Icons.Filled.Check else Icons.AutoMirrored.Filled.DirectionsRun
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.movement_page_title), style = MaterialTheme.typography.titleMedium)
            Hint(movementHeadline(goal, status))
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    MovementBars(goal, status)
    if (goal.enabled) {
        Spacer(modifier = Modifier.height(16.dp))
        MovementWeekStrip(goal, status)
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
    Bar(
        label = stringResource(R.string.movement_steps_label),
        value = if (goal.enabled) {
            stringResource(R.string.movement_steps_of, status.progress.steps, goal.steps)
        } else {
            stringResource(R.string.movement_number, status.progress.steps)
        },
        fraction = (status.progress.steps.toFloat() / goal.steps).takeIf { goal.enabled }
    )
    Spacer(modifier = Modifier.height(12.dp))
    Bar(
        label = stringResource(R.string.movement_workout_label),
        value = if (goal.enabled) {
            stringResource(R.string.movement_minutes_of, status.progress.workoutMinutes, goal.workoutMinutes)
        } else {
            minutesText(status.progress.workoutMinutes)
        },
        fraction = (status.progress.workoutMinutes.toFloat() / goal.workoutMinutes).takeIf { goal.enabled }
    )
}

@Composable
private fun Bar(label: String, value: String, fraction: Float?) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (fraction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics { }
        )
    }
}

/** The last seven days as circles: a tick for met, a bed for a rest day, empty for missed. */
@Composable
private fun MovementWeekStrip(goal: MovementGoal, status: MovementStatus) {
    val locale = LocalLocale.current.platformLocale
    val letter = remember(locale) { DateTimeFormatter.ofPattern("EEEEE", locale) }
    Row(modifier = Modifier.fillMaxWidth()) {
        MovementLog.lastDays(status.todayKey, WEEK).forEach { key ->
            val state = status.dayState(key, goal)
            val description = dayLabel(key) + ": " + stringResource(
                when (state) {
                    MovementDayState.MET -> R.string.movement_day_met
                    MovementDayState.MISSED -> R.string.movement_day_missed
                    MovementDayState.REST -> R.string.movement_day_rest
                    MovementDayState.TODAY_OPEN -> R.string.movement_day_open
                    MovementDayState.UNKNOWN -> R.string.movement_day_unknown
                }
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }
            ) {
                DayCircle(state)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    RestDays.parse(key)?.format(letter).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (key == status.todayKey) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DayCircle(state: MovementDayState) {
    val colors = MaterialTheme.colorScheme
    val look = Modifier.size(28.dp).let {
        when (state) {
            MovementDayState.MET -> it.background(colors.primary, CircleShape)
            MovementDayState.REST -> it.background(colors.secondaryContainer, CircleShape)
            MovementDayState.MISSED -> it.background(colors.surfaceContainerHighest, CircleShape)
            MovementDayState.TODAY_OPEN -> it.border(2.dp, colors.primary, CircleShape)
            MovementDayState.UNKNOWN -> it.border(1.dp, colors.outlineVariant, CircleShape)
        }
    }
    Box(contentAlignment = Alignment.Center, modifier = look) {
        when (state) {
            MovementDayState.MET ->
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
            MovementDayState.REST ->
                Icon(Icons.Filled.Hotel, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(16.dp))
            else -> Unit
        }
    }
}
