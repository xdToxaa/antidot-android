package com.example.pauseapp.service

import android.os.SystemClock

/**
 * Coordinates foreground tracking, active intervention state, and cooldowns
 * so closing a protected app always re-arms interception while allowing an
 * explicitly approved session without looping.
 */
object CooldownManager {

    interface SessionTimerListener {
        fun onSessionTimerScheduled(packageName: String, durationMs: Long, durationMinutes: Int)
        fun onSessionTimerCancelled()
    }

    private const val ALLOW_GRACE_MS = 600L
    private const val LEAVE_CONFIRM_MS = 400L
    private const val CLOSE_SUPPRESS_MS = 400L

    internal var clock: () -> Long = { SystemClock.elapsedRealtime() }

    @Volatile
    private var sessionTimerListener: SessionTimerListener? = null

    private var isInterventionActive: Boolean = false
    private var lastForegroundPackage: String? = null
    private var allowedPackage: String? = null
    private var allowedAtMs: Long = 0L
    private var allowedUntilMs: Long = Long.MAX_VALUE
    private var allowedDurationMinutes: Int = 0
    private var leftAllowedAtMs: Long = 0L
    private var suppressedPackage: String? = null
    private var suppressedUntilMs: Long = 0L

    fun setSessionTimerListener(listener: SessionTimerListener?) {
        sessionTimerListener = listener
    }

    @Synchronized
    fun getAllowedPackage(): String? = allowedPackage

    @Synchronized
    internal fun resetForTests() {
        isInterventionActive = false
        lastForegroundPackage = null
        allowedPackage = null
        allowedAtMs = 0L
        allowedUntilMs = Long.MAX_VALUE
        allowedDurationMinutes = 0
        leftAllowedAtMs = 0L
        suppressedPackage = null
        suppressedUntilMs = 0L
        sessionTimerListener = null
        clock = { SystemClock.elapsedRealtime() }
    }

    @Synchronized
    fun setInterventionActive(active: Boolean) {
        isInterventionActive = active
    }

    @Synchronized
    fun onInterventionStopped() {
        isInterventionActive = false
        if (allowedPackage == null) {
            lastForegroundPackage = null
        }
    }

    fun allowCurrentSession(packageName: String, durationMinutes: Int? = null) {
        val scheduledDurationMs: Long?
        val safeMinutes: Int
        synchronized(this) {
            val now = clock()
            allowedPackage = packageName
            allowedAtMs = now
            leftAllowedAtMs = 0L
            lastForegroundPackage = packageName
            suppressedPackage = null
            suppressedUntilMs = 0L
            isInterventionActive = false
            if (durationMinutes != null && durationMinutes > 0) {
                val durationMs = durationMinutes * 60_000L
                allowedUntilMs = now + durationMs
                allowedDurationMinutes = durationMinutes
                scheduledDurationMs = durationMs
                safeMinutes = durationMinutes
            } else {
                allowedUntilMs = Long.MAX_VALUE
                allowedDurationMinutes = 0
                scheduledDurationMs = null
                safeMinutes = 0
            }
        }
        val listener = sessionTimerListener
        if (scheduledDurationMs != null) {
            listener?.onSessionTimerScheduled(packageName, scheduledDurationMs, safeMinutes)
        } else {
            listener?.onSessionTimerCancelled()
        }
    }

    fun markClosedByUser(packageName: String) {
        synchronized(this) {
            allowedPackage = null
            allowedUntilMs = Long.MAX_VALUE
            allowedDurationMinutes = 0
            leftAllowedAtMs = 0L
            lastForegroundPackage = null
            suppressedPackage = packageName
            suppressedUntilMs = clock() + CLOSE_SUPPRESS_MS
            isInterventionActive = false
        }
        sessionTimerListener?.onSessionTimerCancelled()
    }

    fun shouldIntercept(packageName: String, isProtected: Boolean): Boolean {
        var shouldCancelTimer = false
        val result = synchronized(this) {
            val now = clock()
            if (isInterventionActive) return@synchronized false

            if (suppressedPackage != null) {
                if (suppressedPackage == packageName && now < suppressedUntilMs) {
                    return@synchronized false
                }
                suppressedPackage = null
                suppressedUntilMs = 0L
            }

            if (allowedPackage != null && allowedUntilMs != Long.MAX_VALUE && now >= allowedUntilMs) {
                if (allowedPackage == lastForegroundPackage) {
                    lastForegroundPackage = null
                }
                allowedPackage = null
                allowedUntilMs = Long.MAX_VALUE
                allowedDurationMinutes = 0
                leftAllowedAtMs = 0L
                shouldCancelTimer = true
            }

            if (allowedPackage != null) {
                if (packageName == allowedPackage) {
                    if (leftAllowedAtMs > 0L) {
                        if (now - leftAllowedAtMs >= LEAVE_CONFIRM_MS) {
                            allowedPackage = null
                            allowedUntilMs = Long.MAX_VALUE
                            allowedDurationMinutes = 0
                            leftAllowedAtMs = 0L
                            shouldCancelTimer = true
                        } else {
                            leftAllowedAtMs = 0L
                            lastForegroundPackage = packageName
                            return@synchronized false
                        }
                    } else {
                        lastForegroundPackage = packageName
                        return@synchronized false
                    }
                } else if (isProtected) {
                    allowedPackage = null
                    allowedUntilMs = Long.MAX_VALUE
                    allowedDurationMinutes = 0
                    leftAllowedAtMs = 0L
                    shouldCancelTimer = true
                } else {
                    if (now - allowedAtMs >= ALLOW_GRACE_MS) {
                        if (leftAllowedAtMs == 0L) {
                            leftAllowedAtMs = now
                        } else if (now - leftAllowedAtMs >= LEAVE_CONFIRM_MS) {
                            allowedPackage = null
                            allowedUntilMs = Long.MAX_VALUE
                            allowedDurationMinutes = 0
                            leftAllowedAtMs = 0L
                            shouldCancelTimer = true
                        }
                    }
                    lastForegroundPackage = packageName
                    return@synchronized false
                }
            }

            if (packageName == lastForegroundPackage) return@synchronized false
            lastForegroundPackage = packageName

            if (!isProtected) return@synchronized false

            isInterventionActive = true
            true
        }
        if (shouldCancelTimer) {
            sessionTimerListener?.onSessionTimerCancelled()
        }
        return result
    }

    @Synchronized
    fun tryTriggerExpiredSession(expectedPackage: String, isScreenInteractive: Boolean): Boolean {
        val now = clock()
        if (allowedPackage != expectedPackage) return false
        if (allowedUntilMs == Long.MAX_VALUE) return false
        if (now < allowedUntilMs - 500L) return false
        if (isInterventionActive) return false

        allowedPackage = null
        allowedUntilMs = Long.MAX_VALUE
        allowedDurationMinutes = 0
        leftAllowedAtMs = 0L

        if (!isScreenInteractive || lastForegroundPackage != expectedPackage) {
            lastForegroundPackage = null
            return false
        }

        isInterventionActive = true
        return true
    }
}
