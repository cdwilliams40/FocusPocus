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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TalismansScreen(
    lastScannedTagId: String?,
    talismans: List<Talisman>,
    blockerLists: List<Blocker>,
    onSaveTag: (String) -> Unit,
    onSaveSetup: (Talisman) -> Unit,
    onDeleteTag: (Talisman) -> Unit,
    modifier: Modifier = Modifier,
    /** Talismans locking the running session; neither editable nor disenchantable. */
    lockedTalismanIds: Set<String> = emptySet()
) {
    var tagName by rememberSaveable { mutableStateOf("") }
    var editingTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingTagId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = talismans.find { it.id == editingTagId && it.id !in lockedTalismanIds }
    val deleting = talismans.find { it.id == deletingTagId && it.id !in lockedTalismanIds }
    val scannedExisting = lastScannedTagId?.let { id -> talismans.find { it.id == id } }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // NFC Scan Section
            item {
                val isFreshUnknownTag = lastScannedTagId != null && scannedExisting == null
                AppCard(
                    color = if (isFreshUnknownTag) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        Text(stringResource(R.string.talismans_bind_new), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        lastScannedTagId?.let {
                            Text(
                                if (scannedExisting != null) {
                                    stringResource(R.string.talismans_last_scanned_known, scannedExisting.name, it)
                                } else {
                                    stringResource(R.string.talismans_last_scanned, it)
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = tagName,
                                onValueChange = { if (it.length <= 100) tagName = it },
                                label = { Text(stringResource(R.string.talismans_name_label)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onSaveTag(tagName.trim())
                                    tagName = ""
                                },
                                enabled = tagName.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.talismans_enchant))
                            }
                        } ?: Text(
                            stringResource(R.string.talismans_scan_nfc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Saved tags
            if (talismans.isNotEmpty()) {
                item {
                    SectionHeader(stringResource(R.string.talismans_enchanted_items))
                }
            }

            items(talismans) { tag ->
                val isLocked = tag.id in lockedTalismanIds
                AppCard(
                    color = if (isLocked) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(tag.name, style = MaterialTheme.typography.titleMedium)
                                if (isLocked) {
                                    Text(
                                        stringResource(R.string.label_active),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                talismanSummary(tag, blockerLists),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isLocked) {
                                Text(
                                    stringResource(R.string.talismans_cannot_edit_active),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            TextButton(
                                onClick = { editingTagId = tag.id },
                                enabled = !isLocked
                            ) {
                                Text(stringResource(R.string.talisman_setup_edit))
                            }
                            TextButton(
                                onClick = { deletingTagId = tag.id },
                                enabled = !isLocked,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text(stringResource(R.string.talismans_disenchant))
                            }
                        }
                    }
                }
            }

            if (talismans.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.talismans_none_bound),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    editing?.let { talisman ->
        TalismanSetupDialog(
            talisman = talisman,
            blockerLists = blockerLists,
            onSave = {
                onSaveSetup(it)
                editingTagId = null
            },
            onDismiss = { editingTagId = null }
        )
    }

    deleting?.let { talisman ->
        AlertDialog(
            onDismissRequest = { deletingTagId = null },
            title = { Text(stringResource(R.string.talismans_delete_confirm_title)) },
            text = { Text(stringResource(R.string.talismans_delete_confirm_message, talisman.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        deletingTagId = null
                        onDeleteTag(talisman)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.talismans_disenchant))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTagId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

/** "Social, Games · 60 min · only this talisman ends it" */
@Composable
private fun talismanSummary(talisman: Talisman, blockerLists: List<Blocker>): String {
    val names = talisman.enchantments.filter { name -> blockerLists.any { it.name == name } }
    if (names.isEmpty()) return stringResource(R.string.talisman_setup_none)
    val parts = mutableListOf(names.joinToString(", "))
    parts += talisman.timedMinutes?.let { stringResource(R.string.talisman_setup_minutes, it) }
        ?: stringResource(R.string.talisman_setup_open_ended)
    if (talisman.locksSession) parts += stringResource(R.string.talisman_setup_locked_short)
    return parts.joinToString(" · ")
}

private val DURATION_CHOICES = listOf(0, 15, 25, 30, 45, 60, 90, 120)

/** What a tap of [talisman] starts: enchantments, length, breaks, and whether only it can end it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TalismanSetupDialog(
    talisman: Talisman,
    blockerLists: List<Blocker>,
    onSave: (Talisman) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedList by rememberSaveable(talisman.id) { mutableStateOf(talisman.enchantments) }
    val selected = selectedList.toSet()
    var minutes by rememberSaveable(talisman.id) { mutableIntStateOf(talisman.timedMinutes ?: 0) }
    var breaks by rememberSaveable(talisman.id) { mutableStateOf(talisman.breaksAllowed) }
    var locked by rememberSaveable(talisman.id) { mutableStateOf(talisman.locksSession) }
    val durationChoices = (DURATION_CHOICES + minutes).distinct().sorted()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.talisman_setup_title, talisman.name)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.talisman_setup_enchantments), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))
                if (blockerLists.isEmpty()) {
                    Text(
                        stringResource(R.string.talisman_setup_no_enchantments),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    blockerLists.forEach { blocker ->
                        FilterChip(
                            selected = blocker.name in selected,
                            onClick = {
                                selectedList = if (blocker.name in selected) selectedList - blocker.name else selectedList + blocker.name
                            },
                            label = { Text(blocker.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.talisman_setup_length), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    durationChoices.forEach { choice ->
                        FilterChip(
                            selected = minutes == choice,
                            onClick = { minutes = choice },
                            label = {
                                Text(
                                    if (choice == 0) stringResource(R.string.talisman_setup_open_ended)
                                    else stringResource(R.string.talisman_setup_minutes, choice)
                                )
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                SwitchRow(stringResource(R.string.home_allow_breaks), breaks, { breaks = it })
                SwitchRow(stringResource(R.string.talisman_setup_locked), locked, { locked = it })
                Text(
                    stringResource(R.string.talisman_setup_locked_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        talisman.copy(
                            // Keep the dialog's order stable: the enchantment list's own order.
                            blockerNames = blockerLists.map { it.name }.filter { it in selected },
                            durationMinutes = minutes,
                            breaksEnabled = breaks,
                            requireToEnd = locked
                        )
                    )
                },
                enabled = selected.isNotEmpty()
            ) {
                Text(stringResource(R.string.talisman_setup_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
