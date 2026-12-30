package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.GoalToday
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.AppOpenStats
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.RefillPauseReason
import com.infinicada.focuspocus.limit.WellApp
import com.infinicada.focuspocus.limit.WellApps
import com.infinicada.focuspocus.limit.WellMath
import com.infinicada.focuspocus.limit.WellSnapshot
import com.infinicada.focuspocus.model.AppInfo
import com.infinicada.focuspocus.model.Perk
import com.infinicada.focuspocus.model.Trial
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.AppIcon
import com.infinicada.focuspocus.ui.components.IconBadge
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.RingGauge
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.TrialRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration
import kotlinx.coroutines.delay

/** Tiles per row in the "Request time" app grid. */

/**
 * The app's default screen: the Mana Well and the apps behind it. The Well
 * card shows how much time is left and lets mana top it up; running pacts
 * can be ended early to pour the rest back; "Request time" offers every Well
 * app without a running pact; then come the day's trials and the app list,
 * which leads to the editor.
 */
@Composable
fun WellHomeScreen(
    installedApps: List<AppInfo>,
    wellApps: List<WellApp>,
    pendingRemovals: Map<String, Long>,
    activePacts: Map<String, Long>,
    todayOpenStats: Map<String, AppOpenStats>,
    nowMillis: Long,
    sessionActive: Boolean,
    isOnBreak: Boolean,
    sessionLabel: String,
    sessionTimeRemaining: Int,
    breakTimeRemaining: Int,
    progressionEnabled: Boolean,
    manaBalance: Long,
    batteryUnrestricted: Boolean,
    onFixBattery: () -> Unit,
    onOpenFocus: () -> Unit,
    onEditWellApps: () -> Unit,
    onEndPact: (packageName: String) -> Unit,
    onRequestTime: (packageName: String, minutes: Int) -> Unit,
    well: WellSnapshot,
    wellChannelCost: Long,
    onChannelMana: () -> Boolean,
    modifier: Modifier = Modifier,
    trials: List<Trial> = emptyList(),
    onClaimTrial: (Trial) -> Unit = {},
    /** Well apps the running focus session blocks: no pact is offered for these. */
    sessionBlockedPackages: Set<String> = emptySet(),
    onBlockedBySession: (appName: String) -> Unit = {},
    /** Apps resting after a pact: package to when it may be opened again. */
    cooldowns: Map<String, Long> = emptyMap(),
    /** What time in each Well app costs, in percent; missing means 100. */
    ratePercents: Map<String, Int> = emptyMap(),
    /** The daily goals that apply today; the row is left out when there are none. */
    goals: List<GoalToday> = emptyList(),
    onOpenGoals: () -> Unit = {},
    /** When the apps open without today's devotional entry; null when they aren't waiting for it. */
    devotionalHoldUntil: Long? = null,
    onOpenDevotional: () -> Unit = {}
) {
    // Names come only from the installed-apps scan; a package the scan hasn't
    // reached falls back to its raw name — no PackageManager call here.
    val names = remember(installedApps) { installedApps.associate { it.packageName to it.name } }
    val running = remember(wellApps, activePacts, nowMillis) {
        wellApps.map { it.packageName }.filter { (activePacts[it] ?: 0L) > nowMillis }
    }
    // Open apps first, then the ones opened most.
    val sortedApps = remember(wellApps, running, todayOpenStats) {
        wellApps.sortedWith(
            compareByDescending<WellApp> { it.packageName in running }
                .thenByDescending { todayOpenStats[it.packageName]?.opens ?: 0 }
        )
    }
    // The dashboard's clock can trail the snapshot by a beat right after a
    // draw; never read the Well at an instant before it was taken.
    val wellNow = maxOf(nowMillis, well.takenAtMillis)

    val heldMillis = devotionalHoldUntil?.let { it - nowMillis }?.takeIf { it > 0L }

    var requestTarget by remember { mutableStateOf<String?>(null) }

    val goalsItem: LazyListScope.() -> Unit = {
        if (goals.isNotEmpty()) item(key = "goals") { GoalsRow(goals, onOpenGoals) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sessionActive) {
            item {
                SessionBanner(
                    isOnBreak = isOnBreak,
                    sessionLabel = sessionLabel,
                    sessionTimeRemaining = sessionTimeRemaining,
                    breakTimeRemaining = breakTimeRemaining,
                    onClick = onOpenFocus
                )
            }
        }

        // OEM battery optimizers are the classic silent killer of the
        // enforcement service — warn as soon as there is something to break.
        if (!batteryUnrestricted && wellApps.isNotEmpty()) {
            item { BatteryWarning(onFixBattery) }
        }

        if (wellApps.isEmpty()) {
            item { WellEmptyState(onAddApps = onEditWellApps) }
            goalsItem()
            return@LazyColumn
        }

        if (heldMillis != null) {
            item(key = "devotional-first") {
                AppCard(contentPadding = PaddingValues(0.dp)) {
                    NavRow(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = stringResource(R.string.devotional_first_banner),
                        subtitle = stringResource(
                            R.string.devotional_first_eta, formatDuration(WellMath.wholeMinutesCeil(heldMillis))
                        ),
                        onClick = onOpenDevotional
                    )
                }
            }
        }

        item(key = "well-panel") {
            WellPanel(
                well = well,
                nowMillis = wellNow,
                progressionEnabled = progressionEnabled,
                manaBalance = manaBalance,
                channelCost = wellChannelCost,
                onChannelMana = onChannelMana
            )
        }

        goalsItem()

        item(key = "apps") {
            SectionHeader(stringResource(R.string.home_well_apps_header)) {
                TextButton(onClick = onEditWellApps) { Text(stringResource(R.string.home_well_edit)) }
            }
            AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
                sortedApps.forEach { app ->
                    val pkg = app.packageName
                    WellAppRow(
                        packageName = pkg,
                        appName = names[pkg] ?: pkg,
                        opensToday = todayOpenStats[pkg]?.opens ?: 0,
                        openUntil = activePacts[pkg]?.takeIf { pkg in running },
                        restsUntil = cooldowns[pkg]?.takeIf { it > nowMillis },
                        removalAt = pendingRemovals[pkg],
                        blockedBySession = pkg in sessionBlockedPackages,
                        waitsForDevotional = heldMillis != null,
                        nowMillis = nowMillis,
                        onOpen = {
                            // A pact for an app the session blocks would be paid
                            // for and then blocked anyway.
                            if (pkg in sessionBlockedPackages) onBlockedBySession(names[pkg] ?: pkg)
                            else requestTarget = pkg
                        },
                        onEnd = { onEndPact(pkg) }
                    )
                }
            }
        }

        if (progressionEnabled && trials.isNotEmpty()) {
            item(key = "trials") {
                SectionHeader(stringResource(R.string.home_trials_header))
                Spacer(modifier = Modifier.height(8.dp))
                AppCard {
                    trials.forEachIndexed { index, trial ->
                        TrialRow(trial = trial, onClaim = onClaimTrial)
                        if (index != trials.lastIndex) Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    val target = requestTarget
    if (target != null && heldMillis != null) {
        DevotionalFirstDialog(
            packageName = target,
            appName = names[target] ?: target,
            opensInMillis = heldMillis,
            onWrite = {
                requestTarget = null
                onOpenDevotional()
            },
            onDismiss = { requestTarget = null }
        )
    } else target?.let { pkg ->
        // Only what the Well holds — the same limit the launcher overlay applies.
        PactRequestDialog(
            packageName = pkg,
            appName = names[pkg] ?: pkg,
            choicesMinutes = WellMath.limitChoices(
                WellApps.PACT_CHOICES, well.availableMinutesAt(wellNow), ratePercents[pkg] ?: 100
            ),
            ratePercent = ratePercents[pkg] ?: 100,
            well = well,
            nowMillis = wellNow,
            onRequest = { minutes ->
                requestTarget = null
                onRequestTime(pkg, minutes)
            },
            onDismiss = { requestTarget = null }
        )
    }
}

/** The block screen's words for a held app, before any time is picked for it. */
@Composable
private fun DevotionalFirstDialog(
    packageName: String,
    appName: String,
    opensInMillis: Long,
    onWrite: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(packageName = packageName, contentDescription = null, modifier = Modifier.size(40.dp)) },
        title = { Text(stringResource(R.string.devotional_first_title), textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.devotional_first_body, appName))
                Text(
                    stringResource(
                        R.string.devotional_first_eta, formatDuration(WellMath.wholeMinutesCeil(opensInMillis))
                    )
                )
            }
        },
        confirmButton = {
            Button(onClick = onWrite) { Text(stringResource(R.string.devotional_first_write)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.overlay_close)) }
        }
    )
}

