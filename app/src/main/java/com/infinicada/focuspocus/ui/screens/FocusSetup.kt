package com.infinicada.focuspocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.Blocker
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.Talisman
import com.infinicada.focuspocus.model.Schedule
import com.infinicada.focuspocus.navigation.SpellbookRoute
import com.infinicada.focuspocus.ui.components.AppCard
import com.infinicada.focuspocus.ui.components.NavRow
import com.infinicada.focuspocus.ui.components.SectionHeader

/**
 * What focus sessions block, when they start on their own, and the
 * set-and-forget extras; below the session controls on the Focus tab.
 */
@Composable
fun FocusSetup(
    blockerLists: List<Blocker>,
    schedules: List<Schedule>,
    talismans: List<Talisman>,
    productiveAppCount: Int,
    onNavigateTo: (SpellbookRoute) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.focus_setup_header))
        AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            NavRow(
                icon = Icons.Filled.Block,
                title = stringResource(R.string.spellbook_enchantments),
                subtitle = namesOr(blockerLists.map { it.name }, R.string.spellbook_no_enchantments),
                onClick = { onNavigateTo(SpellbookRoute.EnchantmentsList) }
            )
            NavRow(
                icon = Icons.Filled.DateRange,
                title = stringResource(R.string.spellbook_rituals),
                subtitle = namesOr(
                    schedules.map { "${it.name} ${it.effectiveStartTime}–${it.effectiveEndTime}" },
                    R.string.spellbook_no_rituals
                ),
                onClick = { onNavigateTo(SpellbookRoute.RitualsList) }
            )
            NavRow(
                icon = Icons.Filled.Nfc,
                title = stringResource(R.string.spellbook_talismans),
                subtitle = namesOr(talismans.map { it.name }, R.string.spellbook_no_talismans),
                onClick = { onNavigateTo(SpellbookRoute.Talismans) }
            )
            NavRow(
                icon = Icons.Filled.TaskAlt,
                title = stringResource(R.string.productive_title),
                subtitle = if (productiveAppCount > 0) {
                    pluralStringResource(R.plurals.spellbook_app_count, productiveAppCount, productiveAppCount)
                } else {
                    stringResource(R.string.spellbook_no_productive)
                },
                onClick = { onNavigateTo(SpellbookRoute.ProductiveApps) }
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
