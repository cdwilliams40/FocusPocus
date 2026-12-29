package com.infinicada.focuspocus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.model.LedgerKind
import com.infinicada.focuspocus.model.ManaLedgerEntry
import com.infinicada.focuspocus.model.Trial
import com.infinicada.focuspocus.model.TrialPeriod
import com.infinicada.focuspocus.model.TrialType
import com.infinicada.focuspocus.ui.formatDuration

/** Display title for a trial, derived from its type/target so persisted state stays locale-free. */
@Composable
fun trialTitle(trial: Trial): String = when (trial.type) {
    TrialType.COMPLETE_SESSIONS ->
        pluralStringResource(R.plurals.trial_sessions_daily, trial.target, trial.target)
    TrialType.FOCUS_MINUTES ->
        if (trial.period == TrialPeriod.DAILY) stringResource(R.string.trial_timed_minutes_daily, trial.target)
        else stringResource(R.string.trial_timed_minutes_weekly, trial.target)
    TrialType.START_TIMED_SESSION -> stringResource(R.string.trial_start_timed)
    TrialType.WELL_UNDER ->
        if (trial.period == TrialPeriod.DAILY) stringResource(R.string.trial_well_under_daily, trial.param)
        else stringResource(R.string.trial_well_under_weekly, trial.param)
    TrialType.PRODUCTIVE_MINUTES ->
        if (trial.period == TrialPeriod.DAILY) stringResource(R.string.trial_productive_daily, trial.target)
        else stringResource(R.string.trial_productive_weekly, trial.target)
    TrialType.SUBSTITUTE_WINS ->
        if (trial.period == TrialPeriod.DAILY) stringResource(R.string.trial_substitute_wins_daily, trial.target)
        else stringResource(R.string.trial_substitute_wins_weekly, trial.target)
    TrialType.COMPLETE_RITUAL -> stringResource(R.string.trial_ritual_daily)
    TrialType.STAY_UNDER_LIMITS -> stringResource(R.string.trial_under_limits_daily)
    TrialType.NO_REFLEX_OPENS -> stringResource(R.string.trial_legacy_retired)
}

/** Localized one-line reason for a ledger entry. */
@Composable
fun ledgerReason(entry: ManaLedgerEntry): String = when (entry.kind) {
    LedgerKind.SESSION -> stringResource(R.string.ledger_session_reason, entry.minutes)
    LedgerKind.OPEN_ENDED -> stringResource(R.string.ledger_open_ended_reason, entry.minutes)
    LedgerKind.PRODUCTIVE -> stringResource(R.string.ledger_productive_reason, entry.minutes)
    LedgerKind.SUBSTITUTE_WIN -> stringResource(R.string.ledger_substitute_win_reason)
    LedgerKind.TRIAL -> stringResource(R.string.ledger_trial_reason)
    LedgerKind.BOON -> stringResource(R.string.ledger_boon_reason, entry.title)
    LedgerKind.PERK -> when (entry.refId) {
        // Legacy: the sealed-minutes perk was removed in 2.0.
        "SEALED_MINUTES" -> stringResource(R.string.ledger_perk_sealed_minutes)
        com.infinicada.focuspocus.model.Perk.WELL_CHANNEL.name ->
            stringResource(R.string.ledger_perk_well_channel)
        else -> stringResource(R.string.ledger_perk_extra_break)
    }
    LedgerKind.MILESTONE -> stringResource(R.string.ledger_milestone_reason)
    LedgerKind.SIGIL -> stringResource(R.string.ledger_sigil_reason)
}

/** Gold mana-balance chip shown next to the streak badge on Home. */
@Composable
fun ManaChip(balance: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                stringResource(R.string.mana_chip, balance),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        },
        leadingIcon = {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(R.string.mana_chip_desc, balance),
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            labelColor = MaterialTheme.colorScheme.onTertiaryContainer
        ),
        border = null,
        shape = CircleShape,
        modifier = modifier
    )
}

/**
 * One trial with its progress bar and, once complete, a Claim button. Rollover-
 * judged trials show a "judged at period end" hint instead of live progress.
 */
@Composable
fun TrialRow(
    trial: Trial,
    onClaim: (Trial) -> Unit,
    modifier: Modifier = Modifier
) {
    val title = trialTitle(trial)
    val judgedAtEnd = trial.type == TrialType.STAY_UNDER_LIMITS || trial.type == TrialType.NO_REFLEX_OPENS ||
        trial.type == TrialType.WELL_UNDER
    val progressText = stringResource(R.string.trial_progress, trial.progress, trial.target)
    val claimedText = stringResource(R.string.trial_claimed)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                stateDescription = if (trial.claimed) "$title, $claimedText" else "$title, $progressText"
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = when {
                        judgedAtEnd && !trial.completed ->
                            if (trial.period == TrialPeriod.DAILY) stringResource(R.string.trial_judged_day_end)
                            else stringResource(R.string.trial_judged_week_end)
                        else -> progressText
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            when {
                trial.claimed -> Text(
                    stringResource(R.string.trial_claimed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                trial.completed -> TextButton(onClick = { onClaim(trial) }) {
                    Text(stringResource(R.string.trial_claim) + " " + stringResource(R.string.trial_reward, trial.rewardMana))
                }
                else -> Text(
                    stringResource(R.string.trial_reward, trial.rewardMana),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = {
                if (trial.target > 0) (trial.progress.toFloat() / trial.target).coerceIn(0f, 1f) else 0f
            },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            color = if (trial.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
        )
    }
}
