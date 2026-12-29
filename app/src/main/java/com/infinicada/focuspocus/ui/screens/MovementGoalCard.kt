package com.infinicada.focuspocus.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.limit.WellGateState
import com.infinicada.focuspocus.movement.GarminFailure
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.IconBadge
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val GARMIN_KEY_PAGE = "https://connect.garmin.com/app/settings/personalApiToken"
private val KEY_LIFETIMES_DAYS = listOf(30, 90, 180, 365)

/**
 * Settings for the daily movement goal. Like the Well card, the controls show
 * the goal being steered towards; easier terms wait 24 hours.
 */
@Composable
fun MovementGoalCard(
    gateState: WellGateState,
    status: MovementStatus,
    checking: Boolean,
    onGoalChanged: (MovementGoal) -> Unit,
    onKeepGoal: () -> Unit,
    onSetRestDay: (dayKey: String, rest: Boolean) -> Unit,
    onSaveKey: (key: String, validDays: Int) -> Boolean,
    onRemoveKey: () -> Unit,
    onCheckNow: () -> Unit
) {
    val goal = gateState.target.movement
    val enforced = gateState.enforced.movement
    var showKeyDialog by remember { mutableStateOf(false) }
    var showRemoveDialog by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = System.currentTimeMillis()
        }
    }

    AppCard {
        Column {
            Hint(stringResource(R.string.movement_desc))

            Spacer(modifier = Modifier.height(12.dp))
            if (status.connected) {
                Text(stringResource(R.string.movement_garmin_connected))
                if (status.failure == null && status.lastSuccessMillis > 0L) {
                    Hint(
                        stringResource(
                            R.string.movement_today,
                            status.progress.steps, status.progress.workoutMinutes
                        )
                    )
                }
                MovementTrouble(status, now)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onCheckNow, enabled = !checking) {
                        Text(
                            stringResource(
                                if (checking) R.string.movement_checking else R.string.movement_check_now
                            )
                        )
                    }
                    TextButton(onClick = { showKeyDialog = true }) {
                        Text(stringResource(R.string.movement_key_replace))
                    }
                    TextButton(onClick = { showRemoveDialog = true }) {
                        Text(stringResource(R.string.movement_key_remove))
                    }
                }
            } else {
                Hint(stringResource(R.string.movement_connect_desc))
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { showKeyDialog = true }) {
                    Text(stringResource(R.string.movement_connect))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            SwitchRow(
                title = stringResource(R.string.movement_enable),
                description = stringResource(R.string.movement_enable_desc),
                checked = goal.enabled,
                // Without Garmin there would be no way to meet the goal.
                enabled = status.connected || goal.enabled || enforced.enabled,
                onCheckedChange = { onGoalChanged(goal.copy(enabled = it)) }
            )

            if (goal.enabled) {
                Spacer(modifier = Modifier.height(12.dp))
                var steps by remember(goal.steps) { mutableFloatStateOf(goal.steps.toFloat()) }
                Text(stringResource(R.string.movement_steps, steps.roundToInt()))
                Slider(
                    value = steps,
                    onValueChange = {
                        steps = (it / MovementGoal.STEPS_INCREMENT).roundToInt() *
                            MovementGoal.STEPS_INCREMENT.toFloat()
                    },
                    onValueChangeFinished = { onGoalChanged(goal.copy(steps = steps.roundToInt())) },
                    valueRange = MovementGoal.MIN_STEPS.toFloat()..MovementGoal.MAX_STEPS.toFloat(),
                    steps = (MovementGoal.MAX_STEPS - MovementGoal.MIN_STEPS) /
                        MovementGoal.STEPS_INCREMENT - 1,
                    modifier = Modifier.fillMaxWidth()
                )
                var minutes by remember(goal.workoutMinutes) {
                    mutableFloatStateOf(goal.workoutMinutes.toFloat())
                }
                Text(stringResource(R.string.movement_workout, minutes.roundToInt()))
                Slider(
                    value = minutes,
                    onValueChange = {
                        minutes = (it / MovementGoal.WORKOUT_INCREMENT).roundToInt() *
                            MovementGoal.WORKOUT_INCREMENT.toFloat()
                    },
                    onValueChangeFinished = {
                        onGoalChanged(goal.copy(workoutMinutes = minutes.roundToInt()))
                    },
                    valueRange = MovementGoal.MIN_WORKOUT_MINUTES.toFloat()..
                        MovementGoal.MAX_WORKOUT_MINUTES.toFloat(),
                    steps = (MovementGoal.MAX_WORKOUT_MINUTES - MovementGoal.MIN_WORKOUT_MINUTES) /
                        MovementGoal.WORKOUT_INCREMENT - 1,
                    modifier = Modifier.fillMaxWidth()
                )
                Hint(stringResource(R.string.movement_workout_note))
                Spacer(modifier = Modifier.height(12.dp))
                SwitchRow(
                    title = stringResource(R.string.movement_strict),
                    description = stringResource(R.string.movement_strict_desc),
                    checked = goal.strict,
                    enabled = true,
                    onCheckedChange = { onGoalChanged(goal.copy(strict = it)) }
                )
                Spacer(modifier = Modifier.height(12.dp))
                RestDayPicker(status.todayKey, gateState.enforced.restDays, onSetRestDay)
            }

            Spacer(modifier = Modifier.height(12.dp))
            val pending = gateState.pending?.takeIf { it.gate.movement != enforced }
            if (pending != null) {
                Text(
                    stringResource(
                        R.string.movement_pending,
                        formatDuration(
                            GuardStatus.minutesUntil(pending.appliesAtMillis, now).coerceAtLeast(1)
                        ),
                        enforced.steps, enforced.workoutMinutes
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
                TextButton(onClick = onKeepGoal) { Text(stringResource(R.string.movement_keep)) }
            } else {
                Hint(stringResource(R.string.movement_cooling_note))
            }
        }
    }

    if (showKeyDialog) {
        GarminKeyDialog(
            onSave = { key, days -> onSaveKey(key, days).also { if (it) showKeyDialog = false } },
            onDismiss = { showKeyDialog = false }
        )
    }
    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            title = { Text(stringResource(R.string.movement_key_remove_title)) },
            text = { Text(stringResource(R.string.movement_key_remove_message)) },
            confirmButton = {
                Button(onClick = { showRemoveDialog = false; onRemoveKey() }) {
                    Text(stringResource(R.string.movement_key_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

/** Today's movement, on the home tab. */
@Composable
fun MovementProgressLines(goal: MovementGoal, status: MovementStatus, nowMillis: Long) {
    val settled = status.restDayToday || status.goalMetToday
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            if (status.goalMetToday) Icons.Filled.Check else Icons.AutoMirrored.Filled.DirectionsRun
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.movement_title), style = MaterialTheme.typography.titleMedium)
            Hint(
                when {
                    status.restDayToday -> stringResource(R.string.movement_rest_today)
                    status.goalMetToday -> stringResource(R.string.movement_met)
                    else -> stringResource(
                        R.string.movement_progress,
                        status.progress.steps, goal.steps,
                        status.progress.workoutMinutes, goal.workoutMinutes
                    )
                }
            )
        }
    }
    if (!settled) {
        Spacer(modifier = Modifier.height(12.dp))
        // Either half meets the goal, so the bar follows whichever is closer.
        val fraction = maxOf(
            status.progress.steps.toFloat() / goal.steps,
            status.progress.workoutMinutes.toFloat() / goal.workoutMinutes
        ).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { fraction },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().height(8.dp)
        )
        if (!goal.strict) {
            Spacer(modifier = Modifier.height(8.dp))
            Hint(stringResource(R.string.well_slowed_movement))
        }
    }
    if (!status.connected) Trouble(stringResource(R.string.movement_not_connected))
    else MovementTrouble(status, nowMillis)
}

