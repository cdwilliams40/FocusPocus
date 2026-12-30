package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.LearningStatus
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.WellGateState
import com.infinicada.focuspocus.model.AppInfo
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.AppPickerDialog
import com.infinicada.focuspocus.ui.components.GOAL_FOUR_WEEKS
import com.infinicada.focuspocus.ui.components.GOAL_WEEK
import com.infinicada.focuspocus.ui.components.GoalBar
import com.infinicada.focuspocus.ui.components.GoalCardHeader
import com.infinicada.focuspocus.ui.components.GoalChartCard
import com.infinicada.focuspocus.ui.components.GoalPageScaffold
import com.infinicada.focuspocus.ui.components.GoalRangeChoice
import com.infinicada.focuspocus.ui.components.GoalWeekStrip
import com.infinicada.focuspocus.ui.components.StatTile
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.metOfDays
import com.infinicada.focuspocus.ui.formatDuration
import com.infinicada.focuspocus.ui.screens.insights.minutesText
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun names(packages: Set<String>, installedApps: List<AppInfo>): Map<String, String> =
    packages.associateWith { pkg -> installedApps.find { it.packageName == pkg }?.name ?: pkg }

/** Time in the learning apps: today, the streak, the past weeks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningScreen(
    status: LearningStatus,
    installedApps: List<AppInfo>,
    usageAccessGranted: Boolean,
    onGrantUsageAccess: () -> Unit,
    onOpenApp: (packageName: String) -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    reminder: @Composable () -> Unit = {}
) {
    var fourWeeks by rememberSaveable { mutableStateOf(false) }
    val days = remember(status.todayKey, fourWeeks) {
        GoalDays.lastDays(status.todayKey, if (fourWeeks) GOAL_FOUR_WEEKS else GOAL_WEEK)
    }
    val minutes = days.map { status.days[it]?.minutes ?: 0 }
    GoalPageScaffold(stringResource(R.string.learning_page_title), onNavigateBack, modifier) {
        item {
            AppCard {
                Text(stringResource(R.string.insights_range_today), style = MaterialTheme.typography.titleMedium)
                Hint(learningHeadline(status))
                if (status.goal.enabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LearningBar(status, installedApps)
                    Spacer(modifier = Modifier.height(16.dp))
                    GoalWeekStrip(status.todayKey, status::dayState)
                    Spacer(modifier = Modifier.height(12.dp))
                    NotCounted(status, installedApps)
                    if (status.uncounted.isNotEmpty()) {
                        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.learning_choose_apps)) }
                    }
                    if (!usageAccessGranted) {
                        UsageAccessNeeded(onGrantUsageAccess)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            names(status.goal.packages, installedApps).forEach { (pkg, name) ->
                                Button(onClick = { onOpenApp(pkg) }) {
                                    Text(stringResource(R.string.learning_open_app, name))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (status.goal.enabled) item { reminder() }
        item { GoalRangeChoice(fourWeeks, onChange = { fourWeeks = it }) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val streak = status.streak()
                    StatTile(
                        value = pluralStringResource(R.plurals.insights_streak_days, streak, streak),
                        label = stringResource(R.string.movement_streak),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = metOfDays(days.map(status::dayState)),
                        label = stringResource(R.string.movement_days_met),
                        modifier = Modifier.weight(1f)
                    )
                }
                StatTile(value = minutesText(minutes.sum()), label = stringResource(R.string.learning_total))
            }
        }
        item {
            GoalChartCard(
                title = stringResource(R.string.learning_chart),
                days = days,
                amounts = minutes,
                goal = status.goal.minutes.takeIf { status.goal.enabled },
                format = { minutesText(it) }
            )
        }
        item {
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.learning_open_settings))
            }
        }
    }
}

/** Today's learning on the Goals tab; leads to the page. */
@Composable
fun LearningHomeCard(status: LearningStatus, installedApps: List<AppInfo>, usageAccessGranted: Boolean) {
    GoalCardHeader(
        icon = Icons.Filled.School,
        title = stringResource(R.string.learning_page_title),
        headline = learningHeadline(status),
        done = status.metToday
    )
    Spacer(modifier = Modifier.height(12.dp))
    LearningBar(status, installedApps)
    Spacer(modifier = Modifier.height(16.dp))
    GoalWeekStrip(status.todayKey, status::dayState)
    if (status.waitingApps.isNotEmpty() || status.uncounted.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        NotCounted(status, installedApps)
    }
    if (!usageAccessGranted) {
        Spacer(modifier = Modifier.height(8.dp))
        Trouble(stringResource(R.string.learning_needs_usage))
    } else if (!status.goal.strict && !status.metToday && !status.restDayToday) {
        Spacer(modifier = Modifier.height(12.dp))
        Hint(stringResource(R.string.well_slowed_movement))
    }
}

@Composable
private fun LearningBar(status: LearningStatus, installedApps: List<AppInfo>) = GoalBar(
    label = names(status.goal.packages, installedApps).values.joinToString(", "),
    value = stringResource(R.string.movement_minutes_of, status.minutesToday, status.goal.minutes),
    fraction = status.minutesToday.toFloat() / status.goal.minutes
)

