package com.infinicada.focuspocus

import android.app.PendingIntent
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.WellApps
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.ui.theme.ThemeMode
import com.infinicada.focuspocus.ui.wellRefillLine
import java.text.NumberFormat

/** A design of the widget and the least room it needs. All sizes are in dp. */
enum class WidgetSize(
    private val width: Int,
    private val height: Int,
    val layout: Int,
    val ring: Int,
    /** 0 leaves the goals out. */
    val badge: Int = 0,
    val goalLayout: Int = R.layout.widget_goal_badge,
    val showsValues: Boolean = false,
    /** Padding at the sides, where the ring is beside the goals. */
    val edge: Int = 16,
    /** The part of [width] that grows with the phone's font size. */
    private val textWidth: Int = 0,
    /** The same for three goals' height, and what stays as it is. Up to [height] there is room for it. */
    private val textHeight: Int = 0,
    private val fixedHeight: Int = 0
) {
    /** The ring alone. */
    TINY(110, 100, R.layout.widget_today_small, ring = 80),
    /** Two cells by two: the ring above the badges. */
    SMALL(110, 150, R.layout.widget_today_small, ring = 92, badge = 28),
    SQUARE(150, 180, R.layout.widget_today_small, ring = 120, badge = 32),
    /** One cell high: a line per goal, beside the ring. */
    LOW(
        234, 100, R.layout.widget_today, ring = 80, badge = 24, R.layout.widget_goal_line,
        textWidth = 66, textHeight = 51, fixedHeight = 32
    ),
    LOW_WIDE(
        336, 100, R.layout.widget_today, ring = 80, badge = 24, R.layout.widget_goal_line,
        showsValues = true, textWidth = 150, textHeight = 51, fixedHeight = 32
    ),
    /** Four cells by two, as it is placed: the goals with their figures under them. */
    MEDIUM(
        262, 160, R.layout.widget_today, ring = 92, badge = 32, R.layout.widget_goal_row,
        showsValues = true, textWidth = 80, textHeight = 96, fixedHeight = 50
    ),
    LARGE(
        320, 170, R.layout.widget_today, ring = 120, badge = 40, R.layout.widget_goal_row,
        showsValues = true, edge = 22, textWidth = 80, textHeight = 96, fixedHeight = 50
    );

    fun widthAt(fontScale: Float): Float = width + textWidth * (fontScale - 1f).coerceAtLeast(0f)

    fun heightAt(fontScale: Float): Float = maxOf(height.toFloat(), fixedHeight + textHeight * fontScale)

    companion object {
        /** The design for a widget of this size, chosen as Android 12 and later choose it. */
        fun best(width: Int, height: Int, fontScale: Float = 1f): WidgetSize {
            // Android hasn't measured it yet.
            if (width <= 0 || height <= 0) return MEDIUM
            return entries.filter { it.widthAt(fontScale) <= width && it.heightAt(fontScale) <= height }.minByOrNull {
                val spareWidth = width - it.widthAt(fontScale)
                val spareHeight = height - it.heightAt(fontScale)
                spareWidth * spareWidth + spareHeight * spareHeight
            } ?: TINY
        }
    }
}

/** Reads what the widget shows once, then draws it at any [WidgetSize]. */
class TodayWidgetViews(private val context: Context) {
    private val resources = context.resources
    private val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
    private val now = System.currentTimeMillis()
    private val goals = readGoalsToday(context, prefs)
    /** Null when no app is limited, so there is no time to show. */
    private val well = if (WellApps.load(prefs).isEmpty()) null else ManaWell.snapshot(prefs, now)

