package com.infinicada.focuspocus.ui.routes

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.infinicada.focuspocus.movement.SyncReason
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.ui.screens.MovementScreen
import com.infinicada.focuspocus.viewmodel.SettingsViewModel
import kotlinx.coroutines.delay

@Composable
fun MovementRoute(
    settingsVM: SettingsViewModel,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestNotifications: () -> Unit = {}
) {
    val gate by settingsVM.wellRefillGate.collectAsStateWithLifecycle()
    val status by settingsVM.movementStatus.collectAsStateWithLifecycle()
    val checking by settingsVM.movementChecking.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // A check that just ended has a newer time than the last tick.
    LaunchedEffect(status) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    // Left open, the page keeps itself current.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                settingsVM.checkMovement(SyncReason.VIEWED)
                delay(SyncReason.VIEWED.minGapMillis + 1_000L)
            }
        }
    }
    BackHandler(onBack = onNavigateBack)

    MovementScreen(
        goal = gate.enforced.movement,
        status = status,
        checking = checking,
        nowMillis = now,
        onCheckNow = { settingsVM.checkMovement(SyncReason.ASKED) },
        onOpenSettings = onOpenSettings,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        reminder = { GoalReminder(settingsVM, GoalPage.MOVEMENT, onRequestNotifications) }
    )
}
