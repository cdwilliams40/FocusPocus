package com.infinicada.focuspocus.ui.screens.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.infinicada.focuspocus.AppUsage
import com.infinicada.focuspocus.FocusSession
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.UsageStatsHelper
import com.infinicada.focuspocus.insights.FocusSource
import com.infinicada.focuspocus.insights.InsightsRange
import com.infinicada.focuspocus.insights.InsightsReport
import com.infinicada.focuspocus.insights.TimeOfDayBucket
import com.infinicada.focuspocus.model.PactIntention
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ────────────────────────────────────────────────────────────
//  THE WELL
// ────────────────────────────────────────────────────────────

@Composable
fun WellSection(
    well: InsightsReport.Well,
    days: List<String>,
    showChart: Boolean,
    refillIntervalMinutes: Int,
    names: Map<String, String>
) {
    SectionHeader(stringResource(R.string.insights_well_header))
    Spacer(modifier = Modifier.height(8.dp))
    AppCard {
        if (showChart) {
            DayBarChart(
                days = days,
                values = well.minutesPerDay.map { intArrayOf(it) },
                seriesNames = listOf(stringResource(R.string.insights_well_drawn)),
                colors = listOf(MaterialTheme.colorScheme.primary),
                format = { minutesText(it) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (refillIntervalMinutes > 0) {
            Note(stringResource(R.string.insights_well_refill_per_day, 24 * 60 / refillIntervalMinutes))
        }
        well.deltaMinutes?.let { delta ->
            Note(periodDeltaText(delta, days.size))
        }
        Line(stringResource(R.string.insights_well_drawn), minutesText(well.totalMinutes))
        Line(stringResource(R.string.insights_well_pacts), "${well.pacts}")
        if (well.pacts > 0) Line(stringResource(R.string.insights_well_average_pact), minutesText(well.averagePactMinutes))
        Line(stringResource(R.string.insights_well_returned), minutesText(well.refundedMinutes))
        Line(stringResource(R.string.insights_well_substitutes), "${well.substituteWins}")
        Line(stringResource(R.string.insights_well_pours), "${well.pours}")
        Line(stringResource(R.string.insights_well_dry), "${well.dryOpens}")
        if (well.intentions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_well_intentions))
            val sorted = well.intentions.entries.sortedByDescending { it.value }
            val max = sorted.first().value
            sorted.forEach { (intention, count) ->
                RankedBarRow(intentionLabel(intention), "$count", count, max, MaterialTheme.colorScheme.secondary)
            }
        }
        if (well.minutesByTimeOfDay.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_time_of_day))
            TimeOfDayBars(well.minutesByTimeOfDay, MaterialTheme.colorScheme.primary)
        }
        if (well.perApp.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_well_by_app))
            val max = well.perApp.first().second
            well.perApp.take(5).forEach { (pkg, minutes) ->
                RankedBarRow(names[pkg] ?: pkg, minutesText(minutes), minutes, max, MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  APP OPENS
// ────────────────────────────────────────────────────────────

@Composable
fun OpensSection(
    opens: InsightsReport.Opens,
    days: List<String>,
    showChart: Boolean,
    names: Map<String, String>
) {
    SectionHeader(stringResource(R.string.insights_opens_header))
    Spacer(modifier = Modifier.height(8.dp))
    AppCard {
        Line(stringResource(R.string.insights_opens_total), "${opens.totalOpens}")
        if (showChart && opens.totalOpens > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            DayBarChart(
                days = days,
                values = opens.opensPerDay.map { intArrayOf(it) },
                seriesNames = listOf(stringResource(R.string.insights_opens_total)),
                colors = listOf(MaterialTheme.colorScheme.primary),
                format = { "$it" }
            )
        }
        if (opens.perApp.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_opens_by_app))
            val max = opens.perApp.first().second
            opens.perApp.take(5).forEach { (pkg, count) ->
                RankedBarRow(
                    names[pkg] ?: pkg,
                    "$count",
                    count, max, MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  FOCUS
// ────────────────────────────────────────────────────────────

@Composable
private fun sourceName(source: FocusSource): String = stringResource(
    when (source) {
        FocusSource.MANUAL -> R.string.insights_source_manual
        FocusSource.RITUAL -> R.string.insights_source_ritual
        FocusSource.TALISMAN -> R.string.insights_source_talisman
    }
)

@Composable
fun FocusSection(
    focus: InsightsReport.Focus,
    days: List<String>,
    showChart: Boolean,
    names: Map<String, String>
) {
    val colors = seriesColors()
    val sourceNames = FocusSource.entries.map { sourceName(it) }
    SectionHeader(stringResource(R.string.insights_focus_header))
    Spacer(modifier = Modifier.height(8.dp))
    AppCard {
        focus.deltaMinutes?.let { delta ->
            Note(periodDeltaText(delta, days.size))
        }
        Line(stringResource(R.string.insights_focus_sessions), "${focus.sessions}")
        if (focus.sessions > 0) Line(stringResource(R.string.insights_avg_session), minutesText(focus.averageSessionMinutes))
        Spacer(modifier = Modifier.height(8.dp))
        if (showChart) {
            DayBarChart(
                days = days,
                values = focus.minutesPerDay,
                seriesNames = sourceNames,
                colors = colors,
                format = { minutesText(it) }
            )
        } else {
            FocusSource.entries.forEach { src ->
                LegendRow(colors[src.ordinal], sourceNames[src.ordinal], minutesText(focus.minutesBySource[src] ?: 0))
            }
        }
        if (focus.minutesByTimeOfDay.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_time_of_day))
            TimeOfDayBars(focus.minutesByTimeOfDay, MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Line(stringResource(R.string.insights_focus_blocked), "${focus.blockedAttempts}")
        if (focus.mostBlocked.isNotEmpty()) {
            val max = focus.mostBlocked.first().second
            focus.mostBlocked.forEach { (pkg, count) ->
                RankedBarRow(names[pkg] ?: pkg, "$count", count, max, MaterialTheme.colorScheme.primary)
            }
        }
        if (focus.recentSessions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Subhead(stringResource(R.string.insights_session_history))
            val format = SimpleDateFormat("EEE d MMM, HH:mm", LocalLocale.current.platformLocale)
            focus.recentSessions.take(5).forEach { s -> SessionRow(s, format) }
        }
    }
}

@Composable
private fun SessionRow(session: FocusSession, format: SimpleDateFormat) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(session.blockerName, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${sourceName(InsightsReport.sourceOf(session))} · ${format.format(Date(session.endTimeMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(minutesText(session.durationMinutes), style = MaterialTheme.typography.bodyMedium)
    }
}

// ────────────────────────────────────────────────────────────
//  MANA
// ────────────────────────────────────────────────────────────

@Composable
fun ManaSection(
    mana: InsightsReport.Mana,
    days: List<String>,
    showChart: Boolean,
    balance: Long,
    onOpenMana: () -> Unit
) {
    SectionHeader(stringResource(R.string.insights_mana_header))
    Spacer(modifier = Modifier.height(8.dp))
    AppCard {
        Line(stringResource(R.string.insights_mana_balance_label), "$balance")
        Line(stringResource(R.string.insights_mana_earned), "+${mana.earned}")
        Line(stringResource(R.string.insights_mana_spent), spentText(mana.spent))
        if (showChart && mana.earned > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            DayBarChart(
                days = days,
                values = mana.earnedPerDay.map { intArrayOf(it.toInt()) },
                seriesNames = listOf(stringResource(R.string.insights_mana_earned)),
                colors = listOf(MaterialTheme.colorScheme.tertiary),
                format = { "+$it" }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Subhead(stringResource(R.string.insights_mana_from))
        Line(stringResource(R.string.insights_mana_from_timed), "+${mana.timedSessions}")
        Line(stringResource(R.string.insights_mana_from_open_ended), "+${mana.openEndedSessions}")
        Line(stringResource(R.string.insights_mana_from_productive), "+${mana.productive}")
        Line(stringResource(R.string.insights_mana_from_substitutes), "+${mana.substitutes}")
        Line(stringResource(R.string.insights_mana_from_trials, mana.trialsCompleted), "+${mana.trials}")
        Spacer(modifier = Modifier.height(12.dp))
        Subhead(stringResource(R.string.insights_mana_went))
        Line(stringResource(R.string.insights_mana_pours, mana.pours.size), spentText(mana.pourMana))
        Line(stringResource(R.string.insights_mana_breaks), spentText(mana.breakMana))
        if (mana.pours.isNotEmpty()) {
            val format = SimpleDateFormat("EEE d MMM, HH:mm", LocalLocale.current.platformLocale)
            mana.pours.take(5).forEach { pour ->
                Note("${format.format(Date(pour.timestampMillis))} · ${-pour.amount}")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onOpenMana, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.insights_open_mana))
        }
    }
}

// ────────────────────────────────────────────────────────────
//  SCREEN TIME (collapsed by default)
// ────────────────────────────────────────────────────────────

@Composable
fun ScreenTimeSection(range: InsightsRange, names: Map<String, String>) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var granted by rememberSaveable { mutableStateOf(UsageStatsHelper.hasUsageStatsPermission(context)) }
    var resumes by rememberSaveable { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        granted = UsageStatsHelper.hasUsageStatsPermission(context)
        resumes++
        onPauseOrDispose { }
    }
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.insights_screen_time), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
        }
        if (!expanded) return@AppCard
        Spacer(modifier = Modifier.height(8.dp))
        if (!granted) {
            Note(stringResource(R.string.insights_usage_access_desc))
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = { UsageStatsHelper.openUsageAccessSettings(context) }) {
                Text(stringResource(R.string.insights_grant_usage_access))
            }
            return@AppCard
        }
        // Full-period usage walks the event stream: off the main thread.
        val usage by produceState<List<AppUsage>?>(initialValue = null, range, resumes) {
            value = withContext(Dispatchers.IO) {
                when (range) {
                    InsightsRange.TODAY -> UsageStatsHelper.getTodayUsage(context)
                    InsightsRange.WEEK -> UsageStatsHelper.getWeeklyUsage(context)
                    InsightsRange.MONTH -> UsageStatsHelper.getMonthlyUsage(context)
                }
            }
        }
        val list = usage?.filter { it.totalTimeInForeground >= 60_000L }?.sortedByDescending { it.totalTimeInForeground }
        when {
            list == null -> Note("…")
            list.isEmpty() -> Note(stringResource(R.string.insights_no_usage_data))
            else -> {
                val total = (list.sumOf { it.totalTimeInForeground } / 60_000L).toInt()
                Line(stringResource(R.string.insights_screen_time_total), minutesText(total))
                val max = (list.first().totalTimeInForeground / 60_000L).toInt()
                list.take(15).forEach { app ->
                    val minutes = (app.totalTimeInForeground / 60_000L).toInt()
                    RankedBarRow(
                        names[app.packageName] ?: app.appName, minutesText(minutes), minutes, max,
                        MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────────
//  SMALL PIECES
// ────────────────────────────────────────────────────────────

@Composable
internal fun Line(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun spentText(amount: Long): String = if (amount == 0L) "0" else "−$amount"

@Composable
private fun Subhead(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
internal fun periodDeltaText(deltaMinutes: Int, periodDays: Int): String {
    val sign = if (deltaMinutes > 0) "+" else if (deltaMinutes < 0) "−" else ""
    val absText = minutesText(kotlin.math.abs(deltaMinutes))
    return if (periodDays == 1) {
        stringResource(R.string.insights_delta_vs_yesterday, "$sign$absText")
    } else {
        stringResource(R.string.insights_delta_vs_prior_days, "$sign$absText", periodDays)
    }
}

@Composable
private fun intentionLabel(intention: PactIntention): String = stringResource(
    when (intention) {
        PactIntention.QUICK_REPLY -> R.string.pact_intention_quick_reply
        PactIntention.SPECIFIC_TASK -> R.string.pact_intention_specific_task
        PactIntention.UNWINDING -> R.string.pact_intention_unwinding
    }
)

@Composable
private fun TimeOfDayBars(
    minutesByBucket: Map<TimeOfDayBucket, Int>,
    color: androidx.compose.ui.graphics.Color
) {
    val max = (minutesByBucket.values.maxOrNull() ?: 0).coerceAtLeast(1)
    TimeOfDayBucket.entries.forEach { bucket ->
        val mins = minutesByBucket[bucket] ?: 0
        val label = stringResource(
            when (bucket) {
                TimeOfDayBucket.MORNING -> R.string.insights_tod_morning
                TimeOfDayBucket.AFTERNOON -> R.string.insights_tod_afternoon
                TimeOfDayBucket.EVENING -> R.string.insights_tod_evening
                TimeOfDayBucket.LATE_NIGHT -> R.string.insights_tod_late_night
            }
        )
        RankedBarRow(label, minutesText(mins), mins, max, color)
    }
}
