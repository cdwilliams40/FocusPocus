package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.DevotionalStatus
import com.infinicada.focuspocus.LearningStatus
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.model.AppInfo
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.SectionHeader

/** The daily goals, each with a page of its own. */
enum class GoalPage { MOVEMENT, LEARNING, DEVOTIONAL }

/** One goal that applies today, for the summary on the home tab. */
data class GoalToday(val titleRes: Int, val done: Boolean)

/** The goals in use that apply today; a rest day leaves only the devotional. */
fun goalsToday(
    movementGoal: MovementGoal,
    movement: MovementStatus,
    learning: LearningStatus,
    devotional: DevotionalStatus
): List<GoalToday> = buildList {
    if (movementGoal.enabled && !(movement.restDayToday && !movement.goalMetToday)) {
        add(GoalToday(R.string.movement_page_title, movement.goalMetToday))
    }
    if (learning.goal.enabled && !(learning.restDayToday && !learning.metToday)) {
        add(GoalToday(R.string.learning_page_title, learning.metToday))
    }
    if (devotional.enabled) add(GoalToday(R.string.devotional_page_title, devotional.today != null))
}

/** The Goals tab: a card for each goal in use, then the ones still to set up. */
@Composable
fun GoalsScreen(
    /** False in builds without the Garmin feature. */
    movementAvailable: Boolean,
    movementGoal: MovementGoal,
    movement: MovementStatus,
    learning: LearningStatus,
    devotional: DevotionalStatus,
    installedApps: List<AppInfo>,
    usageAccessGranted: Boolean,
    nowMillis: Long,
    onOpen: (GoalPage) -> Unit,
    onSetUp: (GoalPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val movementInUse = movementAvailable && (movementGoal.enabled || movement.connected)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (movementInUse) {
            item(key = "movement") {
                AppCard(onClick = { onOpen(GoalPage.MOVEMENT) }) {
                    MovementHomeCard(movementGoal, movement, nowMillis)
                }
            }
        }
        if (learning.goal.enabled) {
            item(key = "learning") {
                AppCard(onClick = { onOpen(GoalPage.LEARNING) }) {
                    LearningHomeCard(learning, installedApps, usageAccessGranted)
                }
            }
        }
        if (devotional.enabled) {
            item(key = "devotional") {
                AppCard(onClick = { onOpen(GoalPage.DEVOTIONAL) }) { DevotionalHomeCard(devotional) }
            }
        }
        val missingMovement = movementAvailable && !movementInUse
        if (missingMovement || !learning.goal.enabled || !devotional.enabled) {
            item(key = "add") {
                SectionHeader(stringResource(R.string.goals_add))
                Spacer(modifier = Modifier.height(8.dp))
                AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    if (missingMovement) {
                        NavRow(
                            icon = Icons.AutoMirrored.Filled.DirectionsRun,
                            title = stringResource(R.string.movement_page_title),
                            subtitle = stringResource(R.string.goals_add_movement),
                            onClick = { onSetUp(GoalPage.MOVEMENT) }
                        )
                    }
                    if (!learning.goal.enabled) {
                        NavRow(
                            icon = Icons.Filled.School,
                            title = stringResource(R.string.learning_page_title),
                            subtitle = stringResource(R.string.goals_add_learning),
                            onClick = { onSetUp(GoalPage.LEARNING) }
                        )
                    }
                    if (!devotional.enabled) {
                        NavRow(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = stringResource(R.string.devotional_page_title),
                            subtitle = stringResource(R.string.goals_add_devotional),
                            onClick = { onSetUp(GoalPage.DEVOTIONAL) }
                        )
                    }
                }
            }
        }
    }
}
