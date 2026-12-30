package com.infinicada.focuspocus.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.navigation.AppDestinations
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.navigation.SpellbookRoute
import com.infinicada.focuspocus.navigation.WellRoute
import com.infinicada.focuspocus.ui.components.AppBackground
import com.infinicada.focuspocus.ui.components.ManaChip
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.routes.DevotionalRoute
import com.infinicada.focuspocus.ui.routes.FocusTabRoute
import com.infinicada.focuspocus.ui.routes.GoalsTabRoute
import com.infinicada.focuspocus.ui.routes.InsightsTabRoute
import com.infinicada.focuspocus.ui.routes.LearningRoute
import com.infinicada.focuspocus.ui.routes.ManaRoute
import com.infinicada.focuspocus.ui.routes.MovementRoute
import com.infinicada.focuspocus.ui.routes.SessionSummaryDialog
import com.infinicada.focuspocus.ui.routes.SettingsRoute
import com.infinicada.focuspocus.ui.routes.SpellbookTabRoute
import com.infinicada.focuspocus.ui.routes.WeeklyReviewRoute
import com.infinicada.focuspocus.ui.routes.WellTabRoute
import com.infinicada.focuspocus.ui.screens.OnboardingScreen
import com.infinicada.focuspocus.ui.screens.SettingsSection
import com.infinicada.focuspocus.viewmodel.InsightsViewModel
import com.infinicada.focuspocus.viewmodel.ProgressionViewModel
import com.infinicada.focuspocus.viewmodel.SessionViewModel
import com.infinicada.focuspocus.viewmodel.SettingsViewModel
import com.infinicada.focuspocus.viewmodel.SpellbookViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPocusApp(
    isServiceEnabled: Boolean,
    lastScannedTagId: String?,
    modifier: Modifier = Modifier,
    onRequestNotificationPermission: () -> Unit = {},
    /** The page a reminder or the widget was tapped for. */
    startPage: GoalPage? = null
) {
    val sessionVM: SessionViewModel = viewModel()
    val spellbookVM: SpellbookViewModel = viewModel()
    val settingsVM: SettingsViewModel = viewModel()
    val insightsVM: InsightsViewModel = viewModel()
    val progressionVM: ProgressionViewModel = viewModel()

    val context = LocalContext.current

    // Minimal top-level state needed for gating, navigation, and cross-VM refreshes
    val sessionState by sessionVM.sessionState.collectAsStateWithLifecycle()
    val showSessionSummary by sessionVM.showSessionSummary.collectAsStateWithLifecycle()
    val sessionSummaryDuration by sessionVM.sessionSummaryDuration.collectAsStateWithLifecycle()
    val sessionSummaryBreaks by sessionVM.sessionSummaryBreaks.collectAsStateWithLifecycle()
    val sessionSummaryBlocker by sessionVM.sessionSummaryBlocker.collectAsStateWithLifecycle()
    val sessionSummaryMana by sessionVM.sessionSummaryMana.collectAsStateWithLifecycle()
    val sessionSummaryTrials by sessionVM.sessionSummaryTrials.collectAsStateWithLifecycle()

    val onboardingCompleted by settingsVM.onboardingCompleted.collectAsStateWithLifecycle()
    val analyticsConsent by settingsVM.analyticsConsent.collectAsStateWithLifecycle()
    val showAnalyticsConsentDialog by settingsVM.showAnalyticsConsentDialog.collectAsStateWithLifecycle()
    val showProgressionIntroDialog by settingsVM.showProgressionIntroDialog.collectAsStateWithLifecycle()
    val showPactsHomeIntroDialog by settingsVM.showPactsHomeIntroDialog.collectAsStateWithLifecycle()

    val spellbookRoute by spellbookVM.spellbookRoute.collectAsStateWithLifecycle()
    val wellRoute by spellbookVM.wellRoute.collectAsStateWithLifecycle()
    val dataVersion by spellbookVM.dataVersion.collectAsStateWithLifecycle()

    // Pause display countdown tickers while backgrounded; advance & re-sync on resume.
    LifecycleStartEffect(Unit) {
        sessionVM.onUiStarted()
        onStopOrDispose { sessionVM.onUiStopped() }
    }
    LifecycleResumeEffect(Unit) {
        sessionVM.syncFromPrefs()
        insightsVM.refresh()
        progressionVM.refresh()
        onPauseOrDispose { }
    }

    // Refresh insights & progression whenever session state transitions or spellbook data changes.
    LaunchedEffect(sessionState) {
        insightsVM.refresh()
        progressionVM.refresh()
    }
    LaunchedEffect(dataVersion) {
        if (dataVersion != 0) {
            sessionVM.syncFromPrefs()
            insightsVM.refresh()
            progressionVM.refresh()
        }
    }
    LaunchedEffect(showSessionSummary) {
        if (showSessionSummary) {
            progressionVM.refresh()
            insightsVM.refresh()
        }
    }

    // Onboarding screen
    if (!onboardingCompleted) {
        val talismans by spellbookVM.talismans.collectAsStateWithLifecycle()
        val installedApps by spellbookVM.installedApps.collectAsStateWithLifecycle()
        OnboardingScreen(
            talismans = talismans,
            installedApps = installedApps,
            isServiceEnabled = isServiceEnabled,
            analyticsConsent = analyticsConsent,
            onAnalyticsConsentChanged = { settingsVM.applyAnalyticsConsent(it) },
            onCreateFirstPacts = { packages -> spellbookVM.createDefaultPacts(packages) },
            onSaveTag = { name ->
                lastScannedTagId?.let { spellbookVM.saveTalisman(it, name) }
            },
            onComplete = {
                settingsVM.completeOnboarding()
                onRequestNotificationPermission()
            }
        )
        return
    }

    // One-time dialogs (queued so only one shows at a time)
    if (showAnalyticsConsentDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.consent_dialog_title)) },
            text = { Text(stringResource(R.string.consent_dialog_message)) },
            confirmButton = {
                Button(onClick = { settingsVM.dismissAnalyticsConsentDialog(accepted = true) }) {
                    Text(stringResource(R.string.consent_dialog_accept))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { settingsVM.dismissAnalyticsConsentDialog(accepted = false) }) {
                    Text(stringResource(R.string.consent_dialog_decline))
                }
            }
        )
    }

    if (showProgressionIntroDialog && !showAnalyticsConsentDialog) {
        AlertDialog(
            onDismissRequest = { settingsVM.dismissProgressionIntroDialog() },
            title = { Text(stringResource(R.string.progression_intro_title)) },
            text = { Text(stringResource(R.string.progression_intro_message)) },
            confirmButton = {
                Button(onClick = { settingsVM.dismissProgressionIntroDialog() }) {
                    Text(stringResource(R.string.progression_intro_ok))
                }
            }
        )
    }

    if (showPactsHomeIntroDialog && !showAnalyticsConsentDialog && !showProgressionIntroDialog) {
        AlertDialog(
            onDismissRequest = { settingsVM.dismissPactsHomeIntroDialog() },
            title = { Text(stringResource(R.string.pacts_home_intro_title)) },
            text = { Text(stringResource(R.string.pacts_home_intro_message)) },
            confirmButton = {
                Button(onClick = { settingsVM.dismissPactsHomeIntroDialog() }) {
                    Text(stringResource(R.string.pacts_home_intro_ok))
                }
            }
        )
    }

    // Accessibility prominent disclosure + consent (Play policy)
    var accessibilityDialogDismissed by rememberSaveable { mutableStateOf(false) }
    if (!isServiceEnabled && !accessibilityDialogDismissed) {
        AlertDialog(
            onDismissRequest = { accessibilityDialogDismissed = true },
            title = { Text(stringResource(R.string.main_accessibility_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.main_accessibility_desc))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.accessibility_disclosure_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) {
                    Text(stringResource(R.string.accessibility_disclosure_agree))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { accessibilityDialogDismissed = true }) {
                    Text(stringResource(R.string.accessibility_disclosure_later))
                }
            }
        )
    }

    var currentDestination by rememberSaveable { mutableStateOf(if (startPage == null) AppDestinations.HOME else AppDestinations.GOALS) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showMana by rememberSaveable { mutableStateOf(false) }
    var goalPage by rememberSaveable { mutableStateOf(startPage) }
    // Settings was opened from a goal's page, at that goal.
    var settingsStart by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    if (showSettings) {
        SettingsRoute(
            settingsVM = settingsVM,
            sessionVM = sessionVM,
            spellbookVM = spellbookVM,
            progressionVM = progressionVM,
            onNavigateBack = {
                showSettings = false
                settingsStart = null
            },
            startAt = settingsStart,
            modifier = modifier
        )
        return
    }

    val openSettingsAt = { section: SettingsSection ->
        settingsStart = section
        showSettings = true
    }
    goalPage?.let { page ->
        val openSettings = { page.settings()?.let(openSettingsAt) ?: Unit }
        val close = { goalPage = null }
        when (page) {
            GoalPage.MOVEMENT ->
                MovementRoute(settingsVM, openSettings, close, modifier, onRequestNotificationPermission)
            GoalPage.LEARNING ->
                LearningRoute(settingsVM, spellbookVM, openSettings, close, modifier, onRequestNotificationPermission)
            GoalPage.DEVOTIONAL ->
                DevotionalRoute(settingsVM, close, modifier, onRequestNotificationPermission)
            GoalPage.REVIEW -> WeeklyReviewRoute(
                settingsVM, insightsVM, spellbookVM, close, modifier, onRequestNotificationPermission
            )
        }
        return
    }

    if (showMana) {
        ManaRoute(
            sessionVM = sessionVM,
            spellbookVM = spellbookVM,
            progressionVM = progressionVM,
            onOpenProductiveApps = {
                showMana = false
                currentDestination = AppDestinations.FOCUS
                spellbookVM.navigateTo(SpellbookRoute.ProductiveApps)
            },
            onNavigateBack = { showMana = false },
            modifier = modifier
        )
        return
    }

    // The page open inside a tab, if any: its title and way back sit in the
    // one top bar.
    val subPage: Int? = when (currentDestination) {
        AppDestinations.FOCUS -> spellbookRoute.titleRes()
        AppDestinations.HOME -> if (wellRoute is WellRoute.Overview) null else R.string.well_apps_title
        else -> null
    }
    val goBack: () -> Unit = {
        if (currentDestination == AppDestinations.HOME) spellbookVM.handleWellBack()
        else spellbookVM.handleBack()
    }
    BackHandler(enabled = subPage != null, onBack = goBack)
    val progressionEnabled by settingsVM.progressionEnabled.collectAsStateWithLifecycle()
    val manaBalance by progressionVM.balance.collectAsStateWithLifecycle()

    val focusState = rememberSaveableStateHolder()

    Box(modifier = modifier.fillMaxSize()) {
        AppBackground()
        NavigationSuiteScaffold(
            containerColor = Color.Transparent,
            navigationSuiteItems = {
                AppDestinations.entries.forEach {
                    item(
                        icon = { Icon(it.icon, contentDescription = stringResource(it.labelRes)) },
                        label = {
                            Text(
                                stringResource(it.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = it == currentDestination,
                        onClick = {
                            currentDestination = it
                            if (it == AppDestinations.FOCUS) {
                                spellbookVM.navigateTo(SpellbookRoute.Overview)
                            }
                            if (it == AppDestinations.HOME) {
                                spellbookVM.navigateToWell(WellRoute.Overview)
                            }
                        }
                    )
                }
            }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(subPage ?: currentDestination.labelRes),
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            if (subPage != null) {
                                IconButton(onClick = goBack) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.nav_back)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        ),
                        actions = {
                            if (progressionEnabled && subPage == null) {
                                ManaChip(balance = manaBalance, onClick = { showMana = true })
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.main_settings_content_desc)
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                val contentModifier = Modifier.padding(innerPadding)
                when (currentDestination) {
                    AppDestinations.HOME -> WellTabRoute(
                        sessionVM = sessionVM,
                        spellbookVM = spellbookVM,
                        settingsVM = settingsVM,
                        progressionVM = progressionVM,
                        onOpenFocus = { currentDestination = AppDestinations.FOCUS },
                        onOpenGoals = { currentDestination = AppDestinations.GOALS },
                        onOpenDevotional = { goalPage = GoalPage.DEVOTIONAL },
                        modifier = contentModifier
                    )

                    AppDestinations.FOCUS -> if (spellbookRoute is SpellbookRoute.Overview) {
                        // Coming back from a page finds the tab where it was.
                        focusState.SaveableStateProvider("focus") {
                            FocusTabRoute(
                                sessionVM = sessionVM,
                                spellbookVM = spellbookVM,
                                settingsVM = settingsVM,
                                progressionVM = progressionVM,
                                modifier = contentModifier
                            )
                        }
                    } else {
                        SpellbookTabRoute(
                            sessionVM = sessionVM,
                            spellbookVM = spellbookVM,
                            progressionVM = progressionVM,
                            lastScannedTagId = lastScannedTagId,
                            modifier = contentModifier
                        )
                    }

                    AppDestinations.GOALS -> GoalsTabRoute(
                        settingsVM = settingsVM,
                        spellbookVM = spellbookVM,
                        onOpen = { goalPage = it },
                        onSetUp = { it.settings()?.let(openSettingsAt) },
                        modifier = contentModifier
                    )

                    AppDestinations.INSIGHTS -> InsightsTabRoute(
                        insightsVM = insightsVM,
                        spellbookVM = spellbookVM,
                        settingsVM = settingsVM,
                        progressionVM = progressionVM,
                        onOpenMana = { showMana = true },
                        modifier = contentModifier
                    )
                }
            }
        }
    }

    if (showSessionSummary) {
        SessionSummaryDialog(
            durationMinutes = sessionSummaryDuration,
            breaksUsed = sessionSummaryBreaks,
            blockerName = sessionSummaryBlocker,
            manaEarned = sessionSummaryMana,
            completedTrials = sessionSummaryTrials,
            onDismiss = { sessionVM.dismissSessionSummary() }
        )
    }
}

private fun SpellbookRoute.titleRes(): Int? = when (this) {
    is SpellbookRoute.Overview -> null
    is SpellbookRoute.EnchantmentsList -> R.string.spellbook_enchantments
    is SpellbookRoute.CreateEnchantment -> R.string.spells_create_title
    is SpellbookRoute.EditEnchantment -> R.string.spells_edit_title
    is SpellbookRoute.RitualsList -> R.string.spellbook_rituals
    is SpellbookRoute.CreateRitual -> R.string.rituals_concoct
    is SpellbookRoute.EditRitual -> R.string.rituals_refine
    is SpellbookRoute.Talismans -> R.string.spellbook_talismans
    is SpellbookRoute.ProductiveApps -> R.string.productive_title
}

private fun GoalPage.settings(): SettingsSection? = when (this) {
    GoalPage.MOVEMENT -> SettingsSection.MOVEMENT
    GoalPage.LEARNING -> SettingsSection.LEARNING
    GoalPage.DEVOTIONAL -> SettingsSection.DEVOTIONAL
    GoalPage.REVIEW -> null
}
