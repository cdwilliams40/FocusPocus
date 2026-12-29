package com.infinicada.focuspocus.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.DeviceOwnerManager
import com.infinicada.focuspocus.ProtectionHealth
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.limit.GuardStatus
import com.infinicada.focuspocus.limit.WellMath
import com.infinicada.focuspocus.limit.WellSettings
import com.infinicada.focuspocus.limit.WellSettingsState
import com.infinicada.focuspocus.ui.components.AppBackground
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.RadioRow
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.SwitchRow
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration
import com.infinicada.focuspocus.ui.theme.ColorTheme
import com.infinicada.focuspocus.ui.theme.ThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    protectionStatus: ProtectionHealth.Status,
    onFixAccessibility: () -> Unit,
    onFixUsageAccess: () -> Unit,
    onFixNotifications: () -> Unit,
    onFixBattery: () -> Unit,
    modifier: Modifier = Modifier,
    onFixExactAlarms: () -> Unit = {},
    createDiagnostics: () -> String = { "" },
    onShareDiagnostics: (String) -> Unit = {},
    enforcementLog: List<com.infinicada.focuspocus.EnforcementLogEntry> = emptyList(),
    onClearEnforcementLog: () -> Unit = {},
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    colorTheme: ColorTheme,
    onColorThemeChanged: (ColorTheme) -> Unit,
    breakDurationMinutes: Int,
    maxBreaksPerSession: Int,
    onBreakDurationChanged: (Int) -> Unit,
    onMaxBreaksChanged: (Int) -> Unit,
    emergencyBreakCadenceWeeks: Int,
    onEmergencyBreakCadenceChanged: (Int) -> Unit,
    autoBreakEnabled: Boolean,
    onAutoBreakEnabledChanged: (Boolean) -> Unit,
    autoBreakIntervalMinutes: Int,
    onAutoBreakIntervalChanged: (Int) -> Unit,
    hideStopButton: Boolean,
    onHideStopButtonChanged: (Boolean) -> Unit,
    progressionEnabled: Boolean,
    onProgressionEnabledChanged: (Boolean) -> Unit,
    trialAlertsEnabled: Boolean,
    onTrialAlertsEnabledChanged: (Boolean) -> Unit,
    wellSettingsState: WellSettingsState,
    onWellSettingsRequested: (WellSettings) -> Unit,
    onCancelWellRevision: () -> Unit,
    wellRefillGate: com.infinicada.focuspocus.limit.WellGateState = com.infinicada.focuspocus.limit.WellGateState(),
    onWellRefillGateChanged: (Boolean, Int, Int, Boolean, Int) -> Unit = { _, _, _, _, _ -> },
    onCancelWellGateRevision: () -> Unit = {},
    /** The movement goal's card; null in builds without the Garmin feature. */
    movementCard: (@Composable () -> Unit)? = null,
    learningSummary: String,
    learningCard: @Composable () -> Unit,
    devotionalEnabled: Boolean,
    onDevotionalEnabledChanged: (Boolean) -> Unit,
    /** Open on this page; going back then leaves Settings. */
    startAt: SettingsSection? = null,
    autoBackupState: com.infinicada.focuspocus.AutoBackupState = com.infinicada.focuspocus.AutoBackupState(),
    onPickAutoBackupFolder: (android.net.Uri) -> Unit = {},
    onAutoBackupCadenceChanged: (com.infinicada.focuspocus.AutoBackupCadence) -> Unit = {},
    onRunAutoBackupNow: () -> Unit = {},
    muteNotifications: Boolean,
    isDndAccessGranted: Boolean,
    onMuteNotificationsChanged: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    nfcLockMode: Boolean,
    onNfcLockModeChanged: (Boolean) -> Unit,
    isDeviceOwner: Boolean,
    deviceOwnerEnforcement: Boolean,
    onDeviceOwnerEnforcementChanged: (Boolean) -> Unit,
    deviceOwnerSuspendPacts: Boolean,
    onDeviceOwnerSuspendPactsChanged: (Boolean) -> Unit,
    wardenRemovalRequestMillis: Long,
    onRequestWardenRemoval: () -> Unit,
    onCancelWardenRemoval: () -> Unit,
    onRefreshDeviceOwner: () -> Unit,
    onRemoveDeviceOwner: () -> Unit,
    analyticsConsent: Boolean,
    onAnalyticsConsentChanged: (Boolean) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    talismans: List<Talisman>,
    focusMode: Boolean,
    onNavigateBack: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf(startAt) }
    BackHandler(enabled = section != startAt) { section = startAt }
    val on = stringResource(R.string.label_on)
    val off = stringResource(R.string.label_off)
    val problems = protectionStatus.problemCount
    val summaries: Map<SettingsSection, String> = buildMap {
        put(
            SettingsSection.PROTECTION,
            if (problems == 0) stringResource(R.string.settings_protection_all_good)
            else pluralStringResource(R.plurals.settings_protection_problems, problems, problems)
        )
        val well = wellSettingsState.enforced
        put(
            SettingsSection.TIME_BANK,
            if (well.refillIntervalMinutes > 0) {
                stringResource(R.string.settings_well_terms, well.capacityMinutes, well.refillIntervalMinutes)
            } else {
                stringResource(R.string.settings_well_terms_no_refill, well.capacityMinutes)
            }
        )
        if (movementCard != null) {
            val goal = wellRefillGate.enforced.movement
            put(
                SettingsSection.MOVEMENT,
                if (goal.enabled) stringResource(R.string.movement_summary, goal.steps, goal.workoutMinutes)
                else off
            )
        }
        put(SettingsSection.LEARNING, learningSummary)
        put(SettingsSection.DEVOTIONAL, if (devotionalEnabled) on else off)
        put(SettingsSection.FOCUS, stringResource(R.string.settings_focus_summary))
        put(SettingsSection.POINTS, if (progressionEnabled) on else off)
        put(SettingsSection.STRICT, if (isDeviceOwner) on else off)
        put(SettingsSection.APPEARANCE, "${colorThemeName(colorTheme)} · ${themeName(themeMode)}")
        put(SettingsSection.BACKUP, stringResource(R.string.settings_backup_summary))
        put(SettingsSection.PRIVACY, stringResource(R.string.settings_privacy_summary))
    }

    AppBackground(modifier = modifier) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(section?.titleRes ?: R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = { if (section != startAt) section = startAt else onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                }
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                // Each page starts at its own top.
                .verticalScroll(key(section) { rememberScrollState() })
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (section == null) {
                SettingsOverview(
                    summaries = summaries,
                    onOpen = { section = it }
                )
            }

            if (section == SettingsSection.PROTECTION) {
                // Protection Health Card — the "am I actually protected?" glance
                AppCard {
                    Column {
                        if (protectionStatus.allHealthy) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.settings_protection_all_good),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        ProtectionHealthRow(
                            healthy = protectionStatus.accessibilityEnabled,
                            title = stringResource(R.string.settings_protection_accessibility),
                            problem = stringResource(R.string.settings_protection_accessibility_off),
                            onFix = onFixAccessibility
                        )
                        ProtectionHealthRow(
                            healthy = protectionStatus.usageAccessGranted,
                            title = stringResource(R.string.settings_protection_usage),
                            problem = stringResource(R.string.settings_protection_usage_off),
                            onFix = onFixUsageAccess
                        )
                        ProtectionHealthRow(
                            healthy = protectionStatus.notificationsEnabled,
                            title = stringResource(R.string.settings_protection_notifications),
                            problem = stringResource(R.string.settings_protection_notifications_off),
                            onFix = onFixNotifications
                        )
                        ProtectionHealthRow(
                            healthy = protectionStatus.batteryUnrestricted,
                            title = stringResource(R.string.settings_protection_battery),
                            problem = stringResource(R.string.settings_protection_battery_off),
                            onFix = onFixBattery
                        )
                        ProtectionHealthRow(
                            healthy = protectionStatus.exactAlarmsAllowed,
                            title = stringResource(R.string.settings_protection_exact_alarms),
                            problem = stringResource(R.string.settings_protection_exact_alarms_off),
                            onFix = onFixExactAlarms
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        var showEnforcementLog by remember { mutableStateOf(false) }
                        TextButton(onClick = { showEnforcementLog = true }) {
                            Text(stringResource(R.string.settings_enforcement_log_button))
                        }
                        if (showEnforcementLog) {
                            val timeFormat = remember {
                                java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US)
                            }
                            AlertDialog(
                                onDismissRequest = { showEnforcementLog = false },
                                title = { Text(stringResource(R.string.settings_enforcement_log_title)) },
                                text = {
                                    if (enforcementLog.isEmpty()) {
                                        Text(
                                            stringResource(R.string.settings_enforcement_log_empty),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            enforcementLog.forEach { entry ->
                                                Text(
                                                    text = "${timeFormat.format(java.util.Date(entry.timestampMillis))} [${entry.category}] ${entry.message}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showEnforcementLog = false }) {
                                        Text(stringResource(R.string.action_done))
                                    }
                                },
                                dismissButton = if (enforcementLog.isNotEmpty()) {
                                    {
                                        TextButton(onClick = { onClearEnforcementLog() }) {
                                            Text(stringResource(R.string.settings_enforcement_log_clear))
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                DiagnosticsCard(createDiagnostics, onShareDiagnostics)
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.APPEARANCE) {
                SectionHeader(stringResource(R.string.settings_colors))
                Spacer(modifier = Modifier.height(8.dp))
                AppCard {
                    Column {
                        ColorTheme.entries.forEach { theme ->
                            RadioRow(
                                title = colorThemeName(theme),
                                selected = colorTheme == theme,
                                onClick = { onColorThemeChanged(theme) }
                            ) { ThemeSwatches(theme) }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(stringResource(R.string.settings_brightness))
                Spacer(modifier = Modifier.height(8.dp))
                AppCard {
                    Column {
                        ThemeMode.entries.forEach { mode ->
                            RadioRow(
                                title = themeName(mode),
                                selected = themeMode == mode,
                                onClick = { onThemeModeChanged(mode) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.FOCUS) {
                // Focus Behavior Card
                AppCard {
                    Column {
                        if (focusMode) {
                            Text(
                                stringResource(R.string.settings_cannot_change_active),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Text(
                            pluralStringResource(R.plurals.settings_break_duration, breakDurationMinutes, breakDurationMinutes),
                            color = if (focusMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = breakDurationMinutes.coerceIn(1, 30).toFloat(),
                            onValueChange = { onBreakDurationChanged(it.roundToInt()) },
                            valueRange = 1f..30f,
                            steps = 28,
                            enabled = !focusMode,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            stringResource(R.string.settings_breaks_per_session, maxBreaksPerSession),
                            color = if (focusMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = maxBreaksPerSession.coerceIn(1, 10).toFloat(),
                            onValueChange = { onMaxBreaksChanged(it.roundToInt()) },
                            valueRange = 1f..10f,
                            steps = 8,
                            enabled = !focusMode,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SwitchRow(
                            title = stringResource(R.string.settings_auto_break),
                            description = stringResource(R.string.settings_auto_break_desc),
                            checked = autoBreakEnabled,
                            onCheckedChange = onAutoBreakEnabledChanged,
                            enabled = !focusMode
                        )

                        if (autoBreakEnabled) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.settings_auto_break_interval, autoBreakIntervalMinutes),
                                color = if (focusMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = autoBreakIntervalMinutes.coerceIn(5, 60).toFloat(),
                                onValueChange = { onAutoBreakIntervalChanged((it / 5).roundToInt() * 5) },
                                valueRange = 5f..60f,
                                steps = 10,
                                enabled = !focusMode,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            pluralStringResource(R.plurals.settings_emergency_cooldown, emergencyBreakCadenceWeeks, emergencyBreakCadenceWeeks),
                            color = if (focusMode) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.settings_emergency_cooldown_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = emergencyBreakCadenceWeeks.coerceIn(2, 8).toFloat(),
                            onValueChange = { onEmergencyBreakCadenceChanged(it.roundToInt()) },
                            valueRange = 2f..8f,
                            steps = 5,
                            enabled = !focusMode,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SwitchRow(
                            title = stringResource(R.string.settings_hide_stop_button),
                            description = stringResource(R.string.settings_hide_stop_button_desc),
                            checked = hideStopButton,
                            onCheckedChange = onHideStopButtonChanged,
                            enabled = !focusMode
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.POINTS) {
                // Progression Card
                AppCard {
                    Column {

                        SwitchRow(
                            title = stringResource(R.string.settings_progression_toggle),
                            description = stringResource(R.string.settings_progression_desc),
                            checked = progressionEnabled,
                            onCheckedChange = onProgressionEnabledChanged
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SwitchRow(
                            title = stringResource(R.string.settings_trial_alerts_toggle),
                            description = stringResource(R.string.settings_trial_alerts_desc),
                            checked = trialAlertsEnabled,
                            onCheckedChange = onTrialAlertsEnabledChanged,
                            enabled = progressionEnabled
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.FOCUS) {
                // Notifications Card
                AppCard {
                    Column {
                        Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))

                        SwitchRow(
                            title = stringResource(R.string.settings_mute_during_focus),
                            description = stringResource(R.string.settings_mute_desc),
                            checked = muteNotifications,
                            onCheckedChange = onMuteNotificationsChanged,
                            enabled = isDndAccessGranted
                        )

                        if (!isDndAccessGranted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onOpenDndSettings,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.settings_grant_notification))
                            }
                            Text(
                                stringResource(R.string.settings_notification_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.FOCUS) {
                // Security Card
                AppCard {
                    Column {
                        Text(stringResource(R.string.settings_security), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))

                        SwitchRow(
                            title = stringResource(R.string.settings_talisman_lock),
                            description = stringResource(R.string.settings_talisman_lock_desc),
                            checked = nfcLockMode,
                            onCheckedChange = onNfcLockModeChanged,
                            enabled = !focusMode && talismans.isNotEmpty()
                        )

                        if (talismans.isEmpty()) {
                            Text(
                                stringResource(R.string.settings_add_talisman_first),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.TIME_BANK) {
                // Mana Well Card — one slowly refilling pool of time for the Well apps
                WellSettingsCard(
                    state = wellSettingsState,
                    gateState = wellRefillGate,
                    onRequest = onWellSettingsRequested,
                    onCancelRevision = onCancelWellRevision,
                    onRefillGateChanged = onWellRefillGateChanged,
                    onCancelGateRevision = onCancelWellGateRevision
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.MOVEMENT) {
                movementCard?.let { card ->
                    card()
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (section == SettingsSection.LEARNING) {
                learningCard()
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.DEVOTIONAL) {
                AppCard {
                    SwitchRow(
                        title = stringResource(R.string.devotional_enable),
                        description = stringResource(R.string.devotional_enable_desc),
                        checked = devotionalEnabled,
                        onCheckedChange = onDevotionalEnabledChanged
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Hint(stringResource(R.string.devotional_privacy))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.STRICT) {
                // Warden Mode (device owner) Card
                var showRemoveWardenDialog by remember { mutableStateOf(false) }
                var showRequestRemovalDialog by remember { mutableStateOf(false) }
                AppCard {
                    Column {

                        if (isDeviceOwner) {
                            SwitchRow(
                                title = stringResource(R.string.settings_device_owner_suspend),
                                description = stringResource(R.string.settings_device_owner_suspend_desc),
                                checked = deviceOwnerEnforcement,
                                onCheckedChange = onDeviceOwnerEnforcementChanged
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            SwitchRow(
                                title = stringResource(R.string.settings_device_owner_suspend_pacts),
                                description = stringResource(R.string.settings_device_owner_suspend_pacts_desc),
                                checked = deviceOwnerSuspendPacts,
                                onCheckedChange = onDeviceOwnerSuspendPactsChanged,
                                // Greying rides on the master enforcement toggle above.
                                enabled = deviceOwnerEnforcement
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.settings_device_owner_active),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val warnContext = LocalContext.current
                            val isTestOnlyBuild = remember {
                                DeviceOwnerManager.isTestOnlyBuild(warnContext)
                            }
                            if (isTestOnlyBuild) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    stringResource(R.string.settings_device_owner_testonly_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            // Removal is a two-step act: request it, wait out the
                            // 24-hour cooling-off period, then remove for real. A
                            // 30-second tick keeps the countdown (and the unlock
                            // moment) live while the screen stays open.
                            var wardenNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
                            LaunchedEffect(wardenRemovalRequestMillis) {
                                while (wardenRemovalRequestMillis > 0L) {
                                    wardenNow = System.currentTimeMillis()
                                    delay(30_000L)
                                }
                            }
                            val removalUnlocked =
                                DeviceOwnerManager.isRemovalUnlocked(wardenRemovalRequestMillis, wardenNow)
                            when {
                                wardenRemovalRequestMillis <= 0L -> {
                                    OutlinedButton(
                                        onClick = { showRequestRemovalDialog = true },
                                        enabled = !focusMode,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(stringResource(R.string.settings_device_owner_remove_request))
                                    }
                                }
                                !removalUnlocked -> {
                                    Text(
                                        stringResource(
                                            R.string.settings_device_owner_remove_pending,
                                            formatDuration(
                                                GuardStatus.minutesUntil(
                                                    wardenRemovalRequestMillis +
                                                        DeviceOwnerManager.REMOVAL_COOLDOWN_MS,
                                                    wardenNow
                                                )
                                            )
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    TextButton(onClick = onCancelWardenRemoval) {
                                        Text(stringResource(R.string.settings_device_owner_remove_cancel_request))
                                    }
                                }
                                else -> {
                                    OutlinedButton(
                                        onClick = { showRemoveWardenDialog = true },
                                        enabled = !focusMode,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(stringResource(R.string.settings_device_owner_remove))
                                    }
                                    TextButton(onClick = onCancelWardenRemoval) {
                                        Text(stringResource(R.string.settings_device_owner_remove_cancel_request))
                                    }
                                }
                            }
                            Text(
                                stringResource(R.string.settings_device_owner_remove_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            WardenSetupGuide(onRefreshDeviceOwner = onRefreshDeviceOwner)
                        }
                    }
                }
                if (showRemoveWardenDialog) {
                    AlertDialog(
                        onDismissRequest = { showRemoveWardenDialog = false },
                        title = { Text(stringResource(R.string.settings_device_owner_remove_confirm_title)) },
                        text = { Text(stringResource(R.string.settings_device_owner_remove_confirm_message)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showRemoveWardenDialog = false
                                onRemoveDeviceOwner()
                            }) {
                                Text(stringResource(R.string.settings_device_owner_remove_confirm_yes))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRemoveWardenDialog = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
                if (showRequestRemovalDialog) {
                    AlertDialog(
                        onDismissRequest = { showRequestRemovalDialog = false },
                        title = { Text(stringResource(R.string.settings_device_owner_request_confirm_title)) },
                        text = { Text(stringResource(R.string.settings_device_owner_request_confirm_message)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showRequestRemovalDialog = false
                                onRequestWardenRemoval()
                            }) {
                                Text(stringResource(R.string.settings_device_owner_request_confirm_yes))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRequestRemovalDialog = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.PRIVACY) {
                // Privacy Card
                AppCard {
                    Column {

                        SwitchRow(
                            title = stringResource(R.string.settings_analytics),
                            description = stringResource(R.string.settings_analytics_desc),
                            checked = analyticsConsent,
                            onCheckedChange = onAnalyticsConsentChanged
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (section == SettingsSection.BACKUP) {
                // Backup Card
                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json")
                ) { uri -> uri?.let(onExportBackup) }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> uri?.let(onImportBackup) }
                val folderPickerLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree()
                ) { uri -> uri?.let(onPickAutoBackupFolder) }
                var showImportConfirm by remember { mutableStateOf(false) }
                AppCard {
                    Column {
                        Text(
                            stringResource(R.string.settings_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { exportLauncher.launch("focus-pocus-backup.json") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_backup_export))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showImportConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_backup_import))
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.settings_auto_backup_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.settings_auto_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (autoBackupState.treeUri != null) stringResource(R.string.settings_auto_backup_change_folder)
                                else stringResource(R.string.settings_auto_backup_pick_folder)
                            )
                        }
                        if (autoBackupState.treeUri != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.infinicada.focuspocus.AutoBackupCadence.entries.forEach { cadence ->
                                    androidx.compose.material3.FilterChip(
                                        selected = autoBackupState.cadence == cadence,
                                        onClick = { onAutoBackupCadenceChanged(cadence) },
                                        label = {
                                            Text(
                                                when (cadence) {
                                                    com.infinicada.focuspocus.AutoBackupCadence.OFF -> stringResource(R.string.auto_backup_off)
                                                    com.infinicada.focuspocus.AutoBackupCadence.DAILY -> stringResource(R.string.auto_backup_daily)
                                                    com.infinicada.focuspocus.AutoBackupCadence.WEEKLY -> stringResource(R.string.auto_backup_weekly)
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                            if (autoBackupState.lastBackupMillis > 0L) {
                                val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
                                val fmt = remember(locale) {
                                    java.text.SimpleDateFormat("MMM d, HH:mm", locale)
                                }
                                Text(
                                    stringResource(
                                        R.string.settings_auto_backup_last,
                                        fmt.format(java.util.Date(autoBackupState.lastBackupMillis))
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(onClick = onRunAutoBackupNow) {
                                Text(stringResource(R.string.settings_auto_backup_now))
                            }
                        }
                    }
                }
                if (showImportConfirm) {
                    AlertDialog(
                        onDismissRequest = { showImportConfirm = false },
                        title = { Text(stringResource(R.string.backup_import_confirm_title)) },
                        text = { Text(stringResource(R.string.backup_import_confirm_message)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showImportConfirm = false
                                importLauncher.launch(arrayOf("application/json", "text/plain"))
                            }) {
                                Text(stringResource(R.string.backup_import_confirm_yes))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showImportConfirm = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    }
}

/** The pages of Settings, in the order the overview lists them. */
enum class SettingsSection(val titleRes: Int, val icon: ImageVector) {
    PROTECTION(R.string.settings_protection_health, Icons.Filled.Shield),
    TIME_BANK(R.string.settings_well_title, Icons.Filled.HourglassEmpty),
    MOVEMENT(R.string.movement_title, Icons.AutoMirrored.Filled.DirectionsRun),
    LEARNING(R.string.learning_title, Icons.Filled.School),
    DEVOTIONAL(R.string.devotional_title, Icons.AutoMirrored.Filled.MenuBook),
    FOCUS(R.string.settings_focus_behavior, Icons.Filled.Timer),
    POINTS(R.string.settings_progression_title, Icons.Filled.Star),
    STRICT(R.string.settings_device_owner, Icons.Filled.Lock),
    APPEARANCE(R.string.settings_appearance, Icons.Filled.Palette),
    BACKUP(R.string.settings_backup, Icons.Filled.Backup),
    PRIVACY(R.string.settings_privacy, Icons.Filled.PrivacyTip)
}

@Composable
private fun themeName(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
        ThemeMode.SYSTEM -> R.string.settings_theme_system
    }
)

/** Shows the diagnostics report first, so nothing is shared unseen. */
@Composable
private fun DiagnosticsCard(createReport: () -> String, onShare: (String) -> Unit) {
    var report by rememberSaveable { mutableStateOf<String?>(null) }
    AppCard {
        Column {
            Text(stringResource(R.string.diagnostics_title), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                stringResource(R.string.diagnostics_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(onClick = { report = createReport() }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.diagnostics_button))
            }
        }
    }
    report?.let { text ->
        AlertDialog(
            onDismissRequest = { report = null },
            title = { Text(stringResource(R.string.diagnostics_preview_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.diagnostics_preview_note), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    report = null
                    onShare(text)
                }) { Text(stringResource(R.string.diagnostics_share)) }
            },
            dismissButton = {
                TextButton(onClick = { report = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun colorThemeName(theme: ColorTheme): String = stringResource(
    when (theme) {
        ColorTheme.SLATE -> R.string.settings_colors_slate
        ColorTheme.OLIVE -> R.string.settings_colors_olive
        ColorTheme.NAVY -> R.string.settings_colors_navy
    }
)

/** The main colours of a theme, so it can be judged before picking it. */
@Composable
private fun ThemeSwatches(theme: ColorTheme) {
    val scheme = theme.scheme(darkTheme = true)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(scheme.primaryContainer, scheme.primary, scheme.secondary, scheme.errorContainer).forEach {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(it, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
        }
    }
}

/** Every page with a line on where it stands; one without a summary is left out. */
@Composable
private fun SettingsOverview(
    summaries: Map<SettingsSection, String>,
    onOpen: (SettingsSection) -> Unit
) {
    AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
        SettingsSection.entries.forEach { page ->
            summaries[page]?.let { summary ->
                NavRow(icon = page.icon, title = stringResource(page.titleRes), subtitle = summary, onClick = { onOpen(page) })
            }
        }
    }
}

/** One protection check: a status icon and, when unhealthy, the why + a fix link. */
@Composable
private fun ProtectionHealthRow(
    healthy: Boolean,
    title: String,
    problem: String,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (healthy) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = stringResource(
                if (healthy) R.string.settings_protection_ok_desc
                else R.string.settings_protection_problem_desc
            ),
            tint = if (healthy) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.error
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!healthy) {
                Text(
                    problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (!healthy) {
            TextButton(onClick = onFix) {
                Text(stringResource(R.string.settings_protection_fix))
            }
        }
    }
}

/**
 * Step-by-step provisioning guide shown while FocusPocus is not yet device owner:
 * numbered instructions, tap-to-copy adb commands, a status re-check button, and
 * troubleshooting for the "already some accounts on the device" error.
 */
@Composable
private fun WardenSetupGuide(onRefreshDeviceOwner: () -> Unit) {
    Text(
        stringResource(R.string.settings_device_owner_inactive_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(8.dp))
    SetupStep(1, stringResource(R.string.settings_device_owner_step1))
    SetupStep(2, stringResource(R.string.settings_device_owner_step2))
    SetupStep(3, stringResource(R.string.settings_device_owner_step3))
    AdbCommandRow(DeviceOwnerManager.SET_DEVICE_OWNER_COMMAND)
    Spacer(modifier = Modifier.height(8.dp))

    var checkedStatus by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = {
            checkedStatus = true
            onRefreshDeviceOwner()
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.settings_device_owner_check_status))
    }
    // Only visible while still not device owner: on success the whole card
    // switches to the active state instead.
    if (checkedStatus) {
        Text(
            stringResource(R.string.settings_device_owner_not_detected),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }

    Spacer(modifier = Modifier.height(8.dp))
    var showTroubleshooting by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showTroubleshooting = !showTroubleshooting },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.settings_device_owner_troubleshoot_title),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (showTroubleshooting) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
    if (showTroubleshooting) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            stringResource(R.string.settings_device_owner_troubleshoot_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AdbCommandRow(DeviceOwnerManager.LIST_ACCOUNTS_COMMAND)
        Text(
            stringResource(R.string.settings_device_owner_troubleshoot_fix),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            "$number.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 6.dp)
        )
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The Mana Well's terms. The controls show the terms being steered towards
 * (a queued loosening, if there is one); the line under them says what is
 * actually in force until it lands. Sliders commit on release, so dragging
 * one doesn't queue — and re-date — a change for every step it passes.
 */
@Composable
private fun WellSettingsCard(
    state: WellSettingsState,
    gateState: com.infinicada.focuspocus.limit.WellGateState,
    onRequest: (WellSettings) -> Unit,
    onCancelRevision: () -> Unit,
    onRefillGateChanged: (Boolean, Int, Int, Boolean, Int) -> Unit,
    onCancelGateRevision: () -> Unit
) {
    val target = state.target
    // The controls show where the user is steering; a loosening may still be queued.
    val refillGate = gateState.target
    AppCard {
        Column {
            Text(
                stringResource(R.string.settings_well_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            run {
                Spacer(modifier = Modifier.height(16.dp))
                var capacity by remember(target.capacityMinutes) {
                    mutableFloatStateOf(target.capacityMinutes.toFloat())
                }
                Text(stringResource(R.string.settings_well_capacity, capacity.roundToInt()))
                Slider(
                    value = capacity,
                    onValueChange = { capacity = (it / 5).roundToInt() * 5f },
                    onValueChangeFinished = {
                        onRequest(target.copy(capacityMinutes = capacity.roundToInt()))
                    },
                    valueRange = WellMath.MIN_CAPACITY_MINUTES.toFloat()..WellMath.MAX_CAPACITY_MINUTES.toFloat(),
                    steps = (WellMath.MAX_CAPACITY_MINUTES - WellMath.MIN_CAPACITY_MINUTES) / 5 - 1,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                SwitchRow(
                    title = stringResource(R.string.settings_well_refill_toggle),
                    description = stringResource(R.string.settings_well_refill_toggle_desc),
                    checked = target.refillIntervalMinutes > 0,
                    onCheckedChange = { on ->
                        onRequest(
                            target.copy(
                                refillIntervalMinutes = when {
                                    !on -> 0
                                    // Back on: resume the rate in force, if there is one.
                                    state.enforced.refillIntervalMinutes > 0 ->
                                        state.enforced.refillIntervalMinutes
                                    else -> WellMath.DEFAULT_REFILL_INTERVAL_MINUTES
                                }
                            )
                        )
                    }
                )

                if (target.refillIntervalMinutes > 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    var interval by remember(target.refillIntervalMinutes) {
                        mutableFloatStateOf(target.refillIntervalMinutes.toFloat())
                    }
                    Text(stringResource(R.string.settings_well_refill, interval.roundToInt()))
                    Slider(
                        value = interval,
                        onValueChange = { interval = (it / 5).roundToInt() * 5f },
                        onValueChangeFinished = {
                            onRequest(target.copy(refillIntervalMinutes = interval.roundToInt()))
                        },
                        valueRange = WellMath.MIN_REFILL_INTERVAL_MINUTES.toFloat()..
                            WellMath.MAX_REFILL_INTERVAL_MINUTES.toFloat(),
                        steps = (WellMath.MAX_REFILL_INTERVAL_MINUTES -
                            WellMath.MIN_REFILL_INTERVAL_MINUTES) / 5 - 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        stringResource(
                            R.string.settings_well_refill_per_day,
                            24 * 60 / interval.roundToInt().coerceAtLeast(1)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Quiet Well hours ("No Morning Windfall")
                    Spacer(modifier = Modifier.height(16.dp))
                    SwitchRow(
                        title = stringResource(R.string.settings_well_quiet_hours),
                        description = stringResource(
                                    R.string.settings_well_quiet_hours_desc,
                                    formatHourMinute(refillGate.quietStartMinute),
                                    formatHourMinute(refillGate.quietEndMinute)
                                ),
                        checked = refillGate.quietHoursEnabled,
                        onCheckedChange = { on ->
                            onRefillGateChanged(
                                on,
                                refillGate.quietStartMinute,
                                refillGate.quietEndMinute,
                                refillGate.morningFocusRequired,
                                refillGate.morningFocusMinutes
                            )
                        }
                    )
                    if (refillGate.quietHoursEnabled) {
                        var startHour by remember(refillGate.quietStartMinute) {
                            mutableFloatStateOf((refillGate.quietStartMinute / 60).toFloat())
                        }
                        var endHour by remember(refillGate.quietEndMinute) {
                            mutableFloatStateOf((refillGate.quietEndMinute / 60).toFloat())
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.settings_well_quiet_start, formatHourMinute(startHour.roundToInt() * 60)),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = startHour,
                            onValueChange = { startHour = it.roundToInt().toFloat() },
                            onValueChangeFinished = {
                                onRefillGateChanged(
                                    true,
                                    startHour.roundToInt() * 60,
                                    refillGate.quietEndMinute,
                                    refillGate.morningFocusRequired,
                                    refillGate.morningFocusMinutes
                                )
                            },
                            valueRange = 18f..23f,
                            steps = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            stringResource(R.string.settings_well_quiet_end, formatHourMinute(endHour.roundToInt() * 60)),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = endHour,
                            onValueChange = { endHour = it.roundToInt().toFloat() },
                            onValueChangeFinished = {
                                onRefillGateChanged(
                                    true,
                                    refillGate.quietStartMinute,
                                    endHour.roundToInt() * 60,
                                    refillGate.morningFocusRequired,
                                    refillGate.morningFocusMinutes
                                )
                            },
                            valueRange = 5f..11f,
                            steps = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Morning focus unlock toggle
                    Spacer(modifier = Modifier.height(12.dp))
                    SwitchRow(
                        title = stringResource(R.string.settings_well_morning_focus),
                        description = stringResource(R.string.settings_well_morning_focus_desc, refillGate.morningFocusMinutes),
                        checked = refillGate.morningFocusRequired,
                        onCheckedChange = { on ->
                            onRefillGateChanged(
                                refillGate.quietHoursEnabled,
                                refillGate.quietStartMinute,
                                refillGate.quietEndMinute,
                                on,
                                refillGate.morningFocusMinutes
                            )
                        }
                    )
                    if (refillGate.morningFocusRequired) {
                        var reqMin by remember(refillGate.morningFocusMinutes) {
                            mutableFloatStateOf(refillGate.morningFocusMinutes.toFloat())
                        }
                        Text(
                            stringResource(R.string.settings_well_morning_focus_minutes, reqMin.roundToInt()),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = reqMin,
                            onValueChange = { reqMin = (it / 5).roundToInt() * 5f },
                            onValueChangeFinished = {
                                onRefillGateChanged(
                                    refillGate.quietHoursEnabled,
                                    refillGate.quietStartMinute,
                                    refillGate.quietEndMinute,
                                    true,
                                    reqMin.roundToInt()
                                )
                            },
                            valueRange = 5f..30f,
                            steps = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // A queued movement goal is shown on that goal's own card.
                val gatePending = gateState.pending?.takeIf { pending ->
                    pending.gate.copy(movement = gateState.enforced.movement) != gateState.enforced
                }
                if (gatePending != null) {
                    var gateNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(gatePending.appliesAtMillis) {
                        while (true) {
                            gateNow = System.currentTimeMillis()
                            delay(30_000L)
                        }
                    }
                    val gateWait = formatDuration(
                        GuardStatus.minutesUntil(gatePending.appliesAtMillis, gateNow).coerceAtLeast(1)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.settings_well_gate_pending_change, gateWait),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    TextButton(onClick = onCancelGateRevision) {
                        Text(stringResource(R.string.settings_well_gate_keep))
                    }
                }

                val pending = state.pending
                if (pending != null) {
                    // Same 30-second tick as the Warden removal countdown.
                    var wellNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(pending.appliesAtMillis) {
                        while (true) {
                            wellNow = System.currentTimeMillis()
                            delay(30_000L)
                        }
                    }
                    val wait = formatDuration(
                        GuardStatus.minutesUntil(pending.appliesAtMillis, wellNow).coerceAtLeast(1)
                    )
                    val enforced = state.enforced
                    val enforcedTerms = if (enforced.refillIntervalMinutes > 0) {
                        stringResource(
                            R.string.settings_well_terms,
                            enforced.capacityMinutes, enforced.refillIntervalMinutes
                        )
                    } else {
                        stringResource(R.string.settings_well_terms_no_refill, enforced.capacityMinutes)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.settings_well_pending_change, wait, enforcedTerms),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    TextButton(onClick = onCancelRevision) {
                        Text(stringResource(R.string.pact_revision_keep))
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.settings_well_cooling_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatHourMinute(minuteOfDay: Int): String =
    String.format(java.util.Locale.ROOT, "%02d:%02d", (minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59))

@Composable
private fun AdbCommandRow(command: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                command,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
        IconButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("adb command", command))
            // Android 13+ shows its own clipboard confirmation overlay.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, R.string.settings_device_owner_copied, Toast.LENGTH_SHORT).show()
            }
        }) {
            Icon(
                Icons.Filled.ContentCopy,
                contentDescription = stringResource(R.string.settings_device_owner_copy_command),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
