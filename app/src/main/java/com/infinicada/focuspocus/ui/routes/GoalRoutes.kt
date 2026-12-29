package com.infinicada.focuspocus.ui.routes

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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.infinicada.focuspocus.BuildConfig
import com.infinicada.focuspocus.UsageStatsHelper
import com.infinicada.focuspocus.ui.screens.DevotionalScreen
import com.infinicada.focuspocus.ui.screens.GoalPage
import com.infinicada.focuspocus.ui.screens.GoalsScreen
import com.infinicada.focuspocus.ui.screens.LearningScreen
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
    modifier: Modifier = Modifier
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
        modifier = modifier
    )
}

@Composable
fun DevotionalRoute(
    settingsVM: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status by settingsVM.devotionalStatus.collectAsStateWithLifecycle()
    GoalsRefresh(settingsVM)
    BackHandler(onBack = onNavigateBack)

    DevotionalScreen(
        status = status,
        onSave = settingsVM::saveDevotional,
        onDelete = settingsVM::deleteDevotional,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}
