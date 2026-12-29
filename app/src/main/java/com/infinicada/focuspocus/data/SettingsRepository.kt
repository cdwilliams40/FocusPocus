package com.infinicada.focuspocus.data

import android.content.SharedPreferences
import androidx.core.content.edit
import com.infinicada.focuspocus.Constants
import com.infinicada.focuspocus.ui.theme.ColorTheme
import com.infinicada.focuspocus.ui.theme.ThemeMode

class SettingsRepository(private val prefs: SharedPreferences) {

    fun getThemeMode(): ThemeMode = try {
        ThemeMode.valueOf(
            prefs.getString(Constants.PrefsKeys.THEME_MODE, ThemeMode.DARK.name)
                ?: ThemeMode.DARK.name
        )
    } catch (e: IllegalArgumentException) {
        ThemeMode.DARK
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(Constants.PrefsKeys.THEME_MODE, mode.name) }
    }

    fun getColorTheme(): ColorTheme {
        val stored = prefs.getString(Constants.PrefsKeys.COLOR_THEME, null)
        return ColorTheme.entries.firstOrNull { it.name == stored } ?: ColorTheme.SLATE
    }

    fun setColorTheme(theme: ColorTheme) {
        prefs.edit { putString(Constants.PrefsKeys.COLOR_THEME, theme.name) }
    }

    /**
     * Off until the user has been asked. Earlier versions showed the question
     * with the switch already on and stored an answer only when it was moved,
     * so "asked, but nothing stored" means the user left it on.
     */
    fun getAnalyticsConsent(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT, isAnalyticsConsentShown())

    fun setAnalyticsConsent(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT, enabled) }
    }

    fun isAnalyticsConsentShown(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT_SHOWN, false)

    fun setAnalyticsConsentShown() {
        prefs.edit { putBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT_SHOWN, true) }
    }

    fun isOnboardingCompleted(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted() {
        // Store the answer even if the switch was never touched: once the
        // question counts as asked, a missing answer reads as yes.
        val consent = getAnalyticsConsent()
        prefs.edit {
            putBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT, consent)
            putBoolean(Constants.PrefsKeys.ONBOARDING_COMPLETED, true)
            putInt(Constants.PrefsKeys.ONBOARDING_VERSION, 1)
            putBoolean(Constants.PrefsKeys.ANALYTICS_CONSENT_SHOWN, true)
        }
    }

    fun getMuteBlockedNotifications(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.MUTE_BLOCKED_NOTIFICATIONS, true)

    fun setMuteBlockedNotifications(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.MUTE_BLOCKED_NOTIFICATIONS, enabled) }
    }

    fun getHideStopButton(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.HIDE_STOP_BUTTON, false)

    fun setHideStopButton(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.HIDE_STOP_BUTTON, enabled) }
    }

    fun getNfcLockMode(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.NFC_LOCK_MODE, false)

    fun setNfcLockMode(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.NFC_LOCK_MODE, enabled) }
    }

    fun getDeviceOwnerEnforcement(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.DEVICE_OWNER_ENFORCEMENT, false)

    fun setDeviceOwnerEnforcement(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.DEVICE_OWNER_ENFORCEMENT, enabled) }
    }

    fun getDeviceOwnerSuspendPacts(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.DEVICE_OWNER_SUSPEND_PACTS, true)

    fun setDeviceOwnerSuspendPacts(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.DEVICE_OWNER_SUSPEND_PACTS, enabled) }
    }

    /** Epoch millis of the pending Warden-removal request, or 0 when none. */
    fun getWardenRemovalRequestMillis(): Long =
        prefs.getLong(Constants.PrefsKeys.WARDEN_REMOVAL_REQUEST_MILLIS, 0L)

    fun setWardenRemovalRequestMillis(millis: Long) {
        prefs.edit { putLong(Constants.PrefsKeys.WARDEN_REMOVAL_REQUEST_MILLIS, millis) }
    }

    fun clearWardenRemovalRequest() {
        prefs.edit { remove(Constants.PrefsKeys.WARDEN_REMOVAL_REQUEST_MILLIS) }
    }

    fun getBreakDurationMinutes(): Int =
        prefs.getInt(Constants.PrefsKeys.BREAK_DURATION_MINUTES, 5).coerceIn(1, 30)

    fun setBreakDurationMinutes(minutes: Int) {
        prefs.edit { putInt(Constants.PrefsKeys.BREAK_DURATION_MINUTES, minutes.coerceIn(1, 30)) }
    }

    fun getMaxBreaksPerSession(): Int =
        prefs.getInt(Constants.PrefsKeys.MAX_BREAKS_PER_SESSION, 3).coerceIn(1, 10)

    fun setMaxBreaksPerSession(max: Int) {
        prefs.edit { putInt(Constants.PrefsKeys.MAX_BREAKS_PER_SESSION, max.coerceIn(1, 10)) }
    }

    fun getAutoBreakEnabled(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.AUTO_BREAK_ENABLED, false)

    fun setAutoBreakEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.AUTO_BREAK_ENABLED, enabled) }
    }

    fun getAutoBreakIntervalMinutes(): Int =
        prefs.getInt(Constants.PrefsKeys.AUTO_BREAK_INTERVAL_MINUTES, 25).coerceIn(5, 60)

    fun setAutoBreakIntervalMinutes(minutes: Int) {
        prefs.edit { putInt(Constants.PrefsKeys.AUTO_BREAK_INTERVAL_MINUTES, minutes.coerceIn(5, 60)) }
    }

    fun getEmergencyBreakCadenceWeeks(): Int =
        prefs.getInt(Constants.PrefsKeys.EMERGENCY_BREAK_CADENCE_WEEKS, 2).coerceIn(2, 8)

    fun setEmergencyBreakCadenceWeeks(weeks: Int) {
        prefs.edit { putInt(Constants.PrefsKeys.EMERGENCY_BREAK_CADENCE_WEEKS, weeks.coerceIn(2, 8)) }
    }

    // ── Progression ──

    fun getProgressionEnabled(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.PROGRESSION_ENABLED, true)

    fun setProgressionEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.PROGRESSION_ENABLED, enabled) }
    }

    fun getTrialAlertsEnabled(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.TRIAL_ALERTS_ENABLED, true)

    fun setTrialAlertsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(Constants.PrefsKeys.TRIAL_ALERTS_ENABLED, enabled) }
    }

    fun isProgressionIntroShown(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.PROGRESSION_INTRO_SHOWN, false)

    fun setProgressionIntroShown() {
        prefs.edit { putBoolean(Constants.PrefsKeys.PROGRESSION_INTRO_SHOWN, true) }
    }

    fun isPactsHomeIntroShown(): Boolean =
        prefs.getBoolean(Constants.PrefsKeys.PACTS_HOME_INTRO_SHOWN, false)

    fun setPactsHomeIntroShown() {
        prefs.edit { putBoolean(Constants.PrefsKeys.PACTS_HOME_INTRO_SHOWN, true) }
    }
}
