package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.WellApp
import com.infinicada.focuspocus.limit.WellGroup
import com.infinicada.focuspocus.limit.WellGroupChange
import com.infinicada.focuspocus.limit.WellGroups
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.RadioRow
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.formatDuration

/** What the editor can do with groups; looser changes wait 24 hours. */
class WellGroupActions(
    val onCreate: (name: String, ratePercent: Int) -> Unit = { _, _ -> },
    val onRename: (groupId: String, name: String) -> Unit = { _, _ -> },
    val onDelete: (groupId: String) -> Unit = {},
    val onSetRate: (groupId: String, ratePercent: Int) -> Unit = { _, _ -> },
    val onCancelRate: (groupId: String) -> Unit = {},
    val onSetAppGroup: (packageName: String, groupId: String?) -> Unit = { _, _ -> },
    val onCancelAppGroup: (packageName: String) -> Unit = {}
)

/** Groups of limited apps that rest together and share a cost. */
@Composable
internal fun WellGroupsSection(
    wellApps: List<WellApp>,
    groups: List<WellGroup>,
    changes: List<WellGroupChange>,
    nowMillis: Long,
    actions: WellGroupActions
) {
    var showNew by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<WellGroup?>(null) }
    var rateFor by remember { mutableStateOf<WellGroup?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.well_groups_title))
        Hint(stringResource(R.string.well_groups_intro))
        groups.forEach { group ->
            GroupCard(
                group = group,
                memberCount = wellApps.count { it.groupId == group.id },
                pendingRate = changes.firstOrNull { !it.isMembership && it.groupId == group.id },
                nowMillis = nowMillis,
                onSetRate = { rateFor = group },
                onCancelRate = { actions.onCancelRate(group.id) },
                onRename = { renaming = group },
                onDelete = { actions.onDelete(group.id) }
            )
        }
        OutlinedButton(onClick = { showNew = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.well_groups_new))
        }
    }

    if (showNew) {
        GroupDialog(
            title = stringResource(R.string.well_groups_new),
            initialName = "",
            initialRate = WellGroups.DEFAULT_RATE_PERCENT,
            onConfirm = { name, rate ->
                showNew = false
                actions.onCreate(name, rate)
            },
            onDismiss = { showNew = false }
        )
    }
    renaming?.let { group ->
        GroupDialog(
            title = stringResource(R.string.well_group_rename_title),
            initialName = group.name,
            initialRate = null,
            onConfirm = { name, _ ->
                renaming = null
                actions.onRename(group.id, name)
            },
            onDismiss = { renaming = null }
        )
    }
    rateFor?.let { group ->
        GroupDialog(
            title = stringResource(R.string.well_group_rate_title, group.name),
            initialName = null,
            initialRate = group.ratePercent,
            onConfirm = { _, rate ->
                rateFor = null
                if (rate != group.ratePercent) actions.onSetRate(group.id, rate)
            },
            onDismiss = { rateFor = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCard(
    group: WellGroup,
    memberCount: Int,
    pendingRate: WellGroupChange?,
    nowMillis: Long,
    onSetRate: () -> Unit,
    onCancelRate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
        Text(group.name, style = MaterialTheme.typography.titleMedium)
        Hint(
            pluralStringResource(R.plurals.well_group_members, memberCount, memberCount) + " · " +
                stringResource(R.string.well_group_rate, group.ratePercent)
        )
        pendingRate?.ratePercent?.let { rate ->
            Text(
                stringResource(
                    R.string.well_group_rate_pending,
                    rate,
                    formatDuration(GuardStatus.minutesUntil(pendingRate.appliesAtMillis, nowMillis).coerceAtLeast(1))
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        FlowRow(modifier = Modifier.fillMaxWidth()) {
            if (pendingRate != null) {
                TextButton(onClick = onCancelRate) { Text(stringResource(R.string.well_group_cancel_change)) }
            } else {
                TextButton(onClick = onSetRate) { Text(stringResource(R.string.well_group_set_rate)) }
            }
            TextButton(onClick = onRename) { Text(stringResource(R.string.well_group_rename)) }
            if (memberCount == 0) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.well_group_delete)) }
            }
        }
    }
}

/** Edits a group's name, its cost or both; null leaves that part out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupDialog(
    title: String,
    initialName: String?,
    initialRate: Int?,
    onConfirm: (name: String, ratePercent: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var rate by remember { mutableIntStateOf(initialRate ?: WellGroups.DEFAULT_RATE_PERCENT) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (initialName != null) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(WellGroups.MAX_NAME_LENGTH) },
                        label = { Text(stringResource(R.string.well_group_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (initialRate != null) {
                    Text(
                        stringResource(R.string.well_group_rate_example, EXAMPLE_MINUTES, EXAMPLE_MINUTES * rate / 100),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WellGroups.RATE_CHOICES.forEach { choice ->
                            FilterChip(
                                selected = choice == rate,
                                onClick = { rate = choice },
                                label = { Text(stringResource(R.string.well_group_rate_choice, choice)) }
                            )
                        }
                    }
                    Hint(stringResource(R.string.well_group_rate_hint))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, rate) }, enabled = initialName == null || name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** Divides evenly by every rate on offer, so the example is exact. */
private const val EXAMPLE_MINUTES = 20

@Composable
internal fun GroupPickerDialog(
    appName: String,
    groups: List<WellGroup>,
    selectedGroupId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.well_app_pick_group, appName)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                RadioRow(
                    title = stringResource(R.string.well_app_no_group),
                    selected = selectedGroupId == null,
                    onClick = { onPick(null) }
                )
                groups.forEach { group ->
                    RadioRow(
                        title = group.name + " · " + stringResource(R.string.well_group_rate_choice, group.ratePercent),
                        selected = selectedGroupId == group.id,
                        onClick = { onPick(group.id) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
