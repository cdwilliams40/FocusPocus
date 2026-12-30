package com.infinicada.focuspocus

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.WellApps
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.ui.theme.ThemeMode
import java.text.NumberFormat
import java.util.concurrent.Executors

/**
 * The Home Screen widget: the time left in the bank and today's goals. The
 * accessibility service refreshes it every minute the phone is in use, and
 * Android itself twice an hour.
 */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        try {
            manager.updateAppWidget(ids, views(context))
        } catch (e: Exception) {
            Log.e(TAG, "Widget not drawn", e)
        }
    }

    companion object {
        private const val TAG = "TodayWidget"
        private const val HOME_REQUEST = 7100

        private val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "today-widget").apply { isDaemon = true }
        }

        /** Redraws the widgets the user has placed; nothing to do without one. */
        fun refresh(context: Context) {
            try {
                val app = context.applicationContext ?: return
                val manager = AppWidgetManager.getInstance(app) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
                if (ids == null || ids.isEmpty()) return
                executor.execute {
                    try {
                        manager.updateAppWidget(ids, views(app))
                    } catch (e: Exception) {
                        Log.e(TAG, "Widget not refreshed", e)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Widget not refreshed", e)
            }
        }

        internal fun views(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            val settings = (context.applicationContext as FocusPocusApplication).container.settings
            val night = when (settings.getThemeMode()) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            }
            val colors = settings.getColorTheme().scheme(night)
            val text = colors.onSurface.toArgb()
            val quiet = colors.onSurfaceVariant.toArgb()

            val views = RemoteViews(context.packageName, R.layout.widget_today)
            views.setInt(R.id.widget_background, "setColorFilter", colors.surfaceContainer.toArgb())
            views.setOnClickPendingIntent(android.R.id.background, open(context, null))

            val limits = WellApps.load(prefs).isNotEmpty()
            val goals = readGoalsToday(context, prefs)
            if (limits) {
                val now = System.currentTimeMillis()
                val minutes = ManaWell.snapshot(prefs, now).availableMinutesAt(now)
                views.setTextViewText(R.id.widget_time, context.getString(R.string.widget_time_left, minutes))
            } else {
                views.setTextViewText(R.id.widget_time, context.getString(R.string.goals_today))
            }
            views.setTextColor(R.id.widget_time, text)

            views.setViewVisibility(R.id.widget_empty, if (goals.isEmpty()) View.VISIBLE else View.GONE)
            views.setTextColor(R.id.widget_empty, quiet)
            views.removeAllViews(R.id.widget_goals)
            goals.forEach { goal ->
                val title = context.getString(goal.page.titleRes)
                val value = value(context, goal)
                val row = RemoteViews(context.packageName, R.layout.widget_goal_row)
                row.setImageViewResource(
                    R.id.widget_goal_icon, if (goal.done) R.drawable.widget_done else R.drawable.widget_open
                )
                row.setInt(R.id.widget_goal_icon, "setColorFilter", (if (goal.done) colors.primary else colors.outline).toArgb())
                row.setTextViewText(R.id.widget_goal_title, title)
                row.setTextColor(R.id.widget_goal_title, text)
                row.setTextViewText(R.id.widget_goal_value, value)
                row.setTextColor(R.id.widget_goal_value, quiet)
                row.setContentDescription(R.id.widget_goal_row, "$title: $value")
                row.setOnClickPendingIntent(R.id.widget_goal_row, open(context, goal.page))
                views.addView(R.id.widget_goals, row)
            }
            return views
        }

        private fun value(context: Context, goal: GoalToday): String = when {
            goal.done -> context.getString(R.string.widget_done)
            goal.target == 0 -> context.getString(R.string.widget_to_do)
            goal.page == GoalPage.LEARNING ->
                context.getString(R.string.movement_minutes_of, goal.amount, goal.target)
            else -> with(NumberFormat.getIntegerInstance()) {
                context.getString(R.string.widget_steps_of, format(goal.amount), format(goal.target))
            }
        }

        private fun open(context: Context, page: GoalPage?): PendingIntent = PendingIntent.getActivity(
            context, HOME_REQUEST + (page?.ordinal?.plus(1) ?: 0), GoalPage.intent(context, page),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
