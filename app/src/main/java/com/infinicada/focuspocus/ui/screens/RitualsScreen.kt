package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.model.DayOfWeek
import com.infinicada.focuspocus.model.Schedule
import com.infinicada.focuspocus.parseScheduleMinutes
import com.infinicada.focuspocus.schedulesOverlap
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleListScreen(
    schedules: List<Schedule>,
    onScheduleClick: (Schedule) -> Unit,
    onCreateClick: () -> Unit,
    onDeleteSchedule: (Schedule) -> Unit,
    modifier: Modifier = Modifier,
    activeScheduleId: String? = null,
    ritualExceptions: Map<String, Set<String>> = emptyMap(),
    onRequestSkip: (Schedule, String) -> Unit = { _, _ -> },
    onCancelSkip: (String, String) -> Unit = { _, _ -> }
) {
    var deletingScheduleId by rememberSaveable { mutableStateOf<String?>(null) }
    var skippingScheduleId by rememberSaveable { mutableStateOf<String?>(null) }
    val deletingSchedule = schedules.find { it.id == deletingScheduleId && it.id != activeScheduleId }
    val skippingSchedule = schedules.find { it.id == skippingScheduleId }
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val dayDisplayFormat = remember(locale) {
        java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", locale)
    }
    fun formatDayKey(dayKey: String): String = try {
        java.time.LocalDate.parse(dayKey, java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            .format(dayDisplayFormat)
    } catch (_: Exception) {
        dayKey
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        modifier = modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateClick,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.rituals_create_content_desc)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            // Room to scroll the last card clear of the button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (schedules.isEmpty()) {
                item {
                    AppCard {
                        Text(
                            stringResource(R.string.spellbook_no_rituals),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(schedules) { schedule ->
                    val isActive = schedule.id == activeScheduleId
                    AppCard(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .clickable(enabled = !isActive) { onScheduleClick(schedule) },
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)
                    ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(schedule.name, style = MaterialTheme.typography.titleMedium)
                                    if (isActive) {
                                        Text(
                                            stringResource(R.string.label_active),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                val isOvernight = run {
                                    val startParts = schedule.effectiveStartTime.split(":")
                                    val endParts = schedule.effectiveEndTime.split(":")
                                    if (startParts.size == 2 && endParts.size == 2) {
                                        val startMins = startParts[0].toIntOrNull()?.times(60)?.plus(startParts[1].toIntOrNull() ?: 0) ?: 0
                                        val endMins = endParts[0].toIntOrNull()?.times(60)?.plus(endParts[1].toIntOrNull() ?: 0) ?: 0
                                        endMins <= startMins
                                    } else false
                                }
                                Text(
                                    if (isOvernight) "${schedule.effectiveStartTime}–${schedule.effectiveEndTime} ${stringResource(R.string.rituals_overnight_suffix)}"
                                    else "${schedule.effectiveStartTime}–${schedule.effectiveEndTime}"
                                )
                                Text(
                                    schedule.effectiveDays.sorted().joinToString {
                                        java.time.DayOfWeek.valueOf(it.name)
                                            .getDisplayName(java.time.format.TextStyle.SHORT, locale)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (schedule.unbindingTalismanId != null) {
                                    Text(stringResource(R.string.rituals_bound_to_talisman), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isActive) {
                                    Text(
                                        stringResource(R.string.rituals_cannot_edit_active),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    )
                                }
                                // Yesterday's skip is kept for overnight windows; only list upcoming ones.
                                val todayKey = com.infinicada.focuspocus.limit.DayKey.today()
                                val skipped = ritualExceptions[schedule.id].orEmpty().filter { it >= todayKey }.sorted()
                                if (skipped.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        skipped.forEach { dayKey ->
                                            AssistChip(
                                                onClick = { onCancelSkip(schedule.id, dayKey) },
                                                label = {
                                                    Text(
                                                        stringResource(R.string.rituals_skip_chip, formatDayKey(dayKey)),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = stringResource(R.string.action_cancel),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { skippingScheduleId = schedule.id }) {
                                    Text(stringResource(R.string.rituals_skip_day_button))
                                }
                                TextButton(
                                    onClick = { deletingScheduleId = schedule.id },
                                    enabled = !isActive,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text(stringResource(R.string.action_delete))
                                }
                            }
                    }
                }
        }
    }

    deletingSchedule?.let { schedule ->
        AlertDialog(
            onDismissRequest = { deletingScheduleId = null },
            title = { Text(stringResource(R.string.rituals_delete_confirm_title)) },
            text = { Text(stringResource(R.string.rituals_delete_confirm_message, schedule.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        deletingScheduleId = null
                        onDeleteSchedule(schedule)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingScheduleId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    skippingSchedule?.let { schedule ->
        val alreadySkipped = ritualExceptions[schedule.id].orEmpty()
        val candidates = remember(schedule.id, alreadySkipped) {
            com.infinicada.focuspocus.RitualExceptions.upcomingSkippableDates(schedule)
                .filterNot { it in alreadySkipped }
        }
        AlertDialog(
            onDismissRequest = { skippingScheduleId = null },
            title = { Text(stringResource(R.string.rituals_skip_dialog_title, schedule.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.rituals_skip_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (candidates.isEmpty()) {
                        Text(
                            stringResource(R.string.rituals_skip_none_available),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            candidates.take(8).forEach { dayKey ->
                                OutlinedButton(
                                    onClick = {
                                        onRequestSkip(schedule, dayKey)
                                        skippingScheduleId = null
                                    }
                                ) {
                                    Text(formatDayKey(dayKey))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { skippingScheduleId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorScreen(
    blockerLists: List<Blocker>,
    talismans: List<Talisman>,
    onSaveSchedule: (Schedule) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    scheduleToEdit: Schedule? = null,
    existingSchedules: List<Schedule> = emptyList()
) {
    val editorKey = scheduleToEdit?.id ?: "new"
    var name by rememberSaveable(editorKey) { mutableStateOf(scheduleToEdit?.name ?: "") }
    var selectedBlockerList by rememberSaveable(editorKey) {
        mutableStateOf(scheduleToEdit?.effectiveBlockerNames ?: emptyList())
    }
    val selectedBlockerNames = selectedBlockerList.toSet()
    var showBlockerDialog by rememberSaveable(editorKey) { mutableStateOf(false) }

    var selectedTalismanId by rememberSaveable(editorKey) {
        mutableStateOf(scheduleToEdit?.unbindingTalismanId)
    }
    val selectedTalisman = selectedTalismanId?.let { id -> talismans.find { it.id == id } }
    var showTalismanDialog by rememberSaveable(editorKey) { mutableStateOf(false) }

    var breaksEnabled by rememberSaveable(editorKey) { mutableStateOf(scheduleToEdit?.breaksEnabled ?: true) }
    var breakDurationMinutes by rememberSaveable(editorKey) {
        mutableIntStateOf((scheduleToEdit?.breakDurationMinutes ?: 5).coerceIn(1, 30))
    }
    var maxBreaksPerSession by rememberSaveable(editorKey) {
        mutableIntStateOf((scheduleToEdit?.maxBreaksPerSession ?: 3).coerceIn(1, 10))
    }

    var selectedDayNames by rememberSaveable(editorKey) {
        mutableStateOf<List<String>>(scheduleToEdit?.effectiveDays?.map { it.name } ?: emptyList())
    }
    val selectedDays = selectedDayNames.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }.toSet()

    // Initial times
    val (startHour, startMinute) = remember(scheduleToEdit) {
         val parts = scheduleToEdit?.effectiveStartTime?.split(":")
         if (parts != null && parts.size >= 2) {
             (parts[0].toIntOrNull() ?: 9) to (parts[1].toIntOrNull() ?: 0)
         } else {
             9 to 0
         }
    }
    val startTimeState = rememberTimePickerState(initialHour = startHour, initialMinute = startMinute)

    val (endHour, endMinute) = remember(scheduleToEdit) {
         val parts = scheduleToEdit?.effectiveEndTime?.split(":")
         if (parts != null && parts.size >= 2) {
             (parts[0].toIntOrNull() ?: 17) to (parts[1].toIntOrNull() ?: 0)
         } else {
             17 to 0
         }
    }
    val endTimeState = rememberTimePickerState(initialHour = endHour, initialMinute = endMinute)

    var showStartTimePicker by rememberSaveable(editorKey) { mutableStateOf(false) }
    var showEndTimePicker by rememberSaveable(editorKey) { mutableStateOf(false) }

    // Validate times - allow overnight schedules (end time before start time)
    val startTimeMinutes = startTimeState.hour * 60 + startTimeState.minute
    val endTimeMinutes = endTimeState.hour * 60 + endTimeState.minute
    val isOvernightSchedule = endTimeMinutes <= startTimeMinutes
    val isTimeValid = startTimeMinutes != endTimeMinutes  // Only invalid if times are identical

    // Check for schedule conflicts with existing schedules (including overnight wrap)
    val conflictingSchedule = remember(selectedDays, startTimeMinutes, endTimeMinutes, existingSchedules) {
        existingSchedules.filter { it.id != (scheduleToEdit?.id ?: "") }.find { existing ->
            val existStart = parseScheduleMinutes(existing.effectiveStartTime) ?: return@find false
            val existEnd = parseScheduleMinutes(existing.effectiveEndTime) ?: return@find false
            schedulesOverlap(
                selectedDays, startTimeMinutes, endTimeMinutes,
                existing.effectiveDays, existStart, existEnd
            )
        }
    }

    if (showBlockerDialog) {
        AlertDialog(
            onDismissRequest = { showBlockerDialog = false },
            title = { Text(stringResource(R.string.rituals_select_enchantment)) },
            text = {
                LazyColumn {
                    items(blockerLists) { blocker ->
                        val isSelected = blocker.name in selectedBlockerNames
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedBlockerList = if (isSelected) {
                                        selectedBlockerList - blocker.name
                                    } else {
                                        selectedBlockerList + blocker.name
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = isSelected,
                                onCheckedChange = {
                                    selectedBlockerList = if (isSelected) {
                                        selectedBlockerList - blocker.name
                                    } else {
                                        selectedBlockerList + blocker.name
                                    }
                                }
                            )
                            Text(blocker.name, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBlockerDialog = false }) {
                    Text(stringResource(R.string.action_done))
                }
            }
        )
    }

    if (showTalismanDialog) {
        AlertDialog(
            onDismissRequest = { showTalismanDialog = false },
            title = { Text(stringResource(R.string.rituals_select_unbinding_talisman)) },
            text = {
                LazyColumn {
                    items(talismans) { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTalismanId = tag.id
                                    showTalismanDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Nfc, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tag.name, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTalismanId = null
                                    showTalismanDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.rituals_none_unbind), modifier = Modifier.padding(start = 40.dp))
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showStartTimePicker) {
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            confirmButton = {
                Button(onClick = { showStartTimePicker = false }) { Text(stringResource(R.string.action_ok)) }
            },
            text = {
                TimePicker(state = startTimeState)
            }
        )
    }

    if (showEndTimePicker) {
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            confirmButton = {
                Button(onClick = { showEndTimePicker = false }) { Text(stringResource(R.string.action_ok)) }
            },
            text = {
                TimePicker(state = endTimeState)
            }
        )
    }

    // Scrollable: with the break sliders open the form is taller than a small
    // screen (or any screen with the keyboard up), and Save sits at the bottom.
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.rituals_name_label)) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            NavRow(
                icon = Icons.Filled.Block,
                title = stringResource(R.string.home_select_enchantment),
                subtitle = if (selectedBlockerNames.isEmpty()) stringResource(R.string.rituals_select_enchantment)
                else selectedBlockerNames.joinToString(", "),
                onClick = { showBlockerDialog = true }
            )
            NavRow(
                icon = Icons.Filled.Nfc,
                title = stringResource(R.string.rituals_bind_optional),
                subtitle = selectedTalisman?.name ?: stringResource(R.string.rituals_none_unbind),
                onClick = { showTalismanDialog = true }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
        Text(stringResource(R.string.rituals_days_active), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { day ->
                FilterChip(
                    selected = selectedDays.contains(day),
                    onClick = {
                        selectedDayNames = if (selectedDays.contains(day)) {
                            selectedDayNames - day.name
                        } else {
                            selectedDayNames + day.name
                        }
                    },
                    label = {
                        Text(
                            java.time.DayOfWeek.valueOf(day.name)
                                .getDisplayName(java.time.format.TextStyle.SHORT, locale)
                        )
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            // Start Time Picker Button
            OutlinedButton(
                onClick = { showStartTimePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.rituals_start_time, "%02d:%02d".format(startTimeState.hour, startTimeState.minute)))
            }

            Spacer(modifier = Modifier.size(8.dp))

            // End Time Picker Button
            OutlinedButton(
                onClick = { showEndTimePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                val endTimeText = if (isOvernightSchedule) {
                    stringResource(R.string.rituals_end_time_next_day, "%02d:%02d".format(endTimeState.hour, endTimeState.minute))
                } else {
                    stringResource(R.string.rituals_end_time, "%02d:%02d".format(endTimeState.hour, endTimeState.minute))
                }
                Text(text = endTimeText)
            }
        }

        // Show time validation error
        if (!isTimeValid) {
            Text(
                text = stringResource(R.string.rituals_time_same_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (conflictingSchedule != null) {
            Text(
                text = stringResource(R.string.rituals_conflict_warning, conflictingSchedule.name),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (isOvernightSchedule && isTimeValid) {
            Text(
                text = stringResource(R.string.rituals_overnight_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            SwitchRow(
                title = stringResource(R.string.rituals_allow_breaks),
                checked = breaksEnabled,
                onCheckedChange = { breaksEnabled = it }
            )
            if (breaksEnabled) {
                Text(pluralStringResource(R.plurals.rituals_break_duration, breakDurationMinutes, breakDurationMinutes), style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = breakDurationMinutes.toFloat(),
                    onValueChange = { breakDurationMinutes = it.roundToInt() },
                    valueRange = 1f..30f,
                    steps = 28,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(stringResource(R.string.rituals_breaks_per_session, maxBreaksPerSession), style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = maxBreaksPerSession.toFloat(),
                    onValueChange = { maxBreaksPerSession = it.roundToInt() },
                    valueRange = 1f..10f,
                    steps = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel))
            }
            Spacer(modifier = Modifier.size(8.dp))
            Button(modifier = Modifier.weight(1f), onClick = {
                onSaveSchedule(
                    Schedule(
                        id = scheduleToEdit?.id ?: UUID.randomUUID().toString(),
                        name = name,
                        blockerNames = selectedBlockerNames.toList(),
                        days = selectedDays,
                        startTime = "%02d:%02d".format(startTimeState.hour, startTimeState.minute),
                        endTime = "%02d:%02d".format(endTimeState.hour, endTimeState.minute),
                        unbindingTalismanId = selectedTalisman?.id,
                        breaksEnabled = breaksEnabled,
                        breakDurationMinutes = breakDurationMinutes,
                        maxBreaksPerSession = maxBreaksPerSession
                    )
                )
            }, enabled = name.isNotBlank() && selectedBlockerNames.isNotEmpty() && selectedDays.isNotEmpty() && isTimeValid) {
                Text(stringResource(R.string.rituals_save))
            }
        }
    }
}
