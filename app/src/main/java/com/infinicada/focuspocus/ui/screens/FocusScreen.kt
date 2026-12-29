package com.infinicada.focuspocus.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.model.Perk
import com.infinicada.focuspocus.model.Schedule
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.RingGauge
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration

@Composable
fun FocusScreen(
    focusMode: Boolean,
    /** The talisman that started the running session, if one did. */
    activeTalismanId: String?,
    talismans: List<Talisman>,
    activeBlockers: List<Blocker>,
    activeSchedule: Schedule?,
    blockerLists: List<Blocker>,
    focusDurationMinutes: Int,
    focusTimeRemaining: Int,
    isOnBreak: Boolean,
    breakTimeRemaining: Int,
    modifier: Modifier = Modifier,
    breakTotalSeconds: Int = 0,
    sessionElapsedSeconds: Long = 0L,
    breaksUsedThisSession: Int,
    maxBreaksPerSession: Int,
    breaksAllowed: Boolean,
    sessionBreaksEnabled: Boolean,
    hideStopButton: Boolean = false,
    nfcLockMode: Boolean = false,
    emergencyBreakAvailable: Boolean = false,
    emergencyBreakDaysRemaining: Int = 0,
    progressionEnabled: Boolean = false,
    canAffordExtraBreak: Boolean = false,
    onBlockerToggled: (Blocker) -> Unit,
    onDurationSelected: (Int) -> Unit,
    onSessionBreaksToggled: (Boolean) -> Unit,
    onStartClicked: () -> Unit,
    onBlockerSelectorClicked: () -> Unit,
    onTakeBreak: () -> Unit,
    onEndBreak: () -> Unit,
    onEmergencyStop: () -> Unit = {},
    onBuyExtraBreak: () -> Unit = {},
    onCreateEnchantment: () -> Unit = {},
    /** Block lists, schedules and tags, after the session itself. */
    setup: @Composable () -> Unit = {}
) {
    val activeTalisman = talismans.find { it.id == activeTalismanId }
    val activeTagName = activeTalisman?.name
    val boundTalismanName = if (activeSchedule != null && activeSchedule.unbindingTalismanId != null) {
        talismans.find { it.id == activeSchedule.unbindingTalismanId }?.name ?: stringResource(R.string.label_unknown_talisman)
    } else null
    // A session a talisman started, and that only it may end.
    val lockingTalismanName = activeTalisman?.takeIf { it.locksSession }?.name

    if (focusMode) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ActiveSessionContent(
                isOnBreak = isOnBreak,
                activeBlockers = activeBlockers,
                activeSchedule = activeSchedule,
                focusDurationMinutes = focusDurationMinutes,
                focusTimeRemaining = focusTimeRemaining,
                breakTimeRemaining = breakTimeRemaining,
                breakTotalSeconds = breakTotalSeconds,
                sessionElapsedSeconds = sessionElapsedSeconds,
                breaksUsedThisSession = breaksUsedThisSession,
                maxBreaksPerSession = maxBreaksPerSession,
                breaksAllowed = breaksAllowed,
                hideStopButton = hideStopButton,
                nfcLockMode = nfcLockMode,
                emergencyBreakAvailable = emergencyBreakAvailable,
                emergencyBreakDaysRemaining = emergencyBreakDaysRemaining,
                activeTagId = activeTalismanId,
                activeTagName = activeTagName,
                boundTalismanName = boundTalismanName,
                lockingTalismanName = lockingTalismanName,
                progressionEnabled = progressionEnabled,
                canAffordExtraBreak = canAffordExtraBreak,
                onStartClicked = onStartClicked,
                onTakeBreak = onTakeBreak,
                onEndBreak = onEndBreak,
                onEmergencyStop = onEmergencyStop,
                onBuyExtraBreak = onBuyExtraBreak
            )
            Spacer(modifier = Modifier.height(24.dp))
            setup()
        }
    } else {
        IdleContent(
            activeBlockers = activeBlockers,
            activeSchedule = activeSchedule,
            blockerLists = blockerLists,
            focusDurationMinutes = focusDurationMinutes,
            sessionBreaksEnabled = sessionBreaksEnabled,
            onBlockerToggled = onBlockerToggled,
            onDurationSelected = onDurationSelected,
            onSessionBreaksToggled = onSessionBreaksToggled,
            onStartClicked = onStartClicked,
            onCreateEnchantment = onCreateEnchantment,
            setup = setup,
            modifier = modifier
        )
    }
}

// ────────────────────────────────────────────────────────────
//  IDLE STATE
// ────────────────────────────────────────────────────────────

