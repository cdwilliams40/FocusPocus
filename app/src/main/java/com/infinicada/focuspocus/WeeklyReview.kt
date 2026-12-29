package com.infinicada.focuspocus

import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.RestDays
import kotlinx.serialization.encodeToString
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * The review looks at the Monday-to-Sunday week that ended last, so it opens
 * on Sunday and stays the same until the next one. What the user decides to
 * change is kept under that Sunday and applies to the week after it.
 */
data class WeeklyReviewStatus(
    val todayKey: String = DayKey.today(),
    /** The Sunday ("yyyyMMdd") each plan was made for, to the plan. */
    val plans: Map<String, String> = emptyMap()
) {
    /** The Sunday that ends the week under review. */
    val sundayKey: String = WeeklyReviews.sundayOf(todayKey)

    /** What to change this coming week, once decided. */
    val plan: String? get() = plans[sundayKey]

    /** The plan that applied during the week under review. */
    val previousPlan: String?
        get() = RestDays.parse(sundayKey)?.minusWeeks(1)?.let { plans[it.format(WeeklyReviews.KEY)] }

    /** Plans from before this review, newest first. */
    val earlier: List<Pair<String, String>>
        get() = plans.filterKeys { it < sundayKey }.toList().sortedByDescending { it.first }
}

object WeeklyReviews {
    internal val KEY: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
    const val MAX_PLAN = 300

    /** The latest Sunday up to and including [todayKey]. */
    fun sundayOf(todayKey: String): String =
        (RestDays.parse(todayKey) ?: LocalDate.now())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).format(KEY)

    fun status(prefs: SharedPreferences, todayKey: String = DayKey.today()) =
        WeeklyReviewStatus(todayKey, load(prefs))

    /** Keeps the plan made on [sundayKey]'s review; an empty one is removed. */
    fun save(prefs: SharedPreferences, sundayKey: String, plan: String) {
        val clean = plan.trim().take(MAX_PLAN)
        val plans = load(prefs)
        store(prefs, if (clean.isEmpty()) plans - sundayKey else plans + (sundayKey to clean))
    }

    fun load(prefs: SharedPreferences): Map<String, String> =
        prefs.getString(Constants.PrefsKeys.WEEKLY_PLANS, null)
            ?.let { runCatching { AppJson.json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
            .orEmpty()
            .filterKeys { RestDays.parse(it) != null }

    /** After a restore: plans written on this phone stay, the backup's fill the gaps. */
    fun keepAfterRestore(prefs: SharedPreferences, before: Map<String, String>) {
        if (before.isNotEmpty()) store(prefs, load(prefs) + before)
    }

    private fun store(prefs: SharedPreferences, plans: Map<String, String>) =
        prefs.edit { putString(Constants.PrefsKeys.WEEKLY_PLANS, AppJson.json.encodeToString(plans)) }
}