/** Why time in some apps left the goal where it was. */
@Composable
private fun NotCounted(status: LearningStatus, installedApps: List<AppInfo>) {
    if (status.waitingApps.isNotEmpty()) {
        Hint(
            stringResource(
                R.string.learning_waiting,
                names(status.waitingApps, installedApps).values.joinToString(", "),
                formatDuration(
                    GuardStatus.minutesUntil(status.waitingUntilMillis, System.currentTimeMillis()).coerceAtLeast(1)
                )
            )
        )
    }
    if (status.uncounted.isNotEmpty()) {
        val names = names(status.uncounted.keys, installedApps)
        Hint(
            stringResource(
                R.string.learning_uncounted,
                status.uncounted.map { (pkg, minutes) -> "${names[pkg]} (${minutesText(minutes)})" }.joinToString(", ")
            )
        )
    }
}

/** Where today stands, in one line. */
@Composable
private fun learningHeadline(status: LearningStatus): String {
    val streak = status.streak()
    return when {
        !status.goal.enabled -> stringResource(R.string.movement_goal_off)
        status.metToday && streak > 1 -> pluralStringResource(R.plurals.movement_met_streak, streak, streak)
        status.metToday -> stringResource(R.string.learning_met)
        status.restDayToday -> stringResource(R.string.learning_rest_today)
        else -> stringResource(
            R.string.learning_to_go, (status.goal.minutes - status.minutesToday).coerceAtLeast(0)
        )
    }
}

@Composable
private fun UsageAccessNeeded(onGrant: () -> Unit) {
    Trouble(stringResource(R.string.learning_needs_usage))
    Spacer(modifier = Modifier.height(8.dp))
    Button(onClick = onGrant) { Text(stringResource(R.string.productive_grant_usage)) }
}

/**
 * Settings for the daily learning goal. The controls show the goal being
 * steered towards; easier terms wait 24 hours.
 */
@Composable
fun LearningGoalCard(
    gateState: WellGateState,
    todayKey: String,
    /** Without the limited apps: time bought from the bank isn't learning. */
    installedApps: List<AppInfo>,
    usageAccessGranted: Boolean,
    onGrantUsageAccess: () -> Unit,
    onGoalChanged: (LearningGoal) -> Unit,
    onKeepGoal: () -> Unit,
    onSetRestDay: (dayKey: String, rest: Boolean) -> Unit
) {
    val goal = gateState.target.learning
    val enforced = gateState.enforced.learning
    var showPicker by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(gateState) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    AppCard {
        Hint(stringResource(R.string.learning_desc))
        Spacer(modifier = Modifier.height(12.dp))
        if (!usageAccessGranted) {
            UsageAccessNeeded(onGrantUsageAccess)
            Spacer(modifier = Modifier.height(12.dp))
        }
        Text(stringResource(R.string.learning_apps))
        Hint(
            if (goal.packages.isEmpty()) stringResource(R.string.learning_no_apps)
            else names(goal.packages, installedApps).values.joinToString(", ")
        )
        TextButton(onClick = { showPicker = true }) { Text(stringResource(R.string.productive_choose)) }

        SwitchRow(
            title = stringResource(R.string.learning_enable),
            description = stringResource(R.string.movement_enable_desc),
            checked = goal.enabled,
            // Without an app there would be no way to meet the goal.
            enabled = goal.packages.isNotEmpty() || enforced.enabled,
            onCheckedChange = { onGoalChanged(goal.copy(enabled = it)) }
        )

        if (goal.enabled) {
            Spacer(modifier = Modifier.height(12.dp))
            var minutes by remember(goal.minutes) { mutableFloatStateOf(goal.minutes.toFloat()) }
            Text(stringResource(R.string.learning_minutes, minutes.roundToInt()))
            Slider(
                value = minutes,
                onValueChange = {
                    minutes = (it / LearningGoal.MINUTES_INCREMENT).roundToInt() *
                        LearningGoal.MINUTES_INCREMENT.toFloat()
                },
                onValueChangeFinished = { onGoalChanged(goal.copy(minutes = minutes.roundToInt())) },
                valueRange = LearningGoal.MIN_MINUTES.toFloat()..LearningGoal.MAX_MINUTES.toFloat(),
                steps = (LearningGoal.MAX_MINUTES - LearningGoal.MIN_MINUTES) /
                    LearningGoal.MINUTES_INCREMENT - 1,
                modifier = Modifier.fillMaxWidth()
            )
            SwitchRow(
                title = stringResource(R.string.movement_strict),
                description = stringResource(R.string.movement_strict_desc),
                checked = goal.strict,
                onCheckedChange = { onGoalChanged(goal.copy(strict = it)) }
            )
            Spacer(modifier = Modifier.height(12.dp))
            RestDayPicker(todayKey, gateState.enforced.restDays, onSetRestDay)
        }

        Spacer(modifier = Modifier.height(12.dp))
        val pending = gateState.pending?.takeIf { it.gate.learning != enforced }
        if (pending != null) {
            Text(
                stringResource(
                    R.string.learning_pending,
                    formatDuration(GuardStatus.minutesUntil(pending.appliesAtMillis, now).coerceAtLeast(1)),
                    enforced.minutes,
                    names(enforced.packages, installedApps).values.joinToString(", ")
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
            TextButton(onClick = onKeepGoal) { Text(stringResource(R.string.movement_keep)) }
        } else {
            Hint(stringResource(R.string.learning_cooling_note))
        }
    }

    if (showPicker) {
        AppPickerDialog(
            installedApps = installedApps,
            title = stringResource(R.string.productive_choose),
            initialSelection = goal.packages.toList(),
            onConfirm = { picked ->
                showPicker = false
                onGoalChanged(goal.copy(packages = picked.toSet()))
            },
            onDismiss = { showPicker = false }
        )
    }
}
