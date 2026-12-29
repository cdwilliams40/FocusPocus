package com.infinicada.focuspocus.ui.routes

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.infinicada.focuspocus.movement.SyncReason
import com.infinicada.focuspocus.ui.screens.MovementScreen
import com.infinicada.focuspocus.viewmodel.SettingsViewModel
import kotlinx.coroutines.delay

@Composable
fun MovementRoute(
    settingsVM: SettingsViewModel,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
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
    LifecycleResumeEffect(Unit) {
        settingsVM.checkMovement(SyncReason.VIEWED)
        onPauseOrDispose { }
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
        modifier = modifier
    )
}
