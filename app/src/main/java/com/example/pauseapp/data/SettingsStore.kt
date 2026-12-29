package com.example.pauseapp.data

import android.content.Context
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Stores protected packages and stop-screen pause duration configuration.
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getProtectedPackages(): Set<String> {
        return prefs.getStringSet(KEY_PROTECTED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    fun setPackageProtected(packageName: String, enabled: Boolean): Set<String> {
        val updated = getProtectedPackages().toMutableSet()
        if (enabled) {
            updated.add(packageName)
        } else {
            updated.remove(packageName)
        }
        prefs.edit().putStringSet(KEY_PROTECTED_PACKAGES, HashSet(updated)).apply()
        return updated.toSet()
    }

    fun getPauseDurationSeconds(): Int {
        val saved = prefs.getInt(KEY_PAUSE_DURATION_SECONDS, DEFAULT_PAUSE_SECONDS)
        return if (saved in ALLOWED_PAUSE_SECONDS) saved else DEFAULT_PAUSE_SECONDS
    }

    fun setPauseDurationSeconds(seconds: Int) {
        val safe = if (seconds in ALLOWED_PAUSE_SECONDS) seconds else DEFAULT_PAUSE_SECONDS
        prefs.edit().putInt(KEY_PAUSE_DURATION_SECONDS, safe).apply()
    }

    fun isEscalatingPauseEnabled(): Boolean {
        return prefs.getBoolean(KEY_ESCALATING_PAUSE_ENABLED, true)
    }

    fun setEscalatingPauseEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ESCALATING_PAUSE_ENABLED, enabled).apply()
    }

    fun isPeakHourBoostEnabled(): Boolean {
        return prefs.getBoolean(KEY_PEAK_HOUR_BOOST_ENABLED, true)
    }

    fun setPeakHourBoostEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PEAK_HOUR_BOOST_ENABLED, enabled).apply()
    }

    fun isNightLockEnabled(): Boolean {
        return prefs.getBoolean(KEY_NIGHT_LOCK_ENABLED, false)
    }

    fun setNightLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NIGHT_LOCK_ENABLED, enabled).apply()
    }

    fun getNightLockStartMinute(): Int {
        return prefs.getInt(KEY_NIGHT_LOCK_START_MINUTE, DEFAULT_NIGHT_LOCK_START_MINUTE)
            .coerceIn(0, 1439)
    }

    fun setNightLockStartMinute(minuteOfDay: Int) {
        prefs.edit().putInt(KEY_NIGHT_LOCK_START_MINUTE, minuteOfDay.coerceIn(0, 1439)).apply()
    }

    fun getNightLockEndMinute(): Int {
        return prefs.getInt(KEY_NIGHT_LOCK_END_MINUTE, DEFAULT_NIGHT_LOCK_END_MINUTE)
            .coerceIn(0, 1439)
    }

    fun setNightLockEndMinute(minuteOfDay: Int) {
        prefs.edit().putInt(KEY_NIGHT_LOCK_END_MINUTE, minuteOfDay.coerceIn(0, 1439)).apply()
    }

    private companion object {
        const val PREFS_NAME = "pause_app_prefs"
        const val KEY_PROTECTED_PACKAGES = "protected_packages"
        const val KEY_PAUSE_DURATION_SECONDS = "pause_duration_seconds"
        const val KEY_ESCALATING_PAUSE_ENABLED = "escalating_pause_enabled"
        const val KEY_PEAK_HOUR_BOOST_ENABLED = "peak_hour_boost_enabled"
        const val KEY_NIGHT_LOCK_ENABLED = "night_lock_enabled"
        const val KEY_NIGHT_LOCK_START_MINUTE = "night_lock_start_minute"
        const val KEY_NIGHT_LOCK_END_MINUTE = "night_lock_end_minute"
        const val DEFAULT_PAUSE_SECONDS = 10
        const val DEFAULT_NIGHT_LOCK_START_MINUTE = 23 * 60
        const val DEFAULT_NIGHT_LOCK_END_MINUTE = 8 * 60
        val ALLOWED_PAUSE_SECONDS = setOf(5, 10, 15)
    }
}

const val MAX_PAUSE_SECONDS = 60
const val PEAK_HOUR_BONUS_SECONDS = 10
const val REPEAT_ESCALATION_STEP_SECONDS = 5

fun computeEffectivePauseSeconds(
    baseSeconds: Int,
    attemptsLast24h: Int,
    escalatingEnabled: Boolean,
    peakHourBoostEnabled: Boolean = false,
    isCurrentHourPeak: Boolean = false,
): Int {
    val safeBase = baseSeconds.coerceIn(5, MAX_PAUSE_SECONDS)
    val repeatBonus = if (escalatingEnabled) {
        val safeAttempts = attemptsLast24h.coerceAtLeast(1)
        ((safeAttempts - 1) / 2) * REPEAT_ESCALATION_STEP_SECONDS
    } else {
        0
    }
    val peakBonus = if (peakHourBoostEnabled && isCurrentHourPeak) PEAK_HOUR_BONUS_SECONDS else 0
    return (safeBase + repeatBonus + peakBonus).coerceAtMost(MAX_PAUSE_SECONDS)
}

fun isNightLockActiveAt(
    enabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    currentMinuteOfDay: Int,
): Boolean {
    if (!enabled) return false
    val start = startMinute.coerceIn(0, 1439)
    val end = endMinute.coerceIn(0, 1439)
    if (start == end) return false
    val current = currentMinuteOfDay.coerceIn(0, 1439)
    return if (start < end) {
        current in start until end
    } else {
        current >= start || current < end
    }
}

fun isNightLockActiveNow(
    enabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Boolean {
    if (!enabled) return false
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
    val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    return isNightLockActiveAt(enabled, startMinute, endMinute, currentMinute)
}

fun formatMinuteOfDay(minuteOfDay: Int): String {
    val safe = minuteOfDay.coerceIn(0, 1439)
    val hours = safe / 60
    val minutes = safe % 60
    return String.format(Locale.US, "%02d:%02d", hours, minutes)
}

fun minutesUntilNightLockStart(
    enabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Int? {
    if (!enabled) return null
    val start = startMinute.coerceIn(0, 1439)
    val end = endMinute.coerceIn(0, 1439)
    if (start == end) return null
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
    val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    if (isNightLockActiveAt(enabled, start, end, currentMinute)) return 0
    val diff = (start - currentMinute + 1440) % 1440
    return if (diff > 0) diff else null
}

fun clampSessionMinutesToNightLock(
    requestedMinutes: Int,
    nightLockEnabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Int {
    val safeRequested = requestedMinutes.coerceAtLeast(1)
    val untilNight = minutesUntilNightLockStart(
        enabled = nightLockEnabled,
        startMinute = startMinute,
        endMinute = endMinute,
        nowMs = nowMs,
        timeZone = timeZone,
    ) ?: return safeRequested
    return minOf(safeRequested, untilNight).coerceAtLeast(1)
}