    private val colors = with((context.applicationContext as FocusPocusApplication).container.settings) {
        getColorTheme().scheme(
            when (getThemeMode()) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            }
        )
    }
    private val text = colors.onSurface.toArgb()
    private val quietText = colors.onSurfaceVariant.toArgb()
    private val accent = colors.primary.toArgb()
    private val track = colors.surfaceContainerHighest.toArgb()

    /** Designs with the same ring share its picture, so that it is sent to the launcher once. */
    private val bitmaps = mutableMapOf<Any, Bitmap>()

    fun at(size: WidgetSize): RemoteViews {
        val views = RemoteViews(context.packageName, size.layout)
        views.setInt(R.id.widget_background, "setColorFilter", colors.surfaceContainer.toArgb())
        views.setOnClickPendingIntent(android.R.id.background, open(null))

        val empty = well == null && goals.isEmpty()
        views.show(R.id.widget_empty, empty)
        views.setTextColor(R.id.widget_empty, quietText)
        views.show(R.id.widget_ring, !empty)
        if (!empty) drawRing(views, size)

        views.show(R.id.widget_goals, goals.isNotEmpty() && size.badge > 0)
        views.removeAllViews(R.id.widget_goals)
        if (size.badge > 0) goals.forEach { views.addView(R.id.widget_goals, goal(it, size)) }

        if (size.layout == R.layout.widget_today) {
            val edge = px(size.edge)
            views.setViewPadding(R.id.widget_content, edge, 0, edge, 0)
            views.show(R.id.widget_notes, well != null && goals.isEmpty())
            if (well != null) {
                views.setTextViewText(R.id.widget_refill, wellRefillLine(resources, well, now))
                views.setTextColor(R.id.widget_refill, text)
                views.setTextViewText(
                    R.id.widget_used, resources.getString(R.string.well_drawn_today, well.drawnTodayMinutes)
                )
                views.setTextColor(R.id.widget_used, quietText)
            }
        }
        return views
    }

    /** The time left as on Home or, when no app is limited, how many goals are done. */
    private fun drawRing(views: RemoteViews, size: WidgetSize) {
        val number: String
        val unit: String
        val spoken: String
        val fraction: Float
        if (well != null) {
            val minutes = well.availableMinutesAt(now)
            number = "$minutes"
            unit = resources.getString(R.string.widget_minutes_left)
            spoken = resources.getString(R.string.widget_time_left, minutes)
            // Of the whole minutes, so that "0" never has a sliver of progress beside it.
            fraction = minutes.toFloat() / well.capacityMinutes
        } else {
            val done = goals.count { it.done }
            number = "$done/${goals.size}"
            unit = resources.getString(R.string.widget_goals_done)
            spoken = "${resources.getString(R.string.goals_today)}: $number"
            fraction = done.toFloat() / goals.size
        }
        views.setImageViewBitmap(R.id.widget_ring_image, bitmap(size.ring) { px -> arc(px, px / 12, fraction) })
        views.setContentDescription(R.id.widget_ring, spoken)
        // Sized with the ring, not with the phone's font size: they have to fit in it.
        views.setTextViewText(R.id.widget_number, number)
        views.setTextViewTextSize(R.id.widget_number, TypedValue.COMPLEX_UNIT_DIP, size.ring / 3f)
        views.setTextColor(R.id.widget_number, text)
        views.setTextViewText(R.id.widget_unit, unit)
        views.setTextViewTextSize(R.id.widget_unit, TypedValue.COMPLEX_UNIT_DIP, size.ring / 9f)
        views.setTextColor(R.id.widget_unit, quietText)
    }

    private fun goal(goal: GoalToday, size: WidgetSize): RemoteViews {
        val title = resources.getString(goal.page.titleRes)
        val views = RemoteViews(context.packageName, size.goalLayout)
        views.setImageViewBitmap(R.id.widget_goal_badge, bitmap(size.badge, goal) { px -> badge(px, goal) })
        views.setContentDescription(R.id.widget_goal, "$title: ${value(goal, R.string.widget_steps_of)}")
        views.setOnClickPendingIntent(R.id.widget_goal, open(goal.page))
        if (size.goalLayout != R.layout.widget_goal_badge) {
            views.setTextViewText(R.id.widget_goal_title, title)
            views.setTextColor(R.id.widget_goal_title, text)
            views.show(R.id.widget_goal_value, size.showsValues)
            views.setTextViewText(R.id.widget_goal_value, value(goal, R.string.widget_steps_short))
            views.setTextColor(R.id.widget_goal_value, quietText)
        }
        return views
    }

    private fun value(goal: GoalToday, stepsRes: Int): String = when {
        goal.done -> resources.getString(R.string.widget_done)
        goal.target == 0 -> resources.getString(R.string.widget_to_do)
        goal.page == GoalPage.LEARNING ->
            resources.getString(R.string.movement_minutes_of, goal.amount, goal.target)
        else -> with(NumberFormat.getIntegerInstance()) {
            resources.getString(stepsRes, format(goal.amount), format(goal.target))
        }
    }

    /** A filled circle with a tick once done; until then the goal's icon in a ring of its progress. */
    private fun Canvas.badge(size: Float, goal: GoalToday) {
        if (goal.done) {
            drawCircle(size / 2, size / 2, size / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        } else {
            arc(size, size / 12, if (goal.target > 0) goal.amount.toFloat() / goal.target else 0f)
        }
        val icon = context.getDrawable(
            when {
                goal.done -> R.drawable.widget_check
                goal.page == GoalPage.MOVEMENT -> R.drawable.widget_movement
                goal.page == GoalPage.LEARNING -> R.drawable.widget_learning
                else -> R.drawable.widget_devotional
            }
        )?.mutate() ?: return
        val inset = (size * if (goal.done) 0.2f else 0.25f).toInt()
        icon.setTint(if (goal.done) colors.onPrimary.toArgb() else quietText)
        icon.setBounds(inset, inset, size.toInt() - inset, size.toInt() - inset)
        icon.draw(this)
    }

    /** The app's RingGauge. */
    private fun Canvas.arc(size: Float, stroke: Float, fraction: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = track
        }
        val edge = stroke / 2
        drawCircle(size / 2, size / 2, size / 2 - edge, paint)
        if (fraction <= 0f) return
        paint.color = accent
        drawArc(edge, edge, size - edge, size - edge, -90f, 360f * fraction.coerceAtMost(1f), false, paint)
    }

    private fun bitmap(sizeDp: Int, of: GoalToday? = null, draw: Canvas.(sizePx: Float) -> Unit): Bitmap =
        bitmaps.getOrPut(sizeDp to of) {
            val px = px(sizeDp)
            Bitmap.createBitmap(resources.displayMetrics, px, px, Bitmap.Config.ARGB_8888)
                .also { Canvas(it).draw(px.toFloat()) }
        }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun RemoteViews.show(id: Int, visible: Boolean) =
        setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

    private fun open(page: GoalPage?): PendingIntent = PendingIntent.getActivity(
        context, HOME_REQUEST + (page?.ordinal?.plus(1) ?: 0), GoalPage.intent(context, page),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private companion object {
        const val HOME_REQUEST = 7100
    }
}
