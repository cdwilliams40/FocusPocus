package com.infinicada.focuspocus

/**
 * App-wide constants to ensure consistency across components.
 */
object Constants {
    // SharedPreferences file name
    const val PREFS_NAME = "FocusPocus"

    // SharedPreferences keys
    object PrefsKeys {
        const val MANUAL_FOCUS_MODE = "manualFocusMode"
        const val ACTIVE_BLOCKERS = "activeBlockers"
        const val ACTIVE_SCHEDULE_ID = "activeScheduleId"
        // The talisman whose tap started the running session, if one did
        const val ACTIVE_TALISMAN_ID = "activeTalismanId"
        const val IS_ON_BREAK = "isOnBreak"
        const val BREAKS_USED_THIS_SESSION = "breaksUsedThisSession"
        const val BREAK_TIME_REMAINING = "breakTimeRemaining"
        const val FOCUS_DURATION_MINUTES = "focusDurationMinutes"
        const val FOCUS_TIME_REMAINING = "focusTimeRemaining"
        const val FOCUS_END_TIME_MILLIS = "focusEndTimeMillis"
        // Wall-clock end of the active schedule's window, snapshotted at activation.
        // Caps how much focus time a ritual session can be credited with if the
        // service was dead when the window ended (SessionRecorder.record).
        const val SCHEDULE_END_TIME_MILLIS = "scheduleEndTimeMillis"
        // Rituals ended before their window closed (schedule id -> the epoch
        // millis that window ends). Until then nothing restarts them.
        const val DISMISSED_RITUALS = "dismissedRituals"
        const val SESSION_BREAKS_ENABLED = "sessionBreaksEnabled"
        // Remembered hand-made setup on the Focus tab — kept separate from the
        // running session's keys so rituals, talismans, and session stops never
        // wipe the user's preferred manual setup.
        const val LAST_MANUAL_BLOCKERS = "lastManualBlockers"
        const val LAST_MANUAL_DURATION_MINUTES = "lastManualDurationMinutes"
        const val LAST_MANUAL_BREAKS_ENABLED = "lastManualBreaksEnabled"
        // DND restoration bookkeeping (device-local)
        const val DND_ENABLED_BY_APP = "dndEnabledByApp"
        const val DND_PREVIOUS_FILTER = "dndPreviousFilter"
        const val MUTE_BLOCKED_NOTIFICATIONS = "muteBlockedNotifications"
        const val BREAK_DURATION_MINUTES = "breakDurationMinutes"
        const val BREAK_END_TIME_MILLIS = "breakEndTimeMillis"
        // Wall-clock start of the running break, and break time already spent
        // this session — subtracted from the recorded focus duration (BreakClock).
        const val BREAK_START_TIME_MILLIS = "breakStartTimeMillis"
        const val SESSION_BREAK_MILLIS = "sessionBreakMillis"
        const val MAX_BREAKS_PER_SESSION = "maxBreaksPerSession"

        // Auto-break (Pomodoro) keys
        const val AUTO_BREAK_ENABLED = "autoBreakEnabled"
        const val AUTO_BREAK_INTERVAL_MINUTES = "autoBreakIntervalMinutes"
        // Wall-clock start of the current uninterrupted focus stretch
        // (set at session start and whenever a break ends)
        const val FOCUS_SEGMENT_START_MILLIS = "focusSegmentStartMillis"
        const val THEME_MODE = "themeMode"
        const val COLOR_THEME = "colorTheme"
        const val HIDE_STOP_BUTTON = "hideStopButton"

        // Emergency break keys
        const val LAST_EMERGENCY_BREAK_MILLIS = "lastEmergencyBreakMillis"
        const val EMERGENCY_BREAK_CADENCE_WEEKS = "emergencyBreakCadenceWeeks"

        // Session history keys
        const val FOCUS_SESSIONS = "focusSessions"
        const val LONGEST_STREAK = "longestStreak"
        const val SESSION_START_TIME = "sessionStartTime"

