package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.model.Schedule
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.SectionHeader
import com.infinicada.focuspocus.ui.components.formatClock
import com.infinicada.focuspocus.ui.formatDuration

/**
 * Rules overview: what focus sessions block, when they start on their own,
 * and the set-and-forget extras. The limited apps live on the home tab.
 */
@Composable
fun SpellbookScreen(
    blockerLists: List<Blocker>,
    schedules: List<Schedule>,
    talismans: List<Talisman>,
    productiveAppCount: Int,
    onNavigateToProductiveApps: () -> Unit,
    onNavigateToEnchantments: () -> Unit,
    onNavigateToRituals: () -> Unit,
    onNavigateToTalismans: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(stringResource(R.string.spellbook_group_focus))
        AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            NavRow(
                icon = Icons.Filled.Block,
                title = stringResource(R.string.spellbook_enchantments),
                subtitle = namesOr(blockerLists.map { it.name }, R.string.spellbook_no_enchantments),
                onClick = onNavigateToEnchantments
            )
            NavRow(
                icon = Icons.Filled.DateRange,
                title = stringResource(R.string.spellbook_rituals),
                subtitle = namesOr(
                    schedules.map { "${it.name} ${it.effectiveStartTime}–${it.effectiveEndTime}" },
                    R.string.spellbook_no_rituals
                ),
                onClick = onNavigateToRituals
            )
            NavRow(
                icon = Icons.Filled.Nfc,
                title = stringResource(R.string.spellbook_talismans),
                subtitle = namesOr(talismans.map { it.name }, R.string.spellbook_no_talismans),
                onClick = onNavigateToTalismans
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SectionHeader(stringResource(R.string.spellbook_group_gear))
        AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            NavRow(
                icon = Icons.Filled.TaskAlt,
                title = stringResource(R.string.productive_title),
                subtitle = if (productiveAppCount > 0) {
                    pluralStringResource(R.plurals.spellbook_app_count, productiveAppCount, productiveAppCount)
                } else {
                    stringResource(R.string.spellbook_no_productive)
                },
                onClick = onNavigateToProductiveApps
            )
        }
    }
}

@Composable
private fun namesOr(names: List<String>, emptyText: Int): String {
    if (names.isEmpty()) return stringResource(emptyText)
    val shown = names.take(3).joinToString(", ")
    return if (names.size > 3) {
        shown + " " + stringResource(R.string.spellbook_more_count, names.size - 3)
    } else {
        shown
    }
}
