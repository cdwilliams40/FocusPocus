package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.BlockerMode
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.model.AppInfo
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.AppIcon
import com.infinicada.focuspocus.ui.components.AppPickerDialog
import com.infinicada.focuspocus.ui.components.RadioRow
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration

@Composable
fun BlockerListScreen(
    blockerLists: List<Blocker>,
    /** Enchantments the running session uses; these can't be opened for editing. */
    activeBlockerNames: Set<String>,
    onBlockerClick: (Blocker) -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        modifier = modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateClick,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.home_create_enchantment)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            // Room to scroll the last card clear of the button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.spells_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (blockerLists.isEmpty()) {
                item {
                    AppCard {
                        Text(
                            stringResource(R.string.spells_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(blockerLists) { blocker ->
                val isActive = blocker.name in activeBlockerNames
                AppCard(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.large)
                        .clickable(enabled = !isActive) { onBlockerClick(blocker) },
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(blocker.name, style = MaterialTheme.typography.titleMedium)
                                if (isActive) {
                                    Text(
                                        stringResource(R.string.label_active),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            val modeLabel = if (blocker.mode == BlockerMode.BLACKLIST) stringResource(R.string.label_banish) else stringResource(R.string.label_shield)
                            val appCount = blocker.effectiveApps.size
                            Text(
                                buildString {
                                    append(modeLabel)
                                    if (appCount > 0) {
                                        append(" · ")
                                        append(pluralStringResource(R.plurals.spellbook_app_count, appCount, appCount))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isActive) {
                                Text(
                                    stringResource(R.string.spells_cannot_edit_active),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                        if (!isActive) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateBlockerScreen(
    onSaveBlocker: (Blocker) -> Unit,
    installedApps: List<AppInfo>,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var selectedModeName by rememberSaveable { mutableStateOf(BlockerMode.BLACKLIST.name) }
    val selectedMode = runCatching { BlockerMode.valueOf(selectedModeName) }.getOrDefault(BlockerMode.BLACKLIST)
    var apps by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var autoAddNewApps by rememberSaveable { mutableStateOf(false) }
    var showDialog by rememberSaveable { mutableStateOf(false) }

    if (showDialog) {
        AppPickerDialog(
            installedApps = installedApps,
            title = stringResource(R.string.spells_select_apps_title),
            initialSelection = apps,
            onConfirm = { newApps ->
                apps = newApps
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 100) name = it },
            label = { Text(stringResource(R.string.spells_enchantment_name_label)) },
            supportingText = {
                Text(
                    text = "${name.length}/100",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        RadioRow(
            title = stringResource(R.string.label_banish_blacklist),
            selected = selectedMode == BlockerMode.BLACKLIST,
            onClick = { selectedModeName = BlockerMode.BLACKLIST.name }
        )
        RadioRow(
            title = stringResource(R.string.label_shield_whitelist),
            selected = selectedMode == BlockerMode.WHITELIST,
            onClick = { selectedModeName = BlockerMode.WHITELIST.name }
        )

        if (selectedMode == BlockerMode.BLACKLIST) {
            AutoAddNewAppsRow(
                checked = autoAddNewApps,
                onCheckedChange = { autoAddNewApps = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.spells_select_target_apps))
        }

        AppListColumn(
            apps = apps,
            installedApps = installedApps,
            onRemoveApp = { apps = apps - it },
            modifier = Modifier
                .padding(top = 16.dp)
                .weight(1f)
        )

        Button(
            onClick = {
                onSaveBlocker(
                    Blocker(
                        name.trim(),
                        selectedMode,
                        apps.toSet(),
                        autoAddNewApps = autoAddNewApps && selectedMode == BlockerMode.BLACKLIST
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            enabled = name.isNotBlank()
        ) {
            Text(stringResource(R.string.spells_save_enchantment))
        }
    }
}

@Composable
fun EditBlockerScreen(
    blocker: Blocker,
    onSaveBlocker: (Blocker) -> Unit,
    onDeleteBlocker: (Blocker) -> Unit,
    installedApps: List<AppInfo>,
    modifier: Modifier = Modifier
) {
    var selectedModeName by rememberSaveable(blocker.name) { mutableStateOf(blocker.mode.name) }
    val selectedMode = runCatching { BlockerMode.valueOf(selectedModeName) }.getOrDefault(blocker.mode)
    var apps by rememberSaveable(blocker.name) { mutableStateOf(blocker.effectiveApps.toList()) }
    var autoAddNewApps by rememberSaveable(blocker.name) { mutableStateOf(blocker.autoAddNewApps) }
    var showDialog by rememberSaveable(blocker.name) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(blocker.name) { mutableStateOf(false) }

    if (showDialog) {
        AppPickerDialog(
            installedApps = installedApps,
            title = stringResource(R.string.spells_select_apps_title),
            initialSelection = apps,
            onConfirm = { newApps ->
                apps = newApps
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.spells_delete_confirm_title)) },
            text = { Text(stringResource(R.string.spells_delete_confirm_message, blocker.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteBlocker(blocker)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(blocker.name, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        RadioRow(
            title = stringResource(R.string.label_banish_blacklist),
            selected = selectedMode == BlockerMode.BLACKLIST,
            onClick = { selectedModeName = BlockerMode.BLACKLIST.name }
        )
        RadioRow(
            title = stringResource(R.string.label_shield_whitelist),
            selected = selectedMode == BlockerMode.WHITELIST,
            onClick = { selectedModeName = BlockerMode.WHITELIST.name }
        )

        if (selectedMode == BlockerMode.BLACKLIST) {
            AutoAddNewAppsRow(
                checked = autoAddNewApps,
                onCheckedChange = { autoAddNewApps = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.spells_select_target_apps))
        }

        AppListColumn(
            apps = apps,
            installedApps = installedApps,
            onRemoveApp = { apps = apps - it },
            modifier = Modifier
                .padding(top = 16.dp)
                .weight(1f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Button(
                onClick = {
                    onSaveBlocker(
                        blocker.copy(
                            mode = selectedMode,
                            apps = apps.toSet(),
                            autoAddNewApps = autoAddNewApps && selectedMode == BlockerMode.BLACKLIST
                        )
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
            TextButton(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.action_delete))
            }
        }
    }
}

/** Toggle for automatically blocking newly installed apps (block mode only). */
@Composable
private fun AutoAddNewAppsRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SwitchRow(
        title = stringResource(R.string.spells_auto_add_new_apps),
        description = stringResource(R.string.spells_auto_add_new_apps_desc),
        checked = checked,
        onCheckedChange = onCheckedChange
    )
}

/**
 * Shared composable for displaying a list of selected apps with remove buttons.
 * Used by both CreateBlockerScreen and EditBlockerScreen.
 */
@Composable
fun AppListColumn(
    apps: List<String>,
    installedApps: List<AppInfo>,
    onRemoveApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        items(apps) { appPackageName ->
            val appInfo = installedApps.find { it.packageName == appPackageName }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (appInfo != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        AppIcon(
                            packageName = appInfo.packageName,
                            contentDescription = appInfo.name,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(appInfo.name, modifier = Modifier.padding(start = 16.dp))
                    }
                } else {
                    Text(appPackageName, modifier = Modifier.weight(1f))
                }
                IconButton(onClick = { onRemoveApp(appPackageName) }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_remove),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun BlockerSelectionDialog(
    blockerLists: List<Blocker>,
    onBlockerSelected: (Blocker) -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.spells_select_enchantment_title)) },
        text = {
            LazyColumn {
                items(blockerLists) { blocker ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onBlockerSelected(blocker) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = blocker.name,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDismissRequest() }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

