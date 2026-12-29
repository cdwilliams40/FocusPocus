package com.infinicada.focuspocus.ui.components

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.GoalDays
import com.infinicada.focuspocus.limit.RestDays
import com.infinicada.focuspocus.ui.screens.insights.DayBarChart
import com.infinicada.focuspocus.ui.screens.insights.dayLabel
import java.time.format.DateTimeFormatter

/** Days in a daily goal's strip and its short range. */
const val GOAL_WEEK = 7
const val GOAL_FOUR_WEEKS = 28

/** The page behind a daily goal's card: a title, a way back and a list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalPageScaffold(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    AppBackground(modifier = modifier) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.nav_back)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.padding(innerPadding).fillMaxSize().imePadding(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

/** The top of a daily goal's card on the Goals tab. */
@Composable
fun GoalCardHeader(icon: ImageVector, title: String, headline: String, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(if (done) Icons.Filled.Check else icon)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                headline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A label, its figure and, with a [fraction], a bar. */
@Composable
fun GoalBar(label: String, value: String, fraction: Float?) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (fraction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics { }
        )
    }
}

@Composable
fun GoalRangeChoice(fourWeeks: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(R.string.insights_range_week, R.string.movement_range_four_weeks).forEachIndexed { i, label ->
            SegmentedButton(
                selected = fourWeeks == (i == 1),
                onClick = { onChange(i == 1) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
                icon = {}
            ) { Text(stringResource(label)) }
        }
    }
}

/** "5 of 7": rest days and days without data aren't counted against the user. */
@Composable
fun metOfDays(states: List<GoalDayState>): String {
    val met = states.count { it == GoalDayState.MET }
    val counted = states.count { it != GoalDayState.REST && it != GoalDayState.UNKNOWN }
    return stringResource(R.string.movement_met_of, met, counted)
}

@Composable
fun GoalChartCard(
    title: String,
    days: List<String>,
    amounts: List<Int>,
    goal: Int?,
    format: @Composable (Int) -> String
) {
    AppCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        DayBarChart(
            days = days,
            values = amounts.map { intArrayOf(it) },
            seriesNames = listOf(title),
            colors = listOf(MaterialTheme.colorScheme.primary),
            format = format,
            goal = goal
        )
    }
}

fun goalDayText(state: GoalDayState): Int = when (state) {
    GoalDayState.MET -> R.string.movement_day_met
    GoalDayState.MISSED -> R.string.movement_day_missed
    GoalDayState.REST -> R.string.movement_day_rest
    GoalDayState.TODAY_OPEN -> R.string.movement_day_open
    GoalDayState.UNKNOWN -> R.string.movement_day_unknown
}

/**
 * The last seven days as circles: a tick for met, a bed for a rest day, empty
 * for missed. With [onPick] each day is a button, and [picked] is marked.
 */
@Composable
fun GoalWeekStrip(
    todayKey: String,
    state: (dayKey: String) -> GoalDayState,
    describe: (GoalDayState) -> Int = ::goalDayText,
    picked: String? = null,
    onPick: ((dayKey: String) -> Unit)? = null
) {
    val locale = LocalLocale.current.platformLocale
    val letter = remember(locale) { DateTimeFormatter.ofPattern("EEEEE", locale) }
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth()) {
        GoalDays.lastDays(todayKey, GOAL_WEEK).forEach { key ->
            val dayState = state(key)
            val description = dayLabel(key) + ": " + stringResource(describe(dayState))
            val look = Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                .then(if (key == picked) Modifier.background(colors.secondaryContainer) else Modifier)
                .then(if (onPick != null) Modifier.clickable { onPick(key) } else Modifier)
                .padding(vertical = if (onPick != null) 6.dp else 0.dp)
                .clearAndSetSemantics {
                    contentDescription = description
                    if (onPick != null) {
                        role = Role.Button
                        selected = key == picked
                        onClick { onPick(key); true }
                    }
                }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = look) {
                DayCircle(dayState)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    RestDays.parse(key)?.format(letter).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (key) {
                        picked -> colors.onSecondaryContainer
                        todayKey -> colors.onSurface
                        else -> colors.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun DayCircle(state: GoalDayState) {
    val colors = MaterialTheme.colorScheme
    val look = Modifier.size(28.dp).let {
        when (state) {
            GoalDayState.MET -> it.background(colors.primary, CircleShape)
            GoalDayState.REST -> it.background(colors.secondaryContainer, CircleShape)
            GoalDayState.MISSED -> it.background(colors.surfaceContainerHighest, CircleShape)
            GoalDayState.TODAY_OPEN -> it.border(2.dp, colors.primary, CircleShape)
            GoalDayState.UNKNOWN -> it.border(1.dp, colors.outlineVariant, CircleShape)
        }
    }
    Box(contentAlignment = Alignment.Center, modifier = look) {
        when (state) {
            GoalDayState.MET ->
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
            GoalDayState.REST ->
                Icon(Icons.Filled.Hotel, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(16.dp))
            else -> Unit
        }
    }
}