        // Data storage keys
        const val NAMED_TAGS = "namedTags"
        const val BLOCKER_LISTS = "blockerLists"
        const val SCHEDULES = "schedules"

        // NFC lock mode
        const val NFC_LOCK_MODE = "nfcLockMode"

        // Device owner: suspend (grey out) blocked apps during focus sessions
        const val DEVICE_OWNER_ENFORCEMENT = "deviceOwnerEnforcement"
        // Device owner: also suspend pact-gated apps whenever no allowance runs,
        // so they stay greyed out (and out of launcher suggestions) at all times
        const val DEVICE_OWNER_SUSPEND_PACTS = "deviceOwnerSuspendPacts"
        // Packages currently suspended by us, so they can be unsuspended later
        const val DEVICE_OWNER_SUSPENDED_PACKAGES = "deviceOwnerSuspendedPackages"
        // Epoch millis of the pending Warden-removal request; 0/absent = none.
        // Removal only unlocks DeviceOwnerManager.REMOVAL_COOLDOWN_MS later.
        const val WARDEN_REMOVAL_REQUEST_MILLIS = "wardenRemovalRequestMillis"

        // Active pact allowances (packageName -> allowance expiry epoch millis)
        const val PACT_ALLOWANCES = "pactAllowances"
        // When each running pact began (packageName -> epoch millis), to size the cooldown
        const val PACT_STARTS = "pactStarts"
        // Per-app cooldowns (packageName -> epoch millis): after a pact ends,
        // no new pact for that app for as long as the pact was in use
        const val PACT_COOLDOWNS = "pactCooldowns"
        // Draw rate each running pact was paid at (packageName -> percent), for refunds
        const val PACT_RATES = "pactRates"
        // Well app groups (limit/WellGroups.kt): shared cooldown and draw rate
        const val WELL_GROUPS = "wellGroups"
        // Queued group changes that loosen the Well (applied 24 h after the request)
        const val WELL_GROUP_CHANGES = "wellGroupChanges"

        // Per-day open/reflex-open counters for tracked apps
        const val APP_OPEN_STATS = "appOpenStats"

        // Apps behind the Mana Well (limit/WellApps.kt), and queued removals
        // from that list (package -> epoch millis it comes off, 24 h after
        // the request)
        const val WELL_APPS = "wellApps"
        const val WELL_APP_REMOVALS = "wellAppRemovals"


        // Block events for statistics
        const val BLOCK_EVENTS = "blockEvents"

        // Onboarding
        const val ONBOARDING_COMPLETED = "onboardingCompleted"
        const val ONBOARDING_VERSION = "onboardingVersion"

        // One-time "Pacts are now your home screen" note for users updating in
        const val PACTS_HOME_INTRO_SHOWN = "pactsHomeIntroShown"

        // Crash report consent; the names date from when it covered analytics too
        const val ANALYTICS_CONSENT = "analyticsConsent"
        const val ANALYTICS_CONSENT_SHOWN = "analyticsConsentShown"

        // Insights
        const val INSIGHTS_TIME_RANGE = "insightsTimeRange"

        // Stored-data schema version, advanced by Migrations
        const val SCHEMA_VERSION = "schemaVersion"

        // Progression (mana, trials)
        const val PROGRESSION_ENABLED = "progressionEnabled"
        const val PROGRESSION_INTRO_SHOWN = "progressionIntroShown"
        const val MANA_BALANCE = "manaBalance"
        const val MANA_LIFETIME_EARNED = "manaLifetimeEarned"
        const val MANA_LEDGER = "manaLedger"
        const val TRIALS = "trials"
        const val EXTRA_BREAK_TOKENS = "extraBreakTokens"
        const val TRIAL_ALERTS_ENABLED = "trialAlertsEnabled"
        // Apps whose use earns mana (JSON list of package names)
        const val PRODUCTIVE_APPS = "productiveApps"
        // Per-day history ("yyyyMMdd" -> record) of mana and of the Well
        const val MANA_HISTORY = "manaHistory"
        const val WELL_HISTORY = "wellHistory"
        // Snapshot of the usage-stats permission, refreshed whenever a Context is
        // available, so Context-free code (SessionRecorder's award path) can gate
        // usage-dependent trial templates deterministically.
        const val USAGE_PERMISSION_SNAPSHOT = "usagePermissionSnapshot"

