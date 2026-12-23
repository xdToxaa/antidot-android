package com.example.pauseapp.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import com.example.pauseapp.MainActivity
import com.example.pauseapp.data.SettingsStore
import com.example.pauseapp.ui.InterventionActivity

/**
 * Watches foreground window changes and launches the intervention screen
 * when the user opens a protected application.
 */
class AppInterceptService : AccessibilityService() {

    private lateinit var settingsStore: SettingsStore
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingExpiryRunnable: Runnable? = null

    private var cachedImePackages: Set<String> = emptySet()
    private var cachedLauncherPackages: Set<String> = emptySet()
    private var cachedHomePackages: Set<String> = emptySet()
    private var lastCacheRefreshMs: Long = 0L
    private val appNameCache = HashMap<String, String>()

    private val sessionTimerListener = object : CooldownManager.SessionTimerListener {
        override fun onSessionTimerScheduled(
            packageName: String,
            durationMs: Long,
            durationMinutes: Int,
        ) {
            cancelPendingExpiry()
            val runnable = Runnable {
                pendingExpiryRunnable = null
                val powerManager = getSystemService(POWER_SERVICE) as? PowerManager
                val isInteractive = powerManager?.isInteractive ?: true
                if (!CooldownManager.tryTriggerExpiredSession(packageName, isInteractive)) {
                    return@Runnable
                }
                if (packageName !in getStore().getProtectedPackages()) {
                    CooldownManager.setInterventionActive(false)
                    return@Runnable
                }
                Log.d(TAG, "Session expired for $packageName ($durationMinutes min)")
                launchIntervention(
                    pkg = packageName,
                    isTimeExpired = true,
                    expiredMinutes = durationMinutes,
                )
            }
            pendingExpiryRunnable = runnable
            mainHandler.postDelayed(runnable, durationMs)
        }

        override fun onSessionTimerCancelled() {
            cancelPendingExpiry()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        settingsStore = SettingsStore(applicationContext)
        refreshPackageCaches()
        CooldownManager.setSessionTimerListener(sessionTimerListener)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cancelPendingExpiry()
        CooldownManager.setSessionTimerListener(null)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelPendingExpiry()
        CooldownManager.setSessionTimerListener(null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        val pkg = event.packageName?.toString() ?: return

        val isProtected = if (pkg == packageName) {
            if (event.className?.toString() == MainActivity::class.java.name) {
                false
            } else {
                return
            }
        } else {
            if (isIgnoredPackage(pkg)) return
            val protectedApp = pkg in getStore().getProtectedPackages()
            if (!isTrackableAppOrHome(pkg, protectedApp)) return
            protectedApp
        }

        if (shouldIgnoreByWindowState(event, pkg)) return

        if (!CooldownManager.shouldIntercept(pkg, isProtected)) return

        Log.d(TAG, "Intercepting $pkg")
        launchIntervention(pkg, isTimeExpired = false, expiredMinutes = 0)
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun cancelPendingExpiry() {
        pendingExpiryRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingExpiryRunnable = null
    }

    private fun getStore(): SettingsStore {
        if (!::settingsStore.isInitialized) {
            settingsStore = SettingsStore(applicationContext)
        }
        return settingsStore
    }

    private fun refreshPackageCaches() {
        cachedImePackages = runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())

        cachedLauncherPackages = runCatching {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launcherIntent, 0)
                .map { it.activityInfo.packageName }
                .filter { it != packageName }
                .toSet()
        }.getOrDefault(emptySet())

        cachedHomePackages = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.queryIntentActivities(homeIntent, 0)
                .map { it.activityInfo.packageName }
                .toSet()
        }.getOrDefault(emptySet())

        lastCacheRefreshMs = SystemClock.elapsedRealtime()
    }

    private fun isTrackableAppOrHome(pkg: String, isProtected: Boolean): Boolean {
        if (isProtected || pkg in cachedLauncherPackages || pkg in cachedHomePackages) {
            return true
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastCacheRefreshMs > CACHE_REFRESH_INTERVAL_MS) {
            refreshPackageCaches()
            return pkg in cachedLauncherPackages || pkg in cachedHomePackages
        }
        return false
    }

    private fun shouldIgnoreByWindowState(event: AccessibilityEvent, pkg: String): Boolean {
        val currentWindows = runCatching { windows }.getOrDefault(emptyList())
        if (currentWindows.isEmpty()) return false

        val eventWindow = currentWindows.firstOrNull { it.id == event.windowId }
        if (eventWindow != null && eventWindow.type != AccessibilityWindowInfo.TYPE_APPLICATION) {
            return true
        }

        if (currentWindows.any { it.isFocused && it.type == AccessibilityWindowInfo.TYPE_SYSTEM }) {
            return true
        }

        val allowedPkg = CooldownManager.getAllowedPackage()
        if (allowedPkg != null && pkg != allowedPkg) {
            val appWindowPackages = currentWindows
                .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .mapNotNull { window -> runCatching { window.root?.packageName?.toString() }.getOrNull() }
                .toSet()
            if (appWindowPackages.isEmpty() || allowedPkg in appWindowPackages) {
                return true
            }
        }

        return false
    }

    private fun isIgnoredPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("systemui", ignoreCase = true) ||
            pkg == "android" ||
            pkg in cachedImePackages ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("screenshot", ignoreCase = true) ||
            pkg.contains("smartcapture", ignoreCase = true) ||
            pkg.contains("screenrecord", ignoreCase = true) ||
            pkg.contains("permissioncontroller", ignoreCase = true) ||
            pkg.contains("intentresolver", ignoreCase = true)
    }

    private fun launchIntervention(pkg: String, isTimeExpired: Boolean, expiredMinutes: Int) {
        val appName = resolveAppName(pkg)
        val intent = Intent(this, InterventionActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            putExtra(InterventionActivity.EXTRA_PACKAGE_NAME, pkg)
            putExtra(InterventionActivity.EXTRA_APP_NAME, appName)
            putExtra(InterventionActivity.EXTRA_TIME_EXPIRED, isTimeExpired)
            putExtra(InterventionActivity.EXTRA_EXPIRED_MINUTES, expiredMinutes)
        }
        runCatching {
            startActivity(intent)
        }.onFailure {
            CooldownManager.setInterventionActive(false)
        }
    }

    private fun resolveAppName(pkg: String): String {
        return appNameCache.getOrPut(pkg) {
            runCatching {
                val info = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(info).toString().ifBlank { pkg }
            }.getOrDefault(pkg)
        }
    }

    private companion object {
        const val TAG = "PauseApp"
        const val CACHE_REFRESH_INTERVAL_MS = 60_000L
    }
}
