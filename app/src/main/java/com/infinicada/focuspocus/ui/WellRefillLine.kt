package com.infinicada.focuspocus.ui

import android.content.res.Resources
import com.infinicada.focuspocus.R
import com.infinicada.focuspocus.limit.RefillPauseReason
import com.infinicada.focuspocus.limit.WellMath
import com.infinicada.focuspocus.limit.WellSnapshot

/** How the time bank is refilling at [now], or why it isn't. For Home and the widget. */
fun wellRefillLine(resources: Resources, well: WellSnapshot, now: Long): String {
    val pause = well.refillPauseReasonAt(now)
    return when {
        well.levelMillisAt(now) >= well.capacityMinutes * WellMath.MINUTE_MS -> resources.getString(R.string.well_full)
        well.refillIntervalMinutes <= 0 -> resources.getString(R.string.well_refill_off)
        pause == RefillPauseReason.MORNING_FOCUS ->
            resources.getString(R.string.well_paused_morning_focus, well.refillGate.morningFocusMinutes)
        pause == RefillPauseReason.QUIET_HOURS -> resources.getString(R.string.well_paused_quiet_hours)
        pause == RefillPauseReason.MOVEMENT -> resources.getString(R.string.well_paused_movement)
        pause == RefillPauseReason.LEARNING -> resources.getString(R.string.well_paused_learning)
        else -> resources.getString(
            R.string.well_refill_line,
            well.effectiveRefillIntervalAt(now),
            formatDuration(
                resources,
                WellMath.wholeMinutesCeil(well.millisUntilMinutes(well.capacityMinutes, now) ?: 0L)
            )
        )
    }
}