        // Mana Well: one slowly refilling pool of minutes shared by every
        // Well app (limit/ManaWell.kt).
        const val WELL_ENABLED = "wellEnabled"
        const val WELL_CAPACITY_MINUTES = "wellCapacityMinutes"
        // Real minutes per Well minute; 0 = no passive refill.
        const val WELL_REFILL_INTERVAL_MINUTES = "wellRefillIntervalMinutes"
        // The pool itself: its level, and the instant that level was written.
        const val WELL_LEVEL_MILLIS = "wellLevelMillis"
        const val WELL_UPDATED_AT_MILLIS = "wellUpdatedAtMillis"
        // Net time drawn today ("yyyyMMdd" + millis), for the dashboard.
        const val WELL_DRAWN_DATE = "wellDrawnDate"
        const val WELL_DRAWN_MILLIS = "wellDrawnMillis"
        // A queued loosening of the Well's terms; applies-at 0/absent = none.
        const val WELL_PENDING_APPLIES_AT_MILLIS = "wellPendingAppliesAtMillis"
        const val WELL_PENDING_ENABLED = "wellPendingEnabled"
        const val WELL_PENDING_CAPACITY_MINUTES = "wellPendingCapacityMinutes"
        const val WELL_PENDING_REFILL_INTERVAL_MINUTES = "wellPendingRefillIntervalMinutes"

        // Quiet Well hours & morning focus refill gate ("No Morning Windfall")
        const val WELL_QUIET_HOURS_ENABLED = "wellQuietHoursEnabled"
        const val WELL_QUIET_START_MINUTE = "wellQuietStartMinute"
        const val WELL_QUIET_END_MINUTE = "wellQuietEndMinute"
        const val WELL_MORNING_FOCUS_REQUIRED = "wellMorningFocusRequired"
        const val WELL_MORNING_FOCUS_MINUTES = "wellMorningFocusMinutes"
        const val WELL_MORNING_UNLOCK_DATE = "wellMorningUnlockDate"
        // A queued loosening of the refill gate; applies-at 0/absent = none.
        const val WELL_GATE_PENDING_APPLIES_AT_MILLIS = "wellGatePendingAppliesAtMillis"
        const val WELL_GATE_PENDING_QUIET_HOURS_ENABLED = "wellGatePendingQuietHoursEnabled"
        const val WELL_GATE_PENDING_QUIET_START_MINUTE = "wellGatePendingQuietStartMinute"
        const val WELL_GATE_PENDING_QUIET_END_MINUTE = "wellGatePendingQuietEndMinute"
        const val WELL_GATE_PENDING_MORNING_FOCUS_REQUIRED = "wellGatePendingMorningFocusRequired"
        const val WELL_GATE_PENDING_MORNING_FOCUS_MINUTES = "wellGatePendingMorningFocusMinutes"
        const val WELL_GATE_PENDING_MOVEMENT_ENABLED = "wellGatePendingMovementEnabled"
        const val WELL_GATE_PENDING_MOVEMENT_STEPS = "wellGatePendingMovementSteps"
        const val WELL_GATE_PENDING_MOVEMENT_WORKOUT_MINUTES = "wellGatePendingMovementWorkoutMinutes"
        const val WELL_GATE_PENDING_MOVEMENT_STRICT = "wellGatePendingMovementStrict"
        const val WELL_GATE_PENDING_LEARNING_ENABLED = "wellGatePendingLearningEnabled"
        const val WELL_GATE_PENDING_LEARNING_MINUTES = "wellGatePendingLearningMinutes"
        const val WELL_GATE_PENDING_LEARNING_APPS = "wellGatePendingLearningApps"
        const val WELL_GATE_PENDING_LEARNING_STRICT = "wellGatePendingLearningStrict"

