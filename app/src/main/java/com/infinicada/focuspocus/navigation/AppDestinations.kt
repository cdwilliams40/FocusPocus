package com.infinicada.focuspocus.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import com.infinicada.focuspocus.R

enum class AppDestinations(
    val labelRes: Int,
    val icon: ImageVector,
) {
    /** The time bank and its apps — the app's default screen. */
    HOME(R.string.nav_well, Icons.Filled.Home),

    /** Focus sessions: setup, timer, breaks, and what they block and when. */
    FOCUS(R.string.nav_focus, Icons.Filled.Timer),

    /** The daily goals: movement, learning and the devotional. */
    GOALS(R.string.nav_goals, Icons.Filled.Flag),

    /** What the stored history adds up to. */
    INSIGHTS(R.string.nav_insights, Icons.Filled.BarChart),
}
