package com.infinicada.focuspocus.movement

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.infinicada.focuspocus.BuildConfig
import com.infinicada.focuspocus.Constants
import com.infinicada.focuspocus.EnforcementLog
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.GoalDayState
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.RestDays
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** How the movement goal stands, for the Well tab and Settings. */
data class MovementStatus(
    val connected: Boolean = false,
    val todayKey: String = "",
    val goalMetToday: Boolean = false,
    val restDayToday: Boolean = false,
    val progress: MovementProgress = MovementProgress(),
    val lastSuccessMillis: Long = 0L,
    val failure: GarminFailure? = null,
    val keyExpiresAtMillis: Long = 0L,
    val log: MovementLog = MovementLog(),
    val restDays: Set<String> = emptySet(),
    /** When the watch last sent its data to Garmin; 0 when not known. */
    val watchSyncedMillis: Long = 0L
) {
    fun dayState(dayKey: String, goal: MovementGoal): GoalDayState =
        log.state(dayKey, todayKey, goal, restDays, goalMetToday)

    fun streak(goal: MovementGoal): Int = log.streak(todayKey, goal, restDays, goalMetToday)

    /** Whole days until the key runs out, once that is close; 0 when it has. */
    fun keyDaysLeftIfSoon(now: Long): Int? {
        if (!connected || keyExpiresAtMillis <= 0L) return null
        val days = ((keyExpiresAtMillis - now) / DAY_MS).toInt().coerceAtLeast(0)
        return days.takeIf { keyExpiresAtMillis - now <= WARN_DAYS * DAY_MS }
    }

    companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
        const val WARN_DAYS = 7
    }
}

/** What prompted a check; each may ask Garmin only so often. */
enum class SyncReason(val minGapMillis: Long) {
    /** The service's minute tick, while the phone is in use. */
    BACKGROUND(15 * 60_000L),

    /** A Well app was opened. */
    OPENED(3 * 60_000L),

    /** The figures are on screen, so they are worth having even once the goal is met. */
    VIEWED(3 * 60_000L),

    /** The user asked. */
    ASKED(0L)
}

/**
 * Asks Garmin about today and tells the Well when the goal is met. A goal
 * counts as unmet until Garmin says otherwise, so being offline never helps;
 * once met it stays met for the day. From then on Garmin is only asked when
 * the user is looking, so the figures and the past weeks stay current.
 */
