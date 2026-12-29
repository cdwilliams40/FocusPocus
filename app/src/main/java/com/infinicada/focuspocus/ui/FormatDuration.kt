package com.infinicada.focuspocus.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.infinicada.focuspocus.R

@Composable
fun formatDuration(minutes: Int): String = formatDuration(LocalResources.current, minutes)

/** [formatDuration] for code outside composition, such as toasts. */
fun formatDuration(resources: Resources, minutes: Int): String {
    return when {
        minutes == 0 -> resources.getString(R.string.format_duration_unlimited)
        minutes < 60 -> resources.getString(R.string.format_duration_minutes, minutes)
        minutes % 60 == 0 -> resources.getQuantityString(R.plurals.format_duration_hours, minutes / 60, minutes / 60)
        else -> resources.getString(R.string.format_duration_hours_minutes, minutes / 60, minutes % 60)
    }
}
