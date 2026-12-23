package com.example.pauseapp.data

import android.content.Context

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

    private companion object {
        const val PREFS_NAME = "pause_app_prefs"
        const val KEY_PROTECTED_PACKAGES = "protected_packages"
        const val KEY_PAUSE_DURATION_SECONDS = "pause_duration_seconds"
        const val DEFAULT_PAUSE_SECONDS = 10
        val ALLOWED_PAUSE_SECONDS = setOf(5, 10, 15)
    }
}