class MovementSync(
    private val prefs: SharedPreferences,
    private val store: MovementStore,
    private val client: GarminClient = GarminClient()
) {
    fun status(todayKey: String = DayKey.today()): MovementStatus {
        val gate = ManaWell.refillGate(prefs)
        return MovementStatus(
            connected = store.hasKey(),
            todayKey = todayKey,
            goalMetToday = gate.movementMetDate == todayKey,
            restDayToday = todayKey in gate.restDays,
            progress = store.progress(todayKey),
            lastSuccessMillis = store.lastSuccessMillis,
            failure = store.lastFailure,
            keyExpiresAtMillis = store.keyExpiresAtMillis,
            log = store.log(),
            restDays = gate.restDays,
            watchSyncedMillis = store.watchSyncedMillis
        )
    }

    fun isDue(reason: SyncReason, now: Long, todayKey: String): Boolean {
        if (!store.hasKey()) return false
        if (reason == SyncReason.ASKED) return true
        val unmet = ManaWell.refillGate(prefs, now).movementUnmetOn(todayKey)
        if (!unmet && reason != SyncReason.VIEWED) return false
        val sinceLast = now - store.lastAttemptMillis
        // A clock set back leaves the last attempt in the future: ask again.
        if (sinceLast < 0) return true
        val gap = when (store.lastFailure) {
            // Neither gets better by asking often.
            GarminFailure.KEY_REJECTED, GarminFailure.RATE_LIMITED -> REFUSED_GAP_MS
            else -> if (unmet) reason.minGapMillis else SETTLED_GAP_MS
        }
        return sinceLast >= gap
    }

    /** [run], if [reason] warrants a check now. */
    fun runIfDue(reason: SyncReason): Boolean {
        val due = isDue(reason, System.currentTimeMillis(), DayKey.today())
        if (due) run()
        return due
    }

    /**
     * Runs one check of today. Workouts are skipped once the steps meet the
     * goal, unless [everything] is wanted for display. Blocks on the network:
     * never call it on the main thread.
     */
    fun run(
        now: Long = System.currentTimeMillis(),
        todayKey: String = DayKey.today(),
        everything: Boolean = false
    ) {
        synchronized(LOCK) {
            val day = RestDays.parse(todayKey) ?: return
            store.recordAttempt(now)
            try {
                val key = store.apiKey() ?: throw GarminException(GarminFailure.KEY_REJECTED)
                withToken(key, now) { token ->
                    // Steps first and saved at once: trouble with the workouts
                    // must not lose a goal the steps have already met.
                    note(todayKey, steps = client.steps(token, day))
                    readSummary(token, todayKey, day)
                    if (everything || !metBy(store.progress(todayKey))) {
                        note(todayKey, workoutMinutes = workoutMinutes(token, todayKey, day))
                    }
                }
                store.recordSuccess(now)
            } catch (e: GarminException) {
                store.recordFailure(e.failure)
            } catch (e: Exception) {
                Log.e(TAG, "Movement check failed: ${e.javaClass.simpleName}")
                store.recordFailure(GarminFailure.UNEXPECTED)
            }
        }
    }

    /**
     * The step statistics can trail the day's summary, so both are read and
     * the higher count is kept. The summary is an extra: when only it can't be
     * read, the check goes on.
     */
    private fun readSummary(token: GarminToken, todayKey: String, day: LocalDate) {
        val summary = try {
            client.daySummary(token, day)
        } catch (e: GarminException) {
            if (e.failure != GarminFailure.UNEXPECTED) throw e
            return
        }
        note(todayKey, steps = summary.steps)
        if (summary.watchSyncedMillis > 0L) store.watchSyncedMillis = summary.watchSyncedMillis
    }

    /**
     * Reads the past weeks again when that is due: on a new day, after some
     * hours, or when asked ([force]). Trouble here is only reported when it
     * would also stop the next check of today. Blocks on the network.
     */
    fun runLog(
        now: Long = System.currentTimeMillis(),
        todayKey: String = DayKey.today(),
        force: Boolean = false
    ) {
        synchronized(LOCK) {
            val today = RestDays.parse(todayKey) ?: return
            // Today's check just failed; the same would happen here.
            if (!store.hasKey() || store.lastFailure != null) return
            val last = store.logCheckedMillis
            val fresh = last in (now - LOG_GAP_MS)..now && DayKey.of(last) == todayKey
            if (fresh && !force) return
            try {
                val key = store.apiKey() ?: return
                withToken(key, now) { token -> readLog(token, today, todayKey, now) }
            } catch (e: GarminException) {
                if (e.failure == GarminFailure.RATE_LIMITED || e.failure == GarminFailure.KEY_REJECTED) {
                    store.recordFailure(e.failure)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Past days not read: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun readLog(token: GarminToken, today: LocalDate, todayKey: String, now: Long) {
        val from = today.minusDays(MovementLog.FETCH_DAYS - 1L)
        val steps = client.stepsBetween(token, from, today).mapKeys { it.key.format(KEY) }
        val activities = client.activitiesBetween(token, from, today)

        val before = store.log()
        val manual = before.workouts.mapNotNull { w -> w.manual?.let { w.id to it } }.toMap() +
            store.checkedActivities(todayKey)
        val checked = manual.toMutableMap()
        val unknown = activities.map { it.id }.filter { it !in checked }
        unknown.take(MAX_LOG_LOOKUPS).forEach { id ->
            try {
                checked[id] = client.isManual(token, id)
            } catch (e: GarminException) {
                if (e.failure != GarminFailure.UNEXPECTED) throw e
            }
        }
        val workouts = activities.map {
            MovementWorkout(it.id, it.day.format(KEY), it.name, it.minutes.toInt(), checked[it.id])
        }
        val workoutMinutes = activities.filter { checked[it.id] == false }
            .groupBy { it.day.format(KEY) }
            .mapValues { (_, list) -> list.sumOf { it.minutes }.toInt() }

        val days = before.days.toMutableMap()
        for (dayKey in steps.keys + workoutMinutes.keys) {
            // Today is kept by note(), which also tells the Well.
            if (dayKey == todayKey) continue
            val known = days[dayKey] ?: MovementDay()
            days[dayKey] = known.copy(
                steps = maxOf(known.steps, steps[dayKey] ?: 0),
                workoutMinutes = maxOf(known.workoutMinutes, workoutMinutes[dayKey] ?: 0)
            )
        }
        val fromKey = from.format(KEY)
        store.saveLog(
            MovementLog(days, workouts + before.workouts.filter { it.dayKey < fromKey }).pruned(todayKey)
        )
        // More workouts than one round looks up: carry on at the next check.
        store.logCheckedMillis = if (unknown.size > MAX_LOG_LOOKUPS) 0L else now
        note(todayKey, steps = steps[todayKey] ?: 0, workoutMinutes = workoutMinutes[todayKey] ?: 0)
    }

    /** Judges today's saved figures against the goal, without asking Garmin. */
    fun applyKnownProgress(todayKey: String = DayKey.today()) = note(todayKey)

    private fun metBy(progress: MovementProgress): Boolean {
        val goal = ManaWell.refillGate(prefs).movement
        return goal.enabled && goal.isMetBy(progress.steps, progress.workoutMinutes)
    }

    /**
     * Keeps the day's best figures (they only grow; a dip is a partial
     * answer) and tells the Well if they meet the goal.
     */
    private fun note(todayKey: String, steps: Int = 0, workoutMinutes: Int = 0) {
        val before = store.progress(todayKey)
        val progress = MovementProgress(
            todayKey, maxOf(before.steps, steps), maxOf(before.workoutMinutes, workoutMinutes)
        )
        store.saveProgress(progress)
        val goal = ManaWell.refillGate(prefs).movement
        val met = metBy(progress)
        if (progress.steps > 0 || progress.workoutMinutes > 0) {
            val log = store.log()
            val day = MovementDay(
                steps = progress.steps,
                workoutMinutes = progress.workoutMinutes,
                goalSteps = if (goal.enabled) goal.steps else 0,
                goalWorkoutMinutes = if (goal.enabled) goal.workoutMinutes else 0,
                met = met || log.days[todayKey]?.met == true
            )
            if (log.days[todayKey] != day) {
                store.saveLog(log.copy(days = log.days + (todayKey to day)).pruned(todayKey))
            }
        }
        if (met && ManaWell.onMovementGoalMet(prefs, todayKey)) {
            EnforcementLog.record(prefs, EnforcementLog.CAT_PACT, "Movement goal met")
        }
    }

    /**
     * Minutes of recorded workouts. Whether one was typed in by hand takes a
     * request each, so an activity is looked up only once. One that can't be
     * looked up doesn't count yet and is tried again at the next check.
     */
    private fun workoutMinutes(token: GarminToken, todayKey: String, day: LocalDate): Int {
        val activities = client.activities(token, day)
        val checked = store.checkedActivities(todayKey).toMutableMap()
        activities.map { it.id }.filter { it !in checked }.take(MAX_LOOKUPS).forEach { id ->
            try {
                checked[id] = client.isManual(token, id)
                store.saveCheckedActivities(todayKey, checked)
            } catch (e: GarminException) {
                if (e.failure != GarminFailure.UNEXPECTED) throw e
            }
        }
        return activities.filter { checked[it.id] == false }.sumOf { it.minutes }.toInt()
    }

    /** Uses the saved token, and swaps the key for a new one when it is old or refused. */
    private fun <T> withToken(key: String, now: Long, block: (GarminToken) -> T): T {
        val saved = store.token()?.takeIf { it.expiresAtMillis - now > TOKEN_MARGIN_MS }
        if (saved != null) {
            try {
                return block(saved)
            } catch (e: GarminException) {
                if (e.failure != GarminFailure.KEY_REJECTED) throw e
                store.saveToken(null)
            }
        }
        val fresh = client.requestToken(key)
        store.saveToken(fresh)
        return block(fresh)
    }

    companion object {
        private const val TAG = "MovementSync"
        private const val REFUSED_GAP_MS = 60 * 60_000L
        private const val TOKEN_MARGIN_MS = 5 * 60_000L
        private const val MAX_LOOKUPS = 10

        /** With nothing waiting on the answer, looking at the figures asks less often. */
        private const val SETTLED_GAP_MS = 5 * 60_000L
        private const val LOG_GAP_MS = 6 * 60 * 60_000L
        private const val MAX_LOG_LOOKUPS = 30
        private val KEY: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

        private val LOCK = Any()
        private val running = AtomicBoolean(false)
        private val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "movement-sync").apply { isDaemon = true }
        }

        fun of(context: Context): MovementSync = MovementSync(
            context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE),
            MovementStore.of(context)
        )

        /** Checks in the background if one is due and none is running; [onDone] runs there too. */
        fun request(context: Context, reason: SyncReason, onDone: () -> Unit = {}) {
            if (!BuildConfig.GARMIN_GOAL) return
            val app = context.applicationContext
            if (!running.compareAndSet(false, true)) return
            try {
                executor.execute {
                    try {
                        if (of(app).runIfDue(reason)) onDone()
                    } catch (e: Exception) {
                        // The class only: a message could quote the request.
                        Log.e(TAG, "Movement check failed: ${e.javaClass.simpleName}")
                    } finally {
                        running.set(false)
                    }
                }
            } catch (e: Exception) {
                running.set(false)
                Log.e(TAG, "Movement check not started: ${e.javaClass.simpleName}")
            }
        }
    }
}
