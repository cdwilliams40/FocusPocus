package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.WellApp
import com.infinicada.focuspocus.limit.WellGroup
import com.infinicada.focuspocus.limit.WellGroupChange
import com.infinicada.focuspocus.limit.WellGroups
import com.infinicada.focuspocus.model.AppInfo
import com.infinicada.focuspocus.ui.components.AppIcon
import com.infinicada.focuspocus.ui.components.AppPickerDialog
import com.infinicada.focuspocus.ui.components.GlassCard
import com.infinicada.focuspocus.ui.components.SingleAppPickerDialog
import com.infinicada.focuspocus.ui.formatDuration

/**
 * The Well's app list. Adding an app is instant; taking one off waits 24
 * hours and can be called off until then. Each app can name a healthier
 * substitute that its pact screen offers first, and join a group that
 * shares one cooldown and draw rate.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellAppsScreen(
    installedApps: List<AppInfo>,
    wellApps: List<WellApp>,
    pendingRemovals: Map<String, Long>,
    nowMillis: Long,
    onAddApps: (List<String>) -> Unit,
    onSetSubstitute: (packageName: String, substitute: String?) -> Unit,
    onRequestRemoval: (String) -> Unit,
    onCancelRemoval: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    productiveApps: List<String> = emptyList(),
    groups: List<WellGroup> = emptyList(),
    groupChanges: List<WellGroupChange> = emptyList(),
    onCreateGroup: (name: String, ratePercent: Int) -> Unit = { _, _ -> },
    onRenameGroup: (groupId: String, name: String) -> Unit = { _, _ -> },
    onDeleteGroup: (groupId: String) -> Unit = {},
    onSetGroupRate: (groupId: String, ratePercent: Int) -> Unit = { _, _ -> },
    onCancelGroupRate: (groupId: String) -> Unit = {},
    onSetAppGroup: (packageName: String, groupId: String?) -> Unit = { _, _ -> },
    onCancelAppGroup: (packageName: String) -> Unit = {}
) {
    val names = remember(installedApps) { installedApps.associate { it.packageName to it.name } }
    val wellPackages = remember(wellApps) { wellApps.mapTo(mutableSetOf()) { it.packageName } }
    val groupsById = remember(groups) { groups.associateBy { it.id } }
    val pendingMoves = remember(groupChanges) {
        groupChanges.filter { it.isMembership }.associateBy { it.packageName!! }
    }
    val pendingRates = remember(groupChanges) {
        groupChanges.filter { !it.isMembership && it.groupId != null }.associateBy { it.groupId!! }
    }
    var showAddPicker by remember { mutableStateOf(false) }
    var substituteFor by remember { mutableStateOf<String?>(null) }
    var groupFor by remember { mutableStateOf<String?>(null) }
    var showNewGroup by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<WellGroup?>(null) }
    var rateFor by remember { mutableStateOf<WellGroup?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(stringResource(R.string.well_apps_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.well_apps_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            item(key = "groups-header") {
                Text(stringResource(R.string.well_groups_title), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    stringResource(R.string.well_groups_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            items(groups, key = { "group-" + it.id }) { group ->
                WellGroupCard(
                    group = group,
                    memberCount = wellApps.count { it.groupId == group.id },
                    pendingRate = pendingRates[group.id],
                    nowMillis = nowMillis,
                    onSetRate = { rateFor = group },
                    onCancelRate = { onCancelGroupRate(group.id) },
                    onRename = { renaming = group },
                    onDelete = { onDeleteGroup(group.id) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            item(key = "groups-new") {
                OutlinedButton(onClick = { showNewGroup = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.well_groups_new))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
            items(wellApps, key = { it.packageName }) { app ->
                val move = pendingMoves[app.packageName]
                WellAppCard(
                    app = app,
                    appName = names[app.packageName] ?: app.packageName,
                    substituteName = app.substitutePackage?.let { names[it] ?: it },
                    groupName = groupsById[app.groupId]?.name,
                    pendingMove = move,
                    pendingMoveGroupName = move?.groupId?.let { groupsById[it]?.name },
                    showGroupButton = groups.isNotEmpty() || app.groupId != null,
                    onPickGroup = { groupFor = app.packageName },
                    onCancelMove = { onCancelAppGroup(app.packageName) },
                    removalAt = pendingRemovals[app.packageName],
                    nowMillis = nowMillis,
                    onPickSubstitute = { substituteFor = app.packageName },
                    onClearSubstitute = { onSetSubstitute(app.packageName, null) },
                    onRequestRemoval = { onRequestRemoval(app.packageName) },
                    onCancelRemoval = { onCancelRemoval(app.packageName) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { showAddPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.well_apps_add))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAddPicker) {
        AppPickerDialog(
            installedApps = installedApps.filter { it.packageName !in wellPackages },
            title = stringResource(R.string.well_apps_add),
            initialSelection = emptyList(),
            onConfirm = { picked ->
                showAddPicker = false
                if (picked.isNotEmpty()) onAddApps(picked)
            },
            onDismiss = { showAddPicker = false }
        )
    }

    if (showNewGroup) {
        GroupDialog(
            title = stringResource(R.string.well_groups_new),
            initialName = "",
            initialRate = WellGroups.DEFAULT_RATE_PERCENT,
            showRate = true,
            onConfirm = { name, rate ->
                showNewGroup = false
                onCreateGroup(name, rate)
            },
            onDismiss = { showNewGroup = false }
        )
    }

    renaming?.let { group ->
        GroupDialog(
            title = stringResource(R.string.well_group_rename_title),
            initialName = group.name,
            initialRate = group.ratePercent,
            showRate = false,
            onConfirm = { name, _ ->
                renaming = null
                onRenameGroup(group.id, name)
            },
            onDismiss = { renaming = null }
        )
    }

    rateFor?.let { group ->
        RateDialog(
            groupName = group.name,
            currentRate = group.ratePercent,
            onPick = { rate ->
                rateFor = null
                if (rate != group.ratePercent) onSetGroupRate(group.id, rate)
            },
            onDismiss = { rateFor = null }
        )
    }

    groupFor?.let { pkg ->
        val app = wellApps.firstOrNull { it.packageName == pkg }
        GroupPickerDialog(
            appName = names[pkg] ?: pkg,
            groups = groups,
            selectedGroupId = app?.groupId,
            onPick = { groupId ->
                groupFor = null
                onSetAppGroup(pkg, groupId)
            },
            onDismiss = { groupFor = null }
        )
    }

    substituteFor?.let { pkg ->
        val productiveSet = remember(productiveApps) { productiveApps.toSet() }
        val candidates = remember(installedApps, wellPackages, productiveSet) {
            installedApps
                .filter { it.packageName !in wellPackages }
                .sortedWith(compareByDescending<AppInfo> { it.packageName in productiveSet }.thenBy { it.name.lowercase() })
        }
        SingleAppPickerDialog(
            installedApps = candidates,
            title = stringResource(R.string.well_apps_pick_substitute),
            selectedPackage = wellApps.firstOrNull { it.packageName == pkg }?.substitutePackage,
            onPick = { substitute ->
                substituteFor = null
                onSetSubstitute(pkg, substitute.packageName)
            },
            onDismiss = { substituteFor = null }
        )
    }
}

@Composable
private fun WellAppCard(
    app: WellApp,
    appName: String,
    substituteName: String?,
    groupName: String?,
    pendingMove: WellGroupChange?,
    pendingMoveGroupName: String?,
    showGroupButton: Boolean,
    onPickGroup: () -> Unit,
    onCancelMove: () -> Unit,
    removalAt: Long?,
    nowMillis: Long,
    onPickSubstitute: () -> Unit,
    onClearSubstitute: () -> Unit,
    onRequestRemoval: () -> Unit,
    onCancelRemoval: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(packageName = app.packageName, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(appName, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (substituteName != null) stringResource(R.string.well_apps_substitute, substituteName)
                    else stringResource(R.string.well_apps_no_substitute),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (groupName != null) stringResource(R.string.well_app_group, groupName)
                    else stringResource(R.string.well_app_no_group),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pendingMove != null) {
                    val wait = formatDuration(
                        GuardStatus.minutesUntil(pendingMove.appliesAtMillis, nowMillis).coerceAtLeast(1)
                    )
                    Text(
                        if (pendingMoveGroupName != null) {
                            stringResource(R.string.well_app_group_pending, pendingMoveGroupName, wait)
                        } else {
                            stringResource(R.string.well_app_group_pending_none, wait)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (removalAt != null) {
                    Text(
                        stringResource(
                            R.string.well_app_removal_pending,
                            formatDuration(GuardStatus.minutesUntil(removalAt, nowMillis).coerceAtLeast(1))
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onPickSubstitute) {
                Text(stringResource(R.string.well_apps_set_substitute))
            }
            if (pendingMove != null) {
                TextButton(onClick = onCancelMove) {
                    Text(stringResource(R.string.well_group_cancel_change))
                }
            } else if (showGroupButton) {
                TextButton(onClick = onPickGroup) {
                    Text(stringResource(R.string.well_app_set_group))
                }
            }
            if (substituteName != null) {
                TextButton(onClick = onClearSubstitute) {
                    Text(stringResource(R.string.well_apps_clear_substitute))
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (removalAt != null) {
                TextButton(onClick = onCancelRemoval) {
                    Text(stringResource(R.string.well_apps_keep))
                }
            } else {
                TextButton(onClick = onRequestRemoval) {
                    Text(stringResource(R.string.well_apps_remove))
                }
            }
        }
    }
}

@Composable
private fun WellGroupCard(
    group: WellGroup,
    memberCount: Int,
    pendingRate: WellGroupChange?,
    nowMillis: Long,
    onSetRate: () -> Unit,
    onCancelRate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Text(group.name, style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(R.string.well_group_rate, group.ratePercent) + " · " +
                pluralStringResource(R.plurals.well_group_members, memberCount, memberCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val pendingPercent = pendingRate?.ratePercent
        if (pendingRate != null && pendingPercent != null) {
            Text(
                stringResource(
                    R.string.well_group_rate_pending,
                    pendingPercent,
                    formatDuration(GuardStatus.minutesUntil(pendingRate.appliesAtMillis, nowMillis).coerceAtLeast(1))
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            if (pendingRate != null) {
                TextButton(onClick = onCancelRate) {
                    Text(stringResource(R.string.well_group_cancel_change))
                }
            } else {
                TextButton(onClick = onSetRate) {
                    Text(stringResource(R.string.well_group_set_rate))
                }
            }
            TextButton(onClick = onRename) {
                Text(stringResource(R.string.well_group_rename))
            }
            Spacer(modifier = Modifier.weight(1f))
            if (memberCount == 0) {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.well_group_delete))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RateChips(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        WellGroups.RATE_CHOICES.forEach { rate ->
            FilterChip(
                selected = rate == selected,
                onClick = { onSelect(rate) },
                label = { Text(stringResource(R.string.well_group_rate_choice, rate)) }
            )
        }
    }
}

@Composable
private fun GroupDialog(
    title: String,
    initialName: String,
    initialRate: Int,
    showRate: Boolean,
    onConfirm: (name: String, ratePercent: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var rate by remember { mutableStateOf(initialRate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(WellGroups.MAX_NAME_LENGTH) },
                    label = { Text(stringResource(R.string.well_group_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showRate) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.well_group_rate, rate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    RateChips(selected = rate, onSelect = { rate = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, rate) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun RateDialog(
    groupName: String,
    currentRate: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var rate by remember { mutableStateOf(currentRate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.well_group_rate_title, groupName)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.well_group_rate_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                RateChips(selected = rate, onSelect = { rate = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(rate) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun GroupPickerDialog(
    appName: String,
    groups: List<WellGroup>,
    selectedGroupId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.well_app_pick_group)) },
        text = {
            Column {
                Text(appName, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                GroupOption(
                    label = stringResource(R.string.well_app_no_group),
                    selected = selectedGroupId == null,
                    onClick = { onPick(null) }
                )
                groups.forEach { group ->
                    GroupOption(
                        label = group.name + " · " + stringResource(R.string.well_group_rate_choice, group.ratePercent),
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

@Composable
private fun GroupOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
