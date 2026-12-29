package com.infinicada.focuspocus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.movement.MovementSync
import com.infinicada.focuspocus.movement.SyncReason
import com.infinicada.focuspocus.navigation.GoalPage
import kotlinx.serialization.encodeToString
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * One reminder a day for each goal that has a time set, and only while the
 * goal is still open; the weekly review's comes on Sundays. The shared alarm
 * ([RitualAlarmScheduler]) wakes the app for them.
 */
object GoalReminders {
    private const val TAG = "GoalReminders"
    private const val CHANNEL_ID = "focus_pocus_goals"
    private const val FIRST_NOTIFICATION_ID = 9010

    /** How long a reminder waits for fresh figures from Garmin. */
    private const val GARMIN_WAIT_SECONDS = 8L

    private val DAY: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "goal-reminders").apply { isDaemon = true }
    }
    private val garminExecutor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "goal-reminders-garmin").apply { isDaemon = true }
    }

    /** The time offered when a reminder is first turned on, in minutes since midnight. */
    fun suggestedMinute(page: GoalPage): Int = when (page) {
        GoalPage.DEVOTIONAL -> 7 * 60
        // Early enough to still go for a walk.
        GoalPage.MOVEMENT -> 16 * 60
        GoalPage.LEARNING -> 19 * 60
        GoalPage.REVIEW -> 18 * 60
    }

    /** Minutes since midnight for each reminder that is on. */
    fun times(prefs: SharedPreferences): Map<GoalPage, Int> =
        read<Int>(prefs, Constants.PrefsKeys.GOAL_REMINDERS).filterValues { it in 0 until 24 * 60 }

    /**
     * Sets [page]'s time, or turns its reminder off with null. A time already
     * past today starts tomorrow; a later one can still remind today.
     */
    @Synchronized
    fun set(
        prefs: SharedPreferences,
        page: GoalPage,
        minute: Int?,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        val times = times(prefs)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val past = minute != null && instant(today, minute, zone) <= now
        write(prefs, Constants.PrefsKeys.GOAL_REMINDERS, if (minute == null) times - page else times + (page to minute))
        val shown = shown(prefs)
        write(
            prefs, Constants.PrefsKeys.GOAL_REMINDERS_SHOWN,
            if (past) shown + (page to today.format(DAY)) else shown - page
        )
    }

    /** When the next reminder is due; right away for one that was missed today. */
    fun nextDueMillis(
        prefs: SharedPreferences,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val shown = shown(prefs)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return times(prefs).map { (page, minute) ->
            val from = if (shown[page] == today.format(DAY)) today.plusDays(1) else today
            val day = if (page == GoalPage.REVIEW) {
                from.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            } else from
            instant(day, minute, zone).coerceAtLeast(now + 1_000L)
        }.minOrNull()
    }

    /** The reminders due by [now], each handed out once a day. */
    @Synchronized
    internal fun takeDue(
        prefs: SharedPreferences,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Set<GoalPage> {
        val times = times(prefs)
        if (times.isEmpty()) return emptySet()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val key = today.format(DAY)
        val shown = shown(prefs)
        val due = times.filter { (page, minute) ->
            shown[page] != key && instant(today, minute, zone) <= now &&
                (page != GoalPage.REVIEW || today.dayOfWeek == DayOfWeek.SUNDAY)
        }.keys
        if (due.isNotEmpty()) {
            write(prefs, Constants.PrefsKeys.GOAL_REMINDERS_SHOWN, shown + due.associateWith { key })
        }
        return due
    }

    /**
     * Posts the reminders that are due. Reading the figures leaves this
     * thread; [onDone] is always called, there or here.
     */
    fun fireDue(context: Context, onDone: () -> Unit = {}) {
        val app = context.applicationContext
        var handedOver = false
        try {
            val prefs = app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            val due = takeDue(prefs, System.currentTimeMillis())
            if (due.isNotEmpty()) {
                executor.execute {
                    try {
                        refresh(app, prefs, due)
                        post(app, prefs, due)
                    } catch (e: Exception) {
                        Log.e(TAG, "Reminder not posted", e)
                    } finally {
                        onDone()
                    }
                }
                handedOver = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Reminders not checked", e)
        }
        if (!handedOver) onDone()
    }

    /** Takes away reminders for goals that have been met since. */
    fun clearDone(context: Context) {
        try {
            val nm = manager(context) ?: return
            val showing = nm.activeNotifications.map { it.id }
            val pages = GoalPage.entries.filter { notificationId(it) in showing }
            if (pages.isEmpty()) return
            val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            val open = openPages(context, prefs)
            pages.filter { it !in open }.forEach { nm.cancel(notificationId(it)) }
        } catch (e: Exception) {
            Log.e(TAG, "Reminders not cleared", e)
        }
    }

    fun createChannel(context: Context) {
        try {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.reminder_channel_desc) }
            manager(context)?.createNotificationChannel(channel)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create the reminder channel", e)
        }
    }

    /** False when the system would swallow every reminder. */
    fun canPost(context: Context): Boolean {
        val nm = manager(context) ?: return false
        return nm.areNotificationsEnabled() &&
            nm.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun refresh(context: Context, prefs: SharedPreferences, due: Set<GoalPage>) {
        if (GoalPage.LEARNING in due) Learning.measure(context, prefs)
        if (GoalPage.MOVEMENT in due && BuildConfig.GARMIN_GOAL) {
            val check = garminExecutor.submit { MovementSync.of(context).runIfDue(SyncReason.VIEWED) }
            try {
                check.get(GARMIN_WAIT_SECONDS, TimeUnit.SECONDS)
            } catch (e: Exception) {
                // No answer in time: remind with the last known figures.
                Log.w(TAG, "No fresh figures: ${e.javaClass.simpleName}")
            }
        }
    }

    /** The goals still to do today, and the review while this week's is. */
    private fun openPages(context: Context, prefs: SharedPreferences): Map<GoalPage, GoalToday?> =
        readGoalsToday(context, prefs).filterNot { it.done }.associateBy { it.page } +
            if (WeeklyReviews.status(prefs).plan == null) mapOf(GoalPage.REVIEW to null) else emptyMap()

    private fun post(context: Context, prefs: SharedPreferences, due: Set<GoalPage>) {
        val nm = manager(context) ?: return
        if (!canPost(context)) return
        val open = openPages(context, prefs)
        due.filter { it in open }.forEach { page ->
            val tap = PendingIntent.getActivity(
                context, notificationId(page),
                (if (page == GoalPage.LEARNING) learningApp(context, prefs) else null)
                    ?: GoalPage.intent(context, page),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            nm.notify(
                notificationId(page),
                Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.mipmap.fplogo_round)
                    .setContentTitle(title(context, page))
                    .setContentText(text(context, prefs, page, open[page]))
                    .setContentIntent(tap)
                    .setAutoCancel(true)
                    .build()
            )
        }
    }

    private fun title(context: Context, page: GoalPage): String = context.getString(
        when (page) {
            GoalPage.MOVEMENT -> R.string.reminder_movement_title
            GoalPage.LEARNING -> R.string.reminder_learning_title
            GoalPage.DEVOTIONAL -> R.string.reminder_devotional_title
            GoalPage.REVIEW -> R.string.review_title
        }
    )

    private fun text(context: Context, prefs: SharedPreferences, page: GoalPage, goal: GoalToday?): String {
        val left = goal?.let { (it.target - it.amount).coerceAtLeast(0) } ?: 0
        return when (page) {
            GoalPage.MOVEMENT -> context.getString(
                R.string.reminder_movement_text,
                NumberFormat.getIntegerInstance().format(left),
                ManaWell.refillGate(prefs).movement.workoutMinutes
            )
            GoalPage.LEARNING -> context.getString(R.string.learning_to_go, left)
            GoalPage.DEVOTIONAL -> context.getString(R.string.devotional_question)
            GoalPage.REVIEW -> context.getString(R.string.review_invite)
        }
    }

    /** Straight into the app that counts, when there is just one to choose. */
    private fun learningApp(context: Context, prefs: SharedPreferences) =
        ManaWell.refillGate(prefs).learning.packages.singleOrNull()
            ?.let { context.packageManager.getLaunchIntentForPackage(it) }

    private fun instant(day: LocalDate, minute: Int, zone: ZoneId): Long =
        day.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

    private fun notificationId(page: GoalPage): Int = FIRST_NOTIFICATION_ID + page.ordinal

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun shown(prefs: SharedPreferences): Map<GoalPage, String> =
        read(prefs, Constants.PrefsKeys.GOAL_REMINDERS_SHOWN)

    /** Stored by name, so a page this version doesn't know is skipped. */
    private inline fun <reified T> read(prefs: SharedPreferences, key: String): Map<GoalPage, T> {
        val stored = prefs.getString(key, null)
            ?.let { runCatching { AppJson.json.decodeFromString<Map<String, T>>(it) }.getOrNull() }
            ?: return emptyMap()
        return GoalPage.entries.mapNotNull { page -> stored[page.name]?.let { page to it } }.toMap()
    }

    private inline fun <reified T> write(prefs: SharedPreferences, key: String, value: Map<GoalPage, T>) =
        prefs.edit { putString(key, AppJson.json.encodeToString(value.mapKeys { it.key.name })) }
}