@Composable
private fun MovementTrouble(status: MovementStatus, nowMillis: Long) {
    when (status.failure) {
        GarminFailure.KEY_REJECTED -> Trouble(stringResource(R.string.movement_failure_key))
        GarminFailure.RATE_LIMITED -> Trouble(stringResource(R.string.movement_failure_rate))
        GarminFailure.OFFLINE -> Trouble(stringResource(R.string.movement_failure_offline))
        GarminFailure.UNEXPECTED -> Trouble(stringResource(R.string.movement_failure_other))
        null -> Unit
    }
    val daysLeft = status.keyDaysLeftIfSoon(nowMillis)
    if (daysLeft != null && status.failure != GarminFailure.KEY_REJECTED) {
        Trouble(
            if (daysLeft == 0) stringResource(R.string.movement_key_expiring_today)
            else pluralStringResource(R.plurals.movement_key_expiring, daysLeft, daysLeft)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestDayPicker(
    todayKey: String,
    restDays: Set<String>,
    onSetRestDay: (dayKey: String, rest: Boolean) -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val format = remember(locale) { DateTimeFormatter.ofPattern("EEE d", locale) }
    Text(stringResource(R.string.movement_rest_title))
    Hint(stringResource(R.string.movement_rest_desc, RestDays.PER_MONTH))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RestDays.plannableFrom(todayKey).forEach { day ->
            val planned = day in restDays
            FilterChip(
                selected = planned,
                enabled = planned || RestDays.canAdd(day, restDays, todayKey),
                onClick = { onSetRestDay(day, !planned) },
                label = { Text(RestDays.parse(day)?.format(format) ?: day) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GarminKeyDialog(
    onSave: (key: String, validDays: Int) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    // Plain remember: a saveable would write the key into the saved instance state.
    var key by remember { mutableStateOf("") }
    var validDays by remember { mutableIntStateOf(KEY_LIFETIMES_DAYS.last()) }
    var refused by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.movement_connect)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.movement_key_steps),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, GARMIN_KEY_PAGE.toUri()))
                    }
                }) { Text(stringResource(R.string.movement_key_open_garmin)) }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; refused = false },
                    label = { Text(stringResource(R.string.movement_key_label)) },
                    singleLine = true,
                    isError = refused,
                    supportingText = {
                        Text(
                            stringResource(
                                if (refused) R.string.movement_key_invalid else R.string.movement_key_private
                            )
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(R.string.movement_key_lifetime),
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KEY_LIFETIMES_DAYS.forEach { days ->
                        FilterChip(
                            selected = days == validDays,
                            onClick = { validDays = days },
                            label = {
                                Text(
                                    if (days == 365) stringResource(R.string.movement_key_one_year)
                                    else pluralStringResource(R.plurals.movement_key_days, days, days)
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { refused = !onSave(key, validDays) }, enabled = key.isNotBlank()) {
                Text(stringResource(R.string.movement_key_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun Hint(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun Trouble(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.error
)
