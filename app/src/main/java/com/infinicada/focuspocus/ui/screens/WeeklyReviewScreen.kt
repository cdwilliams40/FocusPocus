package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.DevotionalStatus
import com.infinicada.focuspocus.LearningStatus
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.WeeklyReviewStatus
import com.infinicada.focuspocus.WeeklyReviews
import com.infinicada.focuspocus.insights.InsightsReport
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.GOAL_WEEK
import com.infinicada.focuspocus.ui.components.GoalPageScaffold
import com.infinicada.focuspocus.ui.components.GoalWeekStrip
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.metOfDays
import com.infinicada.focuspocus.ui.screens.insights.Line
import com.infinicada.focuspocus.ui.screens.insights.dayLabel
import com.infinicada.focuspocus.ui.screens.insights.minutesText
import com.infinicada.focuspocus.ui.screens.insights.periodDeltaText

private const val TOP_APPS = 3

/** How last week went, and the one question that follows from it. */
@Composable
fun WeeklyReviewScreen(
    status: WeeklyReviewStatus,
    /** Null while the goal is off. */
    movementGoal: MovementGoal?,
    movement: MovementStatus,
    learning: LearningStatus,
    devotional: DevotionalStatus,
    well: InsightsReport.Well,
    focusMinutes: Int,
    appNames: Map<String, String>,
    onSave: (sundayKey: String, plan: String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    reminder: @Composable () -> Unit = {}
) {
    val sunday = status.sundayKey
    val days = GoalDays.lastDays(sunday, GOAL_WEEK)
    val saved = status.plan.orEmpty()
    var plan by rememberSaveable(sunday) { mutableStateOf(saved) }
    val changed = plan.isNotBlank() && plan.trim() != saved
    KeepOnLeaving(sunday, plan.trim(), changed, onSave)

    GoalPageScaffold(stringResource(R.string.review_title), onNavigateBack, modifier) {
        item(key = "goals") {
            AppCard {
                Text(
                    stringResource(
                        R.string.review_week, dayLabel(days.firstOrNull() ?: sunday), dayLabel(sunday)
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                status.previousPlan?.let { Hint(stringResource(R.string.review_previous_plan, it)) }
                if (movementGoal != null) {
                    GoalWeek(GoalPage.MOVEMENT, sunday, days) { movement.dayState(it, movementGoal) }
                }
                if (learning.goal.enabled) GoalWeek(GoalPage.LEARNING, sunday, days, learning::dayState)
                if (devotional.enabled) GoalWeek(GoalPage.DEVOTIONAL, sunday, days, devotional::dayState)
                if (movementGoal == null && !learning.goal.enabled && !devotional.enabled) {
                    Hint(stringResource(R.string.review_no_goals))
                }
            }
        }
        item(key = "time") {
            AppCard {
                Text(stringResource(R.string.review_time), style = MaterialTheme.typography.titleMedium)
                well.deltaMinutes?.let { Hint(periodDeltaText(it, GOAL_WEEK)) }
                Spacer(modifier = Modifier.height(4.dp))
                Line(stringResource(R.string.insights_well_drawn), minutesText(well.totalMinutes))
                well.perApp.take(TOP_APPS).forEach { (pkg, minutes) ->
                    Line(appNames[pkg] ?: pkg, minutesText(minutes))
                }
                Line(stringResource(R.string.review_focus), minutesText(focusMinutes))
            }
        }
        item(key = "plan") {
            AppCard {
                Text(stringResource(R.string.review_question), style = MaterialTheme.typography.titleMedium)
                Hint(stringResource(R.string.review_keep_small))
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = plan,
                    onValueChange = { plan = it.take(WeeklyReviews.MAX_PLAN) },
                    placeholder = { Text(stringResource(R.string.review_example)) },
                    minLines = 2,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { onSave(sunday, plan) }, enabled = changed || (plan.isBlank() && saved.isNotEmpty())) {
                    Text(
                        stringResource(
                            if (saved.isNotEmpty() && plan.trim() == saved) R.string.devotional_saved
                            else R.string.devotional_save
                        )
                    )
                }
            }
        }
        item(key = "reminder") { reminder() }
        if (status.earlier.isNotEmpty()) {
            item(key = "earlier") { SectionHeader(stringResource(R.string.review_earlier)) }
            items(status.earlier, key = { it.first }) { (day, text) ->
                AppCard {
                    Hint(longDate(day))
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun GoalWeek(
    page: GoalPage,
    sunday: String,
    days: List<String>,
    state: (dayKey: String) -> GoalDayState
) {
    val states = days.map(state)
    Spacer(modifier = Modifier.height(16.dp))
    Row {
        Text(stringResource(page.titleRes), modifier = Modifier.weight(1f))
        if (states.any { it != GoalDayState.UNKNOWN }) {
            Text(metOfDays(states), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    GoalWeekStrip(sunday, state)
}