/** Which daily goals are still to do; leads to the Goals tab. */
@Composable
private fun GoalsRow(goals: List<GoalToday>, onClick: () -> Unit) {
    val left = goals.filterNot { it.done }.map { stringResource(it.page.titleRes) }
    AppCard(contentPadding = PaddingValues(0.dp)) {
        NavRow(
            icon = if (left.isEmpty()) Icons.Filled.Check else Icons.Filled.Flag,
            title = stringResource(R.string.goals_today),
            subtitle = if (left.isEmpty()) stringResource(R.string.goals_all_done)
            else stringResource(R.string.goals_left, left.joinToString(", ")),
            onClick = onClick
        )
    }
}

@Composable
private fun BatteryWarning(onFix: () -> Unit) {
    AppCard(
        color = MaterialTheme.colorScheme.errorContainer,
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.home_battery_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onFix) {
                Text(
                    stringResource(R.string.home_battery_warning_fix),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  ACTIVE SESSION BANNER
// ────────────────────────────────────────────────────────────

@Composable
private fun SessionBanner(
    isOnBreak: Boolean,
    sessionLabel: String,
    sessionTimeRemaining: Int,
    breakTimeRemaining: Int,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val accent = if (isOnBreak) scheme.onTertiaryContainer else scheme.onPrimaryContainer
    AppCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        color = if (isOnBreak) scheme.tertiaryContainer else scheme.primaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isOnBreak) Icons.Filled.Coffee else Icons.Filled.Timer,
                contentDescription = null,
                tint = accent
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = if (isOnBreak) stringResource(R.string.home_status_on_break)
                           else stringResource(R.string.home_status_active),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent
                )
                val detail = when {
                    isOnBreak -> stringResource(
                        R.string.home_session_banner_time_left, formatClock(breakTimeRemaining)
                    )
                    sessionTimeRemaining > 0 && sessionLabel.isNotEmpty() -> stringResource(
                        R.string.home_session_banner_detail,
                        sessionLabel,
                        formatClock(sessionTimeRemaining)
                    )
                    sessionTimeRemaining > 0 -> stringResource(
                        R.string.home_session_banner_time_left, formatClock(sessionTimeRemaining)
                    )
                    else -> sessionLabel
                }
                if (detail.isNotEmpty()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent
                    )
                }
                Text(
                    text = stringResource(R.string.home_session_banner_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  TIME BANK
// ────────────────────────────────────────────────────────────

/**
 * The time bank at a glance: how much is left in the shared pool, how fast it
 * comes back, and how much was used today. Buying time with points is the
 * card's only action; time is spent by opening an app.
 */
@Composable
private fun WellPanel(
    well: WellSnapshot,
    nowMillis: Long,
    progressionEnabled: Boolean,
    manaBalance: Long,
    channelCost: Long,
    onChannelMana: () -> Boolean
) {
    val levelMillis = well.levelMillisAt(nowMillis)
    val minutes = (levelMillis / WellMath.MINUTE_MS).toInt()
    val capacityMillis = well.capacityMinutes * WellMath.MINUTE_MS
    val full = levelMillis >= capacityMillis
    var showChannelDialog by remember { mutableStateOf(false) }

    AppCard(contentPadding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingGauge(
                fraction = levelMillis.toFloat() / capacityMillis,
                color = MaterialTheme.colorScheme.primary,
                size = 144.dp,
                stroke = 12.dp,
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text("$minutes", style = MaterialTheme.typography.displayMedium)
                Text(
                    stringResource(R.string.well_ring_label, well.capacityMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 104.dp)
                )
            }
            Spacer(modifier = Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val pauseReason = well.refillPauseReasonAt(nowMillis)
                Text(
                    text = when {
                        full -> stringResource(R.string.well_full)
                        well.refillIntervalMinutes <= 0 -> stringResource(R.string.well_refill_off)
                        pauseReason == RefillPauseReason.MORNING_FOCUS ->
                            stringResource(R.string.well_paused_morning_focus, well.refillGate.morningFocusMinutes)
                        pauseReason == RefillPauseReason.QUIET_HOURS ->
                            stringResource(R.string.well_paused_quiet_hours)
                        pauseReason == RefillPauseReason.MOVEMENT ->
                            stringResource(R.string.well_paused_movement)
                        pauseReason == RefillPauseReason.LEARNING ->
                            stringResource(R.string.well_paused_learning)
                        else -> stringResource(
                            R.string.well_refill_line,
                            well.effectiveRefillIntervalAt(nowMillis),
                            formatDuration(
                                WellMath.wholeMinutesCeil(
                                    well.millisUntilMinutes(well.capacityMinutes, nowMillis) ?: 0L
                                )
                            )
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    stringResource(R.string.well_drawn_today, well.drawnTodayMinutes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (progressionEnabled) {
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(
                onClick = { showChannelDialog = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.well_channel_cta, Perk.WELL_CHANNEL_GRANT, channelCost))
            }
        }
    }

    if (showChannelDialog) {
        // All or nothing, like the store itself: a pour is refused unless the
        // whole grant fits under the capacity.
        val hasRoom = levelMillis + Perk.WELL_CHANNEL_GRANT * WellMath.MINUTE_MS <= capacityMillis
        WellChannelDialog(
            cost = channelCost,
            manaBalance = manaBalance,
            hasRoom = hasRoom,
            onConfirm = {
                showChannelDialog = false
                onChannelMana()
            },
            onDismiss = { showChannelDialog = false }
        )
    }
}

/**
 * Confirms pouring mana into the Well. The price is shown before the tap
 * because it moves: every pour in a day doubles the next one.
 */
@Composable
private fun WellChannelDialog(
    cost: Long,
    manaBalance: Long,
    hasRoom: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val affordable = manaBalance >= cost
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.well_channel_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.well_channel_message, cost, Perk.WELL_CHANNEL_GRANT),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    stringResource(R.string.well_channel_doubling_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val blocker = when {
                    !hasRoom -> stringResource(R.string.well_channel_no_room, Perk.WELL_CHANNEL_GRANT)
                    !affordable -> stringResource(R.string.well_channel_balance, manaBalance)
                    else -> null
                }
                if (blocker != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        blocker,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = hasRoom && affordable) {
                Text(stringResource(R.string.well_channel_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

// ────────────────────────────────────────────────────────────
//  APP LIST
// ────────────────────────────────────────────────────────────

/**
 * One limited app. Its button opens it (after the pause and the minute choice)
 * or, while its time is running, ends that early and hands the rest back.
 */
@Composable
private fun WellAppRow(
    packageName: String,
    appName: String,
    opensToday: Int,
    /** When the running pact ends; null while the app is closed. */
    openUntil: Long?,
    /** When it may be opened again; null when it isn't resting. */
    restsUntil: Long?,
    removalAt: Long?,
    /** Dimmed: the running focus session blocks it, and a tap says so. */
    blockedBySession: Boolean,
    /** Closed until today's devotional entry is written. */
    waitsForDevotional: Boolean,
    nowMillis: Long,
    onOpen: () -> Unit,
    onEnd: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .alpha(if (blockedBySession && openUntil == null) 0.45f else 1f)
    ) {
        AppIcon(packageName = packageName, contentDescription = null, modifier = Modifier.size(40.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                appName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (openUntil != null) {
                    stringResource(
                        R.string.home_guard_pact_left,
                        formatDuration(GuardStatus.minutesUntil(openUntil, nowMillis))
                    )
                } else if (restsUntil != null) {
                    stringResource(
                        R.string.home_request_cooldown,
                        formatDuration(WellMath.wholeMinutesCeil(restsUntil - nowMillis))
                    )
                } else if (waitsForDevotional) {
                    stringResource(R.string.devotional_first_row)
                } else {
                    pluralStringResource(R.plurals.pacts_today_opens, opensToday, opensToday)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (openUntil != null) scheme.primary else scheme.onSurfaceVariant
            )
            if (removalAt != null) {
                Text(
                    stringResource(
                        R.string.well_app_removal_pending,
                        formatDuration(GuardStatus.minutesUntil(removalAt, nowMillis).coerceAtLeast(1))
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.tertiary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (openUntil != null) {
            // Ending early hands the unused minutes back, and a slip costs
            // nothing but asking again, so it goes straight through.
            OutlinedButton(onClick = onEnd) { Text(stringResource(R.string.home_end_pact)) }
        } else {
            FilledTonalButton(onClick = onOpen, enabled = restsUntil == null) { Text(stringResource(R.string.pacts_request_time)) }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  REQUEST-TIME DIALOG
// ────────────────────────────────────────────────────────────

/**
 * The pact overlay's in-app twin. With Warden greying on, a Well app is
 * OS-suspended and its launcher icon leads only to a system "app is paused"
 * dialog — so the conscious time choice happens here instead. The same
 * few-second pause gates the choices so the dashboard isn't a lower-friction
 * side door than the overlay it mirrors.
 */
@Composable
private fun PactRequestDialog(
    packageName: String,
    appName: String,
    choicesMinutes: List<Int>,
    well: WellSnapshot,
    nowMillis: Long,
    /** What the time costs, in percent of its length. */
    ratePercent: Int,
    onRequest: (minutes: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var remainingSeconds by remember { mutableIntStateOf(3) }
    val countdownDone = remainingSeconds <= 0
    // Too little in the Well for even the smallest choice: nothing to grant.
    val wellDry = choicesMinutes.isEmpty()
    val pactMinutes = WellApps.PACT_CHOICES.min()
    val neededMinutes = WellMath.wholeMinutesCeil(WellMath.costMillis(pactMinutes, ratePercent))

    LaunchedEffect(Unit) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(packageName = packageName, contentDescription = null, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text(appName)
            }
        },
        text = {
            Column {
                Text(
                    if (wellDry) stringResource(R.string.overlay_well_dry_body, appName)
                    else stringResource(R.string.overlay_pact_prompt, appName),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    stringResource(R.string.well_level_line, well.availableMinutesAt(nowMillis), well.capacityMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                if (ratePercent != 100) {
                    Text(
                        stringResource(R.string.well_group_rate, ratePercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (wellDry) {
                    val waitMillis = well.millisUntilMinutes(neededMinutes, nowMillis)
                    Text(
                        if (waitMillis != null) {
                            stringResource(
                                R.string.overlay_well_dry_eta,
                                pactMinutes,
                                formatDuration(WellMath.wholeMinutesCeil(waitMillis))
                            )
                        } else {
                            stringResource(R.string.overlay_well_dry_no_refill)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        stringResource(R.string.overlay_pact_well_desc, appName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Hint(stringResource(R.string.overlay_pact_cooldown_note, appName))
                    if (!countdownDone) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.overlay_pact_wait, remainingSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    choicesMinutes.forEach { minutes ->
                        OutlinedButton(
                            onClick = { onRequest(minutes) },
                            enabled = countdownDone,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(pluralStringResource(R.plurals.overlay_pact_choice_minutes, minutes, minutes))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                // With a dry Well there was never an offer to turn down.
                Text(
                    if (wellDry) stringResource(R.string.overlay_close)
                    else stringResource(R.string.overlay_pact_decline)
                )
            }
        }
    )
}

// ────────────────────────────────────────────────────────────
//  EMPTY STATE
// ────────────────────────────────────────────────────────────

@Composable
private fun WellEmptyState(onAddApps: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(Icons.Filled.HourglassEmpty, size = 88.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            stringResource(R.string.home_well_empty_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            stringResource(R.string.home_well_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onAddApps) {
            Text(stringResource(R.string.home_well_add))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            stringResource(R.string.home_guard_empty_focus_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
