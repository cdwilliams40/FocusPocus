package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.infinicada.focuspocus.DevotionalEntry
import com.infinicada.focuspocus.DevotionalStatus
import com.infinicada.focuspocus.DevotionalStore
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.GOAL_FOUR_WEEKS
import com.infinicada.focuspocus.ui.components.GoalCardHeader
import com.infinicada.focuspocus.ui.components.GoalPageScaffold
import com.infinicada.focuspocus.ui.components.GoalWeekStrip
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.StatTile
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.metOfDays
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** With fewer entries than this the journal is quicker to scroll than to search. */
private const val SEARCH_FROM = 6

private fun devotionalDayText(state: GoalDayState): Int = when (state) {
    GoalDayState.MET -> R.string.devotional_day_done
    GoalDayState.TODAY_OPEN -> R.string.movement_day_open
    else -> R.string.devotional_day_none
}

@Composable
internal fun longDate(dayKey: String): String {
    val locale = LocalLocale.current.platformLocale
    val format = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    return RestDays.parse(dayKey)?.format(format) ?: dayKey
}

/** The devotional habit: today's reading, the streak and the journal of past ones. */
@Composable
fun DevotionalScreen(
    status: DevotionalStatus,
    onSave: (dayKey: String, entry: DevotionalEntry) -> Unit,
    onDelete: (dayKey: String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onBeforeAppsChanged: (Boolean) -> Unit = {},
    reminder: @Composable (extra: @Composable () -> Unit) -> Unit = {}
) {
    var day by rememberSaveable { mutableStateOf(status.todayKey) }
    val saved = status.entries[day] ?: DevotionalEntry()
    var reading by rememberSaveable(day) { mutableStateOf(saved.reading) }
    var notes by rememberSaveable(day) { mutableStateOf(saved.notes) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val draft = DevotionalEntry(reading.trim(), notes.trim())
    val changed = !draft.isBlank && draft != saved
    fun keepDraft() {
        if (changed) onSave(day, draft)
    }
    fun open(dayKey: String) {
        keepDraft()
        day = dayKey
    }
    // Nothing written is lost by leaving the page or the app.
    KeepOnLeaving(day, draft, changed, onSave)

    GoalPageScaffold(
        title = stringResource(R.string.devotional_page_title),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        listState = listState
    ) {
        item(key = "editor") {
            AppCard {
                Text(
                    if (day == status.todayKey) stringResource(R.string.insights_range_today) else longDate(day),
                    style = MaterialTheme.typography.titleMedium
                )
                if (day == status.todayKey) Hint(devotionalHeadline(status))
                Spacer(modifier = Modifier.height(12.dp))
                GoalWeekStrip(
                    todayKey = status.todayKey,
                    state = status::dayState,
                    describe = ::devotionalDayText,
                    picked = day,
                    onPick = ::open
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = reading,
                    onValueChange = { reading = it.take(DevotionalStore.MAX_READING) },
                    label = { Text(stringResource(R.string.devotional_reading)) },
                    placeholder = { Text(stringResource(R.string.devotional_reading_example)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(DevotionalStore.MAX_NOTES) },
                    label = { Text(stringResource(R.string.devotional_notes)) },
                    minLines = 3,
                    maxLines = 12,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = ::keepDraft, enabled = changed) {
                        Text(
                            stringResource(
                                if (!saved.isBlank && !changed) R.string.devotional_saved else R.string.devotional_save
                            )
                        )
                    }
                    if (!saved.isBlank) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(stringResource(R.string.devotional_delete))
                        }
                    }
                }
            }
        }
        if (status.enabled) {
            item(key = "habit") {
                reminder {
                    Spacer(modifier = Modifier.height(12.dp))
                    SwitchRow(
                        title = stringResource(R.string.devotional_first),
                        description = stringResource(R.string.devotional_first_desc),
                        checked = status.beforeApps,
                        onCheckedChange = onBeforeAppsChanged
                    )
                }
            }
        }
        item(key = "tiles") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val streak = status.streak()
                StatTile(
                    value = pluralStringResource(R.plurals.insights_streak_days, streak, streak),
                    label = stringResource(R.string.movement_streak),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = metOfDays(GoalDays.lastDays(status.todayKey, GOAL_FOUR_WEEKS).map(status::dayState)),
                    label = stringResource(R.string.devotional_last_weeks),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "journal") {
            SectionHeader(stringResource(R.string.devotional_journal))
            if (status.entries.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Hint(stringResource(R.string.devotional_empty))
            }
            if (status.entries.size >= SEARCH_FROM) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.devotional_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        val found = status.journal(if (status.entries.size >= SEARCH_FROM) query else "")
        if (found.isEmpty() && status.entries.isNotEmpty()) {
            item(key = "none") { Hint(stringResource(R.string.devotional_no_match)) }
        }
        items(found, key = { it.first }) { (dayKey, entry) ->
            AppCard(
                onClick = {
                    open(dayKey)
                    scope.launch { listState.animateScrollToItem(0) }
                }
            ) {
                Hint(longDate(dayKey))
                if (entry.reading.isNotBlank()) {
                    Text(entry.reading, style = MaterialTheme.typography.titleMedium)
                }
                if (entry.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(entry.notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.devotional_delete_title)) },
            text = { Text(longDate(day)) },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    reading = ""
                    notes = ""
                    onDelete(day)
                }) { Text(stringResource(R.string.devotional_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/** Saves what is being written when the page or the app is left. */
@Composable
internal fun <T> KeepOnLeaving(
    day: String,
    draft: T,
    changed: Boolean,
    onSave: (dayKey: String, entry: T) -> Unit
) {
    val leave by rememberUpdatedState { if (changed) onSave(day, draft) }
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { leave() }
    }
}

/** Today's reading on the Goals tab; leads to the page. */
@Composable
fun DevotionalHomeCard(status: DevotionalStatus) {
    GoalCardHeader(
        icon = Icons.AutoMirrored.Filled.MenuBook,
        title = stringResource(R.string.devotional_page_title),
        headline = devotionalHeadline(status),
        done = status.today != null
    )
    Spacer(modifier = Modifier.height(16.dp))
    GoalWeekStrip(status.todayKey, status::dayState, ::devotionalDayText)
}

@Composable
private fun devotionalHeadline(status: DevotionalStatus): String {
    val today = status.today
    return when {
        today == null -> stringResource(R.string.devotional_question)
        today.reading.isNotBlank() -> stringResource(R.string.devotional_read_today, today.reading)
        else -> stringResource(R.string.devotional_done_today)
    }
}