@Composable
private fun IdleContent(
    activeBlockers: List<Blocker>,
    activeSchedule: Schedule?,
    blockerLists: List<Blocker>,
    focusDurationMinutes: Int,
    sessionBreaksEnabled: Boolean,
    onBlockerToggled: (Blocker) -> Unit,
    onDurationSelected: (Int) -> Unit,
    onSessionBreaksToggled: (Boolean) -> Unit,
    onStartClicked: () -> Unit,
    onCreateEnchantment: () -> Unit,
    setup: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeSchedule == null) {
                AppCard {
                    Text(
                        stringResource(R.string.duration_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DurationPicker(focusDurationMinutes, onDurationSelected)
                }
                AppCard {
                    Text(
                        stringResource(R.string.home_select_enchantment),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    BlockListPicker(blockerLists, activeBlockers, onBlockerToggled, onCreateEnchantment)
                }
                AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    SwitchRow(
                        title = stringResource(R.string.home_allow_breaks),
                        checked = sessionBreaksEnabled,
                        onCheckedChange = onSessionBreaksToggled
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            setup()
        }

        // Pinned below the choices, so starting is always one tap away.
        val canStart = activeBlockers.isNotEmpty()
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!canStart) {
                Text(
                    text = stringResource(R.string.home_cast_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Button(
                onClick = onStartClicked,
                enabled = canStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.home_button_cast),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  ACTIVE / BREAK STATE
// ────────────────────────────────────────────────────────────

@Composable
private fun ActiveSessionContent(
    isOnBreak: Boolean,
    activeBlockers: List<Blocker>,
    activeSchedule: Schedule?,
    focusDurationMinutes: Int,
    focusTimeRemaining: Int,
    breakTimeRemaining: Int,
    breakTotalSeconds: Int,
    sessionElapsedSeconds: Long,
    breaksUsedThisSession: Int,
    maxBreaksPerSession: Int,
    breaksAllowed: Boolean,
    hideStopButton: Boolean,
    nfcLockMode: Boolean,
    emergencyBreakAvailable: Boolean,
    emergencyBreakDaysRemaining: Int,
    activeTagId: String?,
    activeTagName: String?,
    boundTalismanName: String?,
    /** Set when a talisman started this session and only it may end it. */
    lockingTalismanName: String?,
    progressionEnabled: Boolean,
    canAffordExtraBreak: Boolean,
    onStartClicked: () -> Unit,
    onTakeBreak: () -> Unit,
    onEndBreak: () -> Unit,
    onEmergencyStop: () -> Unit,
    onBuyExtraBreak: () -> Unit
) {
    // Status header
    val statusColor by animateColorAsState(
        targetValue = when {
            isOnBreak -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        label = "statusColor"
    )

    Text(
        text = when {
            isOnBreak -> stringResource(R.string.home_status_on_break)
            else -> stringResource(R.string.home_status_active)
        },
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        color = statusColor
    )

    if (activeBlockers.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = activeBlockers.joinToString(", ") { it.name },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    // NFC Lock badge
    if (nfcLockMode) {
        AssistChip(
            onClick = {},
            label = { Text(stringResource(R.string.home_nfc_lock_active)) },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                labelColor = MaterialTheme.colorScheme.onErrorContainer
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    Spacer(modifier = Modifier.height(16.dp))
    when {
        isOnBreak -> TimerRing(
            seconds = breakTimeRemaining,
            fraction = fractionOf(breakTimeRemaining, breakTotalSeconds),
            color = MaterialTheme.colorScheme.tertiary,
            label = stringResource(R.string.home_break_remaining)
        )
        focusTimeRemaining > 0 -> TimerRing(
            seconds = focusTimeRemaining,
            fraction = fractionOf(focusTimeRemaining, focusDurationMinutes * 60),
            color = MaterialTheme.colorScheme.primary,
            label = stringResource(R.string.home_remaining)
        )
        // Open-ended: nothing to count down to, so count up on a full ring.
        else -> TimerRing(
            seconds = sessionElapsedSeconds.toInt(),
            fraction = 1f,
            color = MaterialTheme.colorScheme.primary,
            label = stringResource(R.string.home_elapsed)
        )
    }
    Spacer(modifier = Modifier.height(24.dp))

    // Active Schedule info card
    if (activeSchedule != null && activeBlockers.isNotEmpty()) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.home_ritual_name, activeSchedule.name),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (boundTalismanName != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    stringResource(R.string.home_unbind_with, boundTalismanName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    // Break info
    if (breaksAllowed) {
        Text(
            stringResource(R.string.home_breaks_used, breaksUsedThisSession, maxBreaksPerSession),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Break / End break button
    if (isOnBreak) {
        Button(
            onClick = onEndBreak,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.home_end_break_early))
        }
        Spacer(modifier = Modifier.height(16.dp))
    } else if (breaksAllowed && breaksUsedThisSession < maxBreaksPerSession) {
        FilledTonalButton(
            onClick = onTakeBreak,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            val breaksRemaining = maxBreaksPerSession - breaksUsedThisSession
            Text(stringResource(R.string.home_take_break_with_count, breaksRemaining))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    // Extra-break perk: when breaks are spent, mana can buy one more.
    // (A successful purchase raises the effective max, so the take-break
    // button above reappears on the next recomposition.)
    if (progressionEnabled && canAffordExtraBreak && !isOnBreak &&
        breaksAllowed && breaksUsedThisSession >= maxBreaksPerSession
    ) {
        FilledTonalButton(onClick = onBuyExtraBreak) {
            Text(stringResource(R.string.home_extra_break_button, Perk.EXTRA_BREAK.costMana))
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Emergency stop
    var showEmergencyConfirm by remember { mutableStateOf(false) }
    if (!isOnBreak && (!breaksAllowed || breaksUsedThisSession >= maxBreaksPerSession)) {
        if (emergencyBreakAvailable) {
            OutlinedButton(
                onClick = { showEmergencyConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.home_emergency_stop))
            }
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Text(
                pluralStringResource(R.plurals.home_emergency_stop_days_remaining, emergencyBreakDaysRemaining, emergencyBreakDaysRemaining),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showEmergencyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmergencyConfirm = false },
            title = { Text(stringResource(R.string.home_emergency_stop)) },
            text = { Text(stringResource(R.string.home_emergency_stop_confirm_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        showEmergencyConfirm = false
                        onEmergencyStop()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.home_use_emergency_stop))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEmergencyConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Dispel button
    val boundToTalisman = (activeSchedule != null && activeSchedule.unbindingTalismanId != null) ||
        lockingTalismanName != null
    val isButtonEnabled = !boundToTalisman
    val shouldHideButton = nfcLockMode ||
        (hideStopButton && focusDurationMinutes > 0 && !boundToTalisman)

    if (!shouldHideButton && !isOnBreak) {
        OutlinedButton(
            onClick = onStartClicked,
            enabled = isButtonEnabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text(
                text = if (boundToTalisman) stringResource(R.string.home_button_bound)
                else stringResource(R.string.home_button_dispel),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    // Talisman / NFC info
    activeTagId?.let {
        Text(
            text = stringResource(R.string.home_triggered_by_talisman, activeTagName ?: it),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (activeSchedule != null && activeSchedule.unbindingTalismanId != null) {
        Text(
            stringResource(R.string.home_scan_to_dispel, boundTalismanName ?: ""),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (lockingTalismanName != null && activeSchedule == null) {
        Text(
            stringResource(R.string.focus_talisman_locked, lockingTalismanName),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (nfcLockMode && activeSchedule?.unbindingTalismanId == null && lockingTalismanName == null) {
        Text(
            stringResource(R.string.home_scan_talisman_to_dispel),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

// ────────────────────────────────────────────────────────────
//  PIECES
// ────────────────────────────────────────────────────────────

private fun fractionOf(remaining: Int, total: Int): Float? =
    if (total > 0) remaining.toFloat() / total else null

@Composable
private fun TimerRing(seconds: Int, fraction: Float?, color: Color, label: String) {
    // Long sessions read as h:mm:ss instead of an ever-growing minute count.
    val clockText = formatClock(seconds)
    RingGauge(fraction = fraction, color = color, size = 256.dp) {
        Text(
            text = clockText,
            style = if (clockText.length > 5) MaterialTheme.typography.displayMedium
                    else MaterialTheme.typography.displayLarge
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The block lists as chips: any number can be on for one session. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockListPicker(
    blockerLists: List<Blocker>,
    selectedBlockers: List<Blocker>,
    onToggled: (Blocker) -> Unit,
    onCreate: () -> Unit
) {
    val selectedNames = selectedBlockers.map { it.name }.toSet()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        blockerLists.forEach { blocker ->
            val selected = blocker.name in selectedNames
            FilterChip(
                selected = selected,
                onClick = { onToggled(blocker) },
                label = { Text(blocker.name) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null
            )
        }
        AssistChip(
            onClick = onCreate,
            label = { Text(stringResource(R.string.home_create_enchantment)) },
            leadingIcon = {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        )
    }
}

private val DURATION_CHOICES = listOf(15, 25, 45, 60, 120)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationPicker(selectedDuration: Int, onDurationSelected: (Int) -> Unit) {
    var showCustomDialog by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DURATION_CHOICES.forEach { minutes ->
            FilterChip(
                selected = selectedDuration == minutes,
                onClick = { onDurationSelected(minutes) },
                label = { Text(formatDuration(minutes)) }
            )
        }
        FilterChip(
            selected = selectedDuration == 0,
            onClick = { onDurationSelected(0) },
            label = { Text(stringResource(R.string.duration_unlimited)) }
        )
        val isCustom = selectedDuration > 0 && selectedDuration !in DURATION_CHOICES
        FilterChip(
            selected = isCustom,
            onClick = {
                customInput = if (selectedDuration > 0) selectedDuration.toString() else "90"
                showCustomDialog = true
            },
            label = {
                Text(
                    if (isCustom) formatDuration(selectedDuration)
                    else stringResource(R.string.duration_custom)
                )
            }
        )
    }

    if (showCustomDialog) {
        val parsed = customInput.trim().toIntOrNull()
        val isValid = parsed != null && parsed in 1..480
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(stringResource(R.string.duration_custom_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { input ->
                            customInput = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text(stringResource(R.string.duration_custom_minutes_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.duration_custom_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        parsed?.let { onDurationSelected(it) }
                        showCustomDialog = false
                    },
                    enabled = isValid
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCustomDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