        // Movement goal: refill is slowed or paused until the day meets it.
        // The Garmin key and progress live in their own file (movement/).
        const val WELL_MOVEMENT_ENABLED = "wellMovementEnabled"
        const val WELL_MOVEMENT_STEPS = "wellMovementSteps"
        const val WELL_MOVEMENT_WORKOUT_MINUTES = "wellMovementWorkoutMinutes"
        const val WELL_MOVEMENT_STRICT = "wellMovementStrict"
        // Day the goal was last met, and planned rest days ("yyyyMMdd", comma-separated)
        const val WELL_MOVEMENT_MET_DATE = "wellMovementMetDate"
        const val WELL_MOVEMENT_REST_DAYS = "wellMovementRestDays"

        // Learning goal: the same brake, met by minutes in the chosen apps (comma-separated).
        // The rest days above apply to it too.
        const val WELL_LEARNING_ENABLED = "wellLearningEnabled"
        const val WELL_LEARNING_MINUTES = "wellLearningMinutes"
        const val WELL_LEARNING_APPS = "wellLearningApps"
        const val WELL_LEARNING_STRICT = "wellLearningStrict"
        const val WELL_LEARNING_MET_DATE = "wellLearningMetDate"
        // Minutes per day (yyyyMMdd -> LearningDay)
        const val LEARNING_HISTORY = "learningHistory"

        // Daily devotional card; the journal has its own file (DevotionalStore)
        const val DEVOTIONAL_ENABLED = "devotionalEnabled"
        // In the morning, limited apps wait for the day's entry (DevotionalFirst)
        const val DEVOTIONAL_FIRST_ENABLED = "devotionalFirstEnabled"

        // Goal page name -> minutes since midnight, and -> day it was last handled (GoalReminders)
        const val GOAL_REMINDERS = "goalReminders"
        const val GOAL_REMINDERS_SHOWN = "goalRemindersShown"

        // Sunday (yyyyMMdd) -> what the user decided to change (WeeklyReviews)
        const val WEEKLY_PLANS = "weeklyPlans"

        // Planned ritual exceptions (scheduleId -> list of yyyyMMdd skipped dates, requested >=24h ahead)
        const val RITUAL_EXCEPTIONS = "ritualExceptions"

        // Local enforcement diagnostics ring buffer (device-local)
        const val ENFORCEMENT_LOG = "enforcementLog"

        // Automatic SAF folder backup settings (device-local)
        const val AUTO_BACKUP_TREE_URI = "autoBackupTreeUri"
        const val AUTO_BACKUP_CADENCE = "autoBackupCadence"
        const val AUTO_BACKUP_LAST_MILLIS = "autoBackupLastMillis"
        // Last failed automatic attempt; retries back off from it.
        const val AUTO_BACKUP_LAST_FAILURE_MILLIS = "autoBackupLastFailureMillis"
    }

    // List size limits
    const val MAX_NAMED_TAGS = 100
    const val MAX_BLOCKERS = 50
    const val MAX_SCHEDULES = 50
    const val MAX_APPS_PER_BLOCKER = 500
    const val MAX_BLOCK_EVENTS = 1000
    const val MAX_MANA_LEDGER = 300

    // Notification channels
    const val RITUALS_CHANNEL_ID = "focus_pocus_rituals"
    const val PROGRESSION_CHANNEL_ID = "focus_pocus_progression"
    const val FOCUS_SESSION_CHANNEL_ID = "focus_pocus_focus_session"
    const val PACT_CHANNEL_ID = "focus_pocus_pacts"
    const val PROTECTION_ALERT_CHANNEL_ID = "focus_pocus_protection_alerts"

    // Notification IDs
    const val FOCUS_SESSION_NOTIFICATION_ID = 9001
    const val TRIAL_COMPLETION_NOTIFICATION_ID = 9002
    const val SESSION_COUNTDOWN_NOTIFICATION_ID = 9004
    const val PACT_NOTIFICATION_ID = 9005
    const val PROTECTION_ALERT_NOTIFICATION_ID = 9006
}
