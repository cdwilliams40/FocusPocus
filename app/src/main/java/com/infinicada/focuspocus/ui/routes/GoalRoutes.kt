package com.infinicada.focuspocus.ui.routes

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.infinicada.focuspocus.BuildConfig
import com.infinicada.focuspocus.GoalReminders
import com.infinicada.focuspocus.UsageStatsHelper
import com.infinicada.focuspocus.insights.InsightsRange
import com.infinicada.focuspocus.insights.InsightsReport
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.ui.components.ReminderCard
import com.infinicada.focuspocus.ui.screens.DevotionalScreen
import com.infinicada.focuspocus.ui.screens.GoalsScreen
import com.infinicada.focuspocus.ui.screens.LearningScreen
import com.infinicada.focuspocus.ui.screens.WeeklyReviewScreen
import com.infinicada.focuspocus.viewmodel.InsightsViewModel
import com.infinicada.focuspocus.viewmodel.SettingsViewModel
import com.infinicada.focuspocus.viewmodel.SpellbookViewModel
import kotlinx.coroutines.delay

/** Keeps the goals' figures current while a screen shows them. */
@Composable
private fun GoalsRefresh(settingsVM: SettingsViewModel, onTick: () -> Unit = {}) {
    val tick by rememberUpdatedState(onTick)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                tick()
                settingsVM.refreshGoals()
                delay(60_000L)
            }
        }
    }
}

@Composable
fun GoalsTabRoute(
    settingsVM: SettingsViewModel,
    spellbookVM: SpellbookViewModel,
    onOpen: (GoalPage) -> Unit,
    onSetUp: (GoalPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gate by settingsVM.wellRefillGate.collectAsStateWithLifecycle()
    val movement by settingsVM.movementStatus.collectAsStateWithLifecycle()
    val learning by settingsVM.learningStatus.collectAsStateWithLifecycle()
    val devotional by settingsVM.devotionalStatus.collectAsStateWithLifecycle()
    val review by settingsVM.reviewStatus.collectAsStateWithLifecycle()
    val installedApps by spellbookVM.installedApps.collectAsStateWithLifecycle()
    var usageGranted by remember { mutableStateOf(UsageStatsHelper.hasUsageStatsPermission(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    GoalsRefresh(settingsVM) { usageGranted = UsageStatsHelper.hasUsageStatsPermission(context) }
    // A check that just ended has a newer time than the last tick.
    LaunchedEffect(movement) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    GoalsScreen(
        movementAvailable = BuildConfig.GARMIN_GOAL,
        movementGoal = gate.enforced.movement,
        movement = movement,
        learning = learning,
        devotional = devotional,
        review = review,
        installedApps = installedApps,
        usageAccessGranted = usageGranted,
        nowMillis = now,
        onOpen = onOpen,
        onSetUp = onSetUp,
        modifier = modifier
    )
}

@Composable
fun LearningRoute(
    settingsVM: SettingsViewModel,
    spellbookVM: SpellbookViewModel,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestNotifications: () -> Unit = {}
) {
    val context = LocalContext.current
    val status by settingsVM.learningStatus.collectAsStateWithLifecycle()
    val installedApps by spellbookVM.installedApps.collectAsStateWithLifecycle()
    var usageGranted by remember { mutableStateOf(UsageStatsHelper.hasUsageStatsPermission(context)) }
    GoalsRefresh(settingsVM) { usageGranted = UsageStatsHelper.hasUsageStatsPermission(context) }
    BackHandler(onBack = onNavigateBack)

    LearningScreen(
        status = status,
        installedApps = installedApps,
        usageAccessGranted = usageGranted,
        onGrantUsageAccess = { UsageStatsHelper.openUsageAccessSettings(context) },
        onOpenApp = { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                runCatching { context.startActivity(intent) }
            }
        },
        onOpenSettings = onOpenSettings,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        reminder = { GoalReminder(settingsVM, GoalPage.LEARNING, onRequestNotifications) }
    )
}

@Composable
fun DevotionalRoute(
    settingsVM: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestNotifications: () -> Unit = {}
) {
    val status by settingsVM.devotionalStatus.collectAsStateWithLifecycle()
    GoalsRefresh(settingsVM)
    BackHandler(onBack = onNavigateBack)

    DevotionalScreen(
        status = status,
        onSave = settingsVM::saveDevotional,
        onDelete = settingsVM::deleteDevotional,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        onBeforeAppsChanged = settingsVM::setDevotionalFirst,
        reminder = { extra -> GoalReminder(settingsVM, GoalPage.DEVOTIONAL, onRequestNotifications, extra) }
    )
}

@Composable
fun WeeklyReviewRoute(
    settingsVM: SettingsViewModel,
    insightsVM: InsightsViewModel,
    spellbookVM: SpellbookViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestNotifications: () -> Unit = {}
) {
    val status by settingsVM.reviewStatus.collectAsStateWithLifecycle()
    val gate by settingsVM.wellRefillGate.collectAsStateWithLifecycle()
    val movement by settingsVM.movementStatus.collectAsStateWithLifecycle()
    val learning by settingsVM.learningStatus.collectAsStateWithLifecycle()
    val devotional by settingsVM.devotionalStatus.collectAsStateWithLifecycle()
    val wellDays by insightsVM.wellDays.collectAsStateWithLifecycle()
    val sessions by insightsVM.focusSessions.collectAsStateWithLifecycle()
    val installedApps by spellbookVM.installedApps.collectAsStateWithLifecycle()
    GoalsRefresh(settingsVM) { insightsVM.refresh() }
    BackHandler(onBack = onNavigateBack)

    val report = remember(status.sundayKey, wellDays, sessions) {
        InsightsReport.build(
            days = InsightsReport.daysFor(InsightsRange.WEEK, status.sundayKey),
            wellDays = wellDays,
            manaDays = emptyMap(),
            openStats = emptyMap(),
            sessions = sessions,
            blockEvents = emptyList(),
            ledger = emptyList()
        )
    }
    WeeklyReviewScreen(
        status = status,
        movementGoal = gate.enforced.movement.takeIf { BuildConfig.GARMIN_GOAL && it.enabled },
        movement = movement,
        learning = learning,
        devotional = devotional,
        well = report.well,
        focusMinutes = report.focus.totalMinutes,
        appNames = remember(installedApps) { installedApps.associate { it.packageName to it.name } },
        onSave = settingsVM::saveWeeklyPlan,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        reminder = { GoalReminder(settingsVM, GoalPage.REVIEW, onRequestNotifications) }
    )
}

/** The reminder card of a goal's page, wired up. */
@Composable
internal fun GoalReminder(
    settingsVM: SettingsViewModel,
    page: GoalPage,
    onRequestNotifications: () -> Unit,
    extra: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val times by settingsVM.reminders.collectAsStateWithLifecycle()
    var canPost by remember { mutableStateOf(true) }
    LifecycleResumeEffect(times) {
        canPost = GoalReminders.canPost(context)
        onPauseOrDispose { }
    }
    ReminderCard(
        minute = times[page],
        suggestedMinute = GoalReminders.suggestedMinute(page),
        weekly = page == GoalPage.REVIEW,
        notificationsAllowed = canPost,
        onChange = { minute ->
            if (minute != null && !canPost) onRequestNotifications()
            settingsVM.setReminder(page, minute)
        },
        onOpenNotificationSettings = {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        },
        extra = extra
    )
}
