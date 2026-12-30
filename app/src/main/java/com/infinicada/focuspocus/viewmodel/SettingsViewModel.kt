package com.infinicada.focuspocus.viewmodel

import android.app.Application
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.infinicada.focuspocus.BackupCodec
import com.infinicada.focuspocus.BuildConfig
import com.infinicada.focuspocus.Constants
import com.infinicada.focuspocus.DeviceOwnerManager
import com.infinicada.focuspocus.DevotionalEntry
import com.infinicada.focuspocus.DevotionalStatus
import com.infinicada.focuspocus.DevotionalStore
import com.infinicada.focuspocus.FocusPocusApplication
import com.infinicada.focuspocus.GoalReminders
import com.infinicada.focuspocus.Learning
import com.infinicada.focuspocus.LearningStatus
import com.infinicada.focuspocus.TodayWidget
import com.infinicada.focuspocus.WeeklyReviewStatus
import com.infinicada.focuspocus.WeeklyReviews
import com.infinicada.focuspocus.navigation.GoalPage
import com.infinicada.focuspocus.Progression
import com.infinicada.focuspocus.SessionManager
import com.infinicada.focuspocus.data.SettingsRepository
import com.infinicada.focuspocus.limit.DayKey
import com.infinicada.focuspocus.limit.LearningGoal
import com.infinicada.focuspocus.limit.ManaWell
import com.infinicada.focuspocus.limit.MovementGoal
import com.infinicada.focuspocus.limit.WellSettings
import com.infinicada.focuspocus.limit.WellSettingsState
import com.infinicada.focuspocus.movement.GarminClient
import com.infinicada.focuspocus.movement.MovementStatus
import com.infinicada.focuspocus.movement.MovementStore
import com.infinicada.focuspocus.movement.MovementSync
import com.infinicada.focuspocus.movement.SyncReason
import com.infinicada.focuspocus.ui.theme.ColorTheme
import com.infinicada.focuspocus.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo: SettingsRepository =
        (application as FocusPocusApplication).container.settings

    private val appPrefs = application.getSharedPreferences(
        Constants.PREFS_NAME, android.content.Context.MODE_PRIVATE
    )

    private val _themeMode = MutableStateFlow(repo.getThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _colorTheme = MutableStateFlow(repo.getColorTheme())
    val colorTheme: StateFlow<ColorTheme> = _colorTheme.asStateFlow()

    private val _breakDurationMinutes = MutableStateFlow(repo.getBreakDurationMinutes())
    val breakDurationMinutes: StateFlow<Int> = _breakDurationMinutes.asStateFlow()

    private val _maxBreaksPerSession = MutableStateFlow(repo.getMaxBreaksPerSession())
    val maxBreaksPerSession: StateFlow<Int> = _maxBreaksPerSession.asStateFlow()

    private val _emergencyBreakCadenceWeeks = MutableStateFlow(repo.getEmergencyBreakCadenceWeeks())
    val emergencyBreakCadenceWeeks: StateFlow<Int> = _emergencyBreakCadenceWeeks.asStateFlow()

    private val _autoBreakEnabled = MutableStateFlow(repo.getAutoBreakEnabled())
    val autoBreakEnabled: StateFlow<Boolean> = _autoBreakEnabled.asStateFlow()

    private val _autoBreakIntervalMinutes = MutableStateFlow(repo.getAutoBreakIntervalMinutes())
    val autoBreakIntervalMinutes: StateFlow<Int> = _autoBreakIntervalMinutes.asStateFlow()

    private val _hideStopButton = MutableStateFlow(repo.getHideStopButton())
    val hideStopButton: StateFlow<Boolean> = _hideStopButton.asStateFlow()

    private val _muteBlockedNotifications = MutableStateFlow(repo.getMuteBlockedNotifications())
    val muteBlockedNotifications: StateFlow<Boolean> = _muteBlockedNotifications.asStateFlow()

    private val _nfcLockMode = MutableStateFlow(repo.getNfcLockMode())
    val nfcLockMode: StateFlow<Boolean> = _nfcLockMode.asStateFlow()

    private val _isDeviceOwner = MutableStateFlow(DeviceOwnerManager.isDeviceOwner(application))
    val isDeviceOwner: StateFlow<Boolean> = _isDeviceOwner.asStateFlow()

    private val _deviceOwnerEnforcement = MutableStateFlow(repo.getDeviceOwnerEnforcement())
    val deviceOwnerEnforcement: StateFlow<Boolean> = _deviceOwnerEnforcement.asStateFlow()

    private val _deviceOwnerSuspendPacts = MutableStateFlow(repo.getDeviceOwnerSuspendPacts())
    val deviceOwnerSuspendPacts: StateFlow<Boolean> = _deviceOwnerSuspendPacts.asStateFlow()

    // Epoch millis of the pending Warden-removal request (0 = none). Removal
    // itself only unlocks DeviceOwnerManager.REMOVAL_COOLDOWN_MS later.
    private val _wardenRemovalRequestMillis = MutableStateFlow(repo.getWardenRemovalRequestMillis())
    val wardenRemovalRequestMillis: StateFlow<Long> = _wardenRemovalRequestMillis.asStateFlow()

    private val _analyticsConsent = MutableStateFlow(repo.getAnalyticsConsent())
    val analyticsConsent: StateFlow<Boolean> = _analyticsConsent.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(repo.isOnboardingCompleted())
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _showAnalyticsConsentDialog = MutableStateFlow(
        repo.isOnboardingCompleted() && !repo.isAnalyticsConsentShown()
    )
    val showAnalyticsConsentDialog: StateFlow<Boolean> = _showAnalyticsConsentDialog.asStateFlow()

    private val _progressionEnabled = MutableStateFlow(repo.getProgressionEnabled())
    val progressionEnabled: StateFlow<Boolean> = _progressionEnabled.asStateFlow()


    private val _trialAlertsEnabled = MutableStateFlow(repo.getTrialAlertsEnabled())
    val trialAlertsEnabled: StateFlow<Boolean> = _trialAlertsEnabled.asStateFlow()

    // The Mana Well's enforced terms plus any loosening still cooling off.
    private val _wellSettingsState = MutableStateFlow(ManaWell.settingsState(appPrefs))
    val wellSettingsState: StateFlow<WellSettingsState> = _wellSettingsState.asStateFlow()

    // Quiet Well hours & morning focus refill gate ("No Morning Windfall")
    private val _wellRefillGate = MutableStateFlow(ManaWell.refillGateState(appPrefs))
    val wellRefillGate: StateFlow<com.infinicada.focuspocus.limit.WellGateState> = _wellRefillGate.asStateFlow()

    // Movement goal: where today stands. Its terms are part of the refill gate.
    private val movementStore = MovementStore.of(application)
    private val movementSync = MovementSync(appPrefs, movementStore)
    private val _movementStatus = MutableStateFlow(movementSync.status())
    val movementStatus: StateFlow<MovementStatus> = _movementStatus.asStateFlow()

    private val _learningStatus = MutableStateFlow(Learning.status(appPrefs))
    val learningStatus: StateFlow<LearningStatus> = _learningStatus.asStateFlow()

    private val devotionalStore = DevotionalStore.of(application)
    private val _devotionalStatus = MutableStateFlow(readDevotional())
    val devotionalStatus: StateFlow<DevotionalStatus> = _devotionalStatus.asStateFlow()
    private val _reviewStatus = MutableStateFlow(WeeklyReviews.status(appPrefs))
    val reviewStatus: StateFlow<WeeklyReviewStatus> = _reviewStatus.asStateFlow()

    /** Minutes since midnight for each reminder that is on. */
    private val _reminders = MutableStateFlow(GoalReminders.times(appPrefs))
    val reminders: StateFlow<Map<GoalPage, Int>> = _reminders.asStateFlow()
    private val _movementChecking = MutableStateFlow(false)
    val movementChecking: StateFlow<Boolean> = _movementChecking.asStateFlow()

    // Automatic SAF folder backup state
    private val _autoBackupState = MutableStateFlow(com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs))
    val autoBackupState: StateFlow<com.infinicada.focuspocus.AutoBackupState> = _autoBackupState.asStateFlow()

    // One-time "focusing now earns mana" intro for existing users (the
    // analytics-consent dialog pattern). New users learn about it organically;
    // the flag is set on onboarding completion too.
    private val _showProgressionIntroDialog = MutableStateFlow(
        repo.isOnboardingCompleted() && !repo.isProgressionIntroShown() && repo.getProgressionEnabled()
    )
    val showProgressionIntroDialog: StateFlow<Boolean> = _showProgressionIntroDialog.asStateFlow()

    // One-time "Pacts are now your home screen" note, same pattern: only users
    // who finished onboarding before this version ever see it — fresh installs
    // land on the dashboard as the natural end of onboarding.
    private val _showPactsHomeIntroDialog = MutableStateFlow(
        repo.isOnboardingCompleted() && !repo.isPactsHomeIntroShown()
    )
    val showPactsHomeIntroDialog: StateFlow<Boolean> = _showPactsHomeIntroDialog.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        repo.setThemeMode(mode)
        TodayWidget.refresh(getApplication())
    }

    fun setColorTheme(theme: ColorTheme) {
        _colorTheme.value = theme
        repo.setColorTheme(theme)
        TodayWidget.refresh(getApplication())
    }

    fun setBreakDuration(minutes: Int) {
        _breakDurationMinutes.value = minutes
        repo.setBreakDurationMinutes(minutes)
    }

    fun setMaxBreaks(max: Int) {
        _maxBreaksPerSession.value = max
        repo.setMaxBreaksPerSession(max)
    }

    fun setEmergencyBreakCadence(weeks: Int) {
        _emergencyBreakCadenceWeeks.value = weeks
        repo.setEmergencyBreakCadenceWeeks(weeks)
    }

    fun setAutoBreakEnabled(enabled: Boolean) {
        _autoBreakEnabled.value = enabled
        repo.setAutoBreakEnabled(enabled)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    fun setAutoBreakInterval(minutes: Int) {
        _autoBreakIntervalMinutes.value = minutes
        repo.setAutoBreakIntervalMinutes(minutes)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    fun setHideStopButton(enabled: Boolean) {
        _hideStopButton.value = enabled
        repo.setHideStopButton(enabled)
    }

    fun setMuteNotifications(enabled: Boolean) {
        _muteBlockedNotifications.value = enabled
        repo.setMuteBlockedNotifications(enabled)
    }

    fun setNfcLockMode(enabled: Boolean) {
        _nfcLockMode.value = enabled
        repo.setNfcLockMode(enabled)
    }

    fun refreshDeviceOwnerState() {
        _isDeviceOwner.value = DeviceOwnerManager.isDeviceOwner(getApplication())
        // The moment we learn we're device owner (e.g. right after the adb
        // command), lock down uninstall — don't wait for the next app start.
        if (_isDeviceOwner.value) {
            DeviceOwnerManager.applySelfProtection(getApplication())
        } else if (_wardenRemovalRequestMillis.value != 0L) {
            // Warden left some other way (test-only builds allow adb removal);
            // drop the stale request so re-provisioning starts a clean slate.
            repo.clearWardenRemovalRequest()
            _wardenRemovalRequestMillis.value = 0L
        }
    }

    /** Starts the 24-hour cooling-off period before Warden Mode can be removed. */
    fun requestWardenRemoval() {
        val now = System.currentTimeMillis()
        repo.setWardenRemovalRequestMillis(now)
        _wardenRemovalRequestMillis.value = now
    }

    /** Withdraws a pending removal request — the protective, always-available path. */
    fun cancelWardenRemoval() {
        repo.clearWardenRemovalRequest()
        _wardenRemovalRequestMillis.value = 0L
    }

    fun setDeviceOwnerEnforcement(enabled: Boolean) {
        _deviceOwnerEnforcement.value = enabled
        repo.setDeviceOwnerEnforcement(enabled)
        // Apply (or lift) suspensions immediately if a session is already running.
        DeviceOwnerManager.syncSuspensions(getApplication())
    }

    fun setDeviceOwnerSuspendPacts(enabled: Boolean) {
        _deviceOwnerSuspendPacts.value = enabled
        repo.setDeviceOwnerSuspendPacts(enabled)
        // Grey out (or release) pact-gated apps immediately.
        DeviceOwnerManager.syncSuspensions(getApplication())
    }

    /**
     * Returns false if relinquishing device-owner status failed — including when
     * the 24-hour cooling-off period hasn't been requested or hasn't elapsed yet
     * (enforced here too, not just by the UI's disabled button).
     */
    fun removeDeviceOwner(): Boolean {
        if (!DeviceOwnerManager.isRemovalUnlocked(_wardenRemovalRequestMillis.value)) return false
        val cleared = DeviceOwnerManager.clearDeviceOwner(getApplication())
        if (cleared) {
            repo.clearWardenRemovalRequest()
            _wardenRemovalRequestMillis.value = 0L
        }
        refreshDeviceOwnerState()
        return cleared
    }

    fun applyAnalyticsConsent(enabled: Boolean) {
        _analyticsConsent.value = enabled
        repo.setAnalyticsConsent(enabled)
        try {
            FirebaseApp.initializeApp(getApplication())
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(enabled)
        } catch (e: Exception) {
            // Ignore initialization issues when google-services.json is missing
            Log.e("SettingsViewModel", "Firebase initialization failed", e)
        }
    }

    fun completeOnboarding() {
        _onboardingCompleted.value = true
        repo.setOnboardingCompleted()
        // Fresh installs meet progression from the start — no intro dialog later.
        repo.setProgressionIntroShown()
        // Likewise, they were onboarded straight onto the Pacts home screen.
        repo.setPactsHomeIntroShown()
    }

    fun dismissAnalyticsConsentDialog(accepted: Boolean) {
        applyAnalyticsConsent(accepted)
        repo.setAnalyticsConsentShown()
        _showAnalyticsConsentDialog.value = false
    }

    fun setProgressionEnabled(enabled: Boolean) {
        _progressionEnabled.value = enabled
        repo.setProgressionEnabled(enabled)
    }

    fun setTrialAlertsEnabled(enabled: Boolean) {
        _trialAlertsEnabled.value = enabled
        repo.setTrialAlertsEnabled(enabled)
    }

    // ── Mana Well ──

    /**
     * Asks for new Well terms. The store decides what that means: tightening
     * lands now, loosening is queued for 24 hours — so the state that comes
     * back can differ from what was asked for, and it is what gets shown.
     */
    fun requestWellSettings(requested: WellSettings) {
        _wellSettingsState.value = ManaWell.requestSettings(appPrefs, requested)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    /** "Keep current terms": withdraws the queued loosening. */
    fun cancelWellRevision() {
        ManaWell.cancelPendingRevision(appPrefs)
        refreshWellSettings()
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    /** Re-reads the terms; a queued loosening that came due applies on this read. */
    fun refreshWellSettings() {
        _wellSettingsState.value = ManaWell.settingsState(appPrefs)
        _wellRefillGate.value = ManaWell.refillGateState(appPrefs)
        _autoBackupState.value = com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs)
        _movementStatus.value = movementSync.status()
        _learningStatus.value = Learning.status(appPrefs).copy(uncounted = _learningStatus.value.uncounted)
    }

    // ── Learning goal ──

    /** Asks for new goal terms; easier ones wait 24 hours, like the Well's. */
    fun updateLearningGoal(goal: LearningGoal) {
        _wellRefillGate.value = ManaWell.updateLearningGoal(appPrefs, goal)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
        refreshLearning()
    }

    /** "Keep current goal": withdraws only the queued change to this goal. */
    fun keepLearningGoal() = updateLearningGoal(ManaWell.refillGate(appPrefs).learning)

    /** Brings every daily goal up to date; safe to call often. */
    fun refreshGoals() {
        checkMovement(SyncReason.VIEWED)
        refreshLearning()
        refreshDevotional()
        _reviewStatus.value = WeeklyReviews.status(appPrefs)
    }

    /** Counts today's minutes again; time already spent may meet a new goal. */
    fun refreshLearning() {
        viewModelScope.launch {
            _learningStatus.value = withContext(Dispatchers.IO) {
                try {
                    Learning.measure(getApplication(), appPrefs)
                } catch (e: Exception) {
                    Log.e("SettingsViewModel", "Learning time not measured", e)
                }
                Learning.fullStatus(getApplication(), appPrefs)
            }
        }
    }

    // ── Devotional ──

    private fun readDevotional() = DevotionalStatus(
        enabled = appPrefs.getBoolean(Constants.PrefsKeys.DEVOTIONAL_ENABLED, false),
        entries = devotionalStore.entries(),
        beforeApps = appPrefs.getBoolean(Constants.PrefsKeys.DEVOTIONAL_FIRST_ENABLED, false)
    )

    /** Moves on to a new day; the entries only change from here. */
    fun refreshDevotional() {
        _devotionalStatus.value = _devotionalStatus.value.copy(todayKey = DayKey.today())
    }

    fun setDevotionalEnabled(enabled: Boolean) {
        appPrefs.edit { putBoolean(Constants.PrefsKeys.DEVOTIONAL_ENABLED, enabled) }
        devotionalChanged()
    }

    fun setDevotionalFirst(enabled: Boolean) {
        appPrefs.edit { putBoolean(Constants.PrefsKeys.DEVOTIONAL_FIRST_ENABLED, enabled) }
        devotionalChanged()
    }

    private fun devotionalChanged() {
        _devotionalStatus.value = readDevotional()
        goalsChanged()
    }

    /** Keeps what shows the goals outside the app in step. */
    private fun goalsChanged() {
        GoalReminders.clearDone(getApplication())
        TodayWidget.refresh(getApplication())
    }

    // ── Weekly review and reminders ──

    fun saveWeeklyPlan(sundayKey: String, plan: String) {
        WeeklyReviews.save(appPrefs, sundayKey, plan)
        _reviewStatus.value = WeeklyReviews.status(appPrefs)
        goalsChanged()
    }

    /** Null turns [page]'s reminder off. */
    fun setReminder(page: GoalPage, minute: Int?) {
        GoalReminders.set(appPrefs, page, minute)
        _reminders.value = GoalReminders.times(appPrefs)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    fun saveDevotional(dayKey: String, entry: DevotionalEntry) {
        devotionalStore.save(dayKey, entry)
        devotionalChanged()
    }

    fun deleteDevotional(dayKey: String) {
        devotionalStore.delete(dayKey)
        devotionalChanged()
    }

    // ── Movement goal ──

    /** Asks for new goal terms; easier ones wait 24 hours, like the Well's. */
    fun updateMovementGoal(goal: MovementGoal) {
        _wellRefillGate.value = ManaWell.updateMovementGoal(appPrefs, goal)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
        // Progress already fetched may meet the new goal.
        movementSync.applyKnownProgress()
        _movementStatus.value = movementSync.status()
        checkMovement(SyncReason.VIEWED)
    }

    /** "Keep current goal": withdraws only the queued change to the goal. */
    fun keepMovementGoal() {
        _wellRefillGate.value =
            ManaWell.updateMovementGoal(appPrefs, _wellRefillGate.value.enforced.movement)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    fun setRestDay(dayKey: String, rest: Boolean) {
        if (rest) ManaWell.addRestDay(appPrefs, dayKey) else ManaWell.removeRestDay(appPrefs, dayKey)
        refreshWellSettings()
    }

    /** Stores the pasted key encrypted and tries it. False when it can't be a key. */
    fun saveGarminKey(pasted: String, validDays: Int): Boolean {
        val key = GarminClient.cleanKey(pasted) ?: return false
        try {
            movementStore.saveKey(key, System.currentTimeMillis() + validDays * MovementStatus.DAY_MS)
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Garmin key not saved: ${e.javaClass.simpleName}")
            return false
        }
        checkMovement(SyncReason.ASKED)
        return true
    }

    fun removeGarminKey() {
        movementStore.removeKey()
        _movementStatus.value = movementSync.status()
    }

    fun checkMovement(reason: SyncReason) {
        if (!BuildConfig.GARMIN_GOAL || _movementChecking.value) return
        _movementChecking.value = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (movementSync.isDue(reason, System.currentTimeMillis(), DayKey.today())) {
                        movementSync.run(everything = true)
                        // Today first; the past weeks can take a few seconds more.
                        _movementStatus.value = movementSync.status()
                        movementSync.runLog(force = reason == SyncReason.ASKED)
                    }
                }
            } finally {
                _movementStatus.value = movementSync.status()
                _movementChecking.value = false
                goalsChanged()
            }
        }
    }

    /** "Keep current settings": withdraws the queued loosening of the refill gate. */
    fun cancelWellGateRevision() {
        // Quiet hours and morning focus only; a queued movement goal stays queued.
        val enforced = ManaWell.refillGate(appPrefs)
        ManaWell.updateRefillGate(
            prefs = appPrefs,
            quietHoursEnabled = enforced.quietHoursEnabled,
            quietStartMinute = enforced.quietStartMinute,
            quietEndMinute = enforced.quietEndMinute,
            morningFocusRequired = enforced.morningFocusRequired,
            morningFocusMinutes = enforced.morningFocusMinutes
        )
        refreshWellSettings()
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    /** Asks for new refill-gate settings; loosening waits 24 hours, like the terms. */
    fun updateWellRefillGate(
        quietHoursEnabled: Boolean,
        quietStartMinute: Int,
        quietEndMinute: Int,
        morningFocusRequired: Boolean,
        morningFocusMinutes: Int
    ) {
        _wellRefillGate.value = ManaWell.updateRefillGate(
            prefs = appPrefs,
            quietHoursEnabled = quietHoursEnabled,
            quietStartMinute = quietStartMinute,
            quietEndMinute = quietEndMinute,
            morningFocusRequired = morningFocusRequired,
            morningFocusMinutes = morningFocusMinutes
        )
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    // ── Auto-backup (SAF folder) ──

    fun setAutoBackupFolder(uri: android.net.Uri) {
        val app = getApplication<Application>()
        try {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            app.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: Exception) {
            Log.w("SettingsViewModel", "Could not persist SAF tree URI permission", e)
        }
        com.infinicada.focuspocus.AutoBackupManager.setTreeUri(appPrefs, uri.toString())
        if (com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs).cadence ==
            com.infinicada.focuspocus.AutoBackupCadence.OFF
        ) {
            com.infinicada.focuspocus.AutoBackupManager.setCadence(
                appPrefs,
                com.infinicada.focuspocus.AutoBackupCadence.DAILY
            )
        }
        _autoBackupState.value = com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(app)
    }

    fun setAutoBackupCadence(cadence: com.infinicada.focuspocus.AutoBackupCadence) {
        com.infinicada.focuspocus.AutoBackupManager.setCadence(appPrefs, cadence)
        _autoBackupState.value = com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs)
        com.infinicada.focuspocus.RitualAlarmScheduler.scheduleNext(getApplication())
    }

    fun runAutoBackupNow(): Boolean {
        val ok = com.infinicada.focuspocus.AutoBackupManager.runNow(getApplication())
        _autoBackupState.value = com.infinicada.focuspocus.AutoBackupManager.readState(appPrefs)
        return ok
    }

    // ── Backup / restore ──

    /** Writes the grimoire export to [uri]. Returns false on any failure. */
    fun exportBackup(uri: android.net.Uri): Boolean = try {
        val json = BackupCodec.export(
            appPrefs, com.infinicada.focuspocus.BuildConfig.VERSION_CODE,
            journal = devotionalStore.entries()
        )
        val resolver = getApplication<Application>().contentResolver
        val stream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: Exception) {
            resolver.openOutputStream(uri)
        }
        stream?.use { it.write(json.toByteArray(Charsets.UTF_8)); true } ?: false
    } catch (e: Exception) {
        Log.e("SettingsViewModel", "Backup export failed", e)
        false
    }

    fun importBackup(uri: android.net.Uri): BackupCodec.ImportResult? {
        if (SessionManager.isFocusActive(appPrefs)) {
            return BackupCodec.ImportResult.SessionActive
        }
        return try {
            getApplication<Application>().contentResolver.openInputStream(uri)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?.let { BackupCodec.import(appPrefs, it, journal = devotionalStore) }
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Backup import failed", e)
            null
        }
    }

    /**
     * Full process restart after a restore: every ViewModel and manager holds
     * pre-import state, and a clean relaunch is the only honest reset.
     */
    fun restartApp() {
        val app = getApplication<Application>()
        val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
        intent?.addFlags(
            android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        )
        if (intent != null) app.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    fun dismissProgressionIntroDialog() {
        repo.setProgressionIntroShown()
        _showProgressionIntroDialog.value = false
    }

    fun dismissPactsHomeIntroDialog() {
        repo.setPactsHomeIntroShown()
        _showPactsHomeIntroDialog.value = false
    }
}
