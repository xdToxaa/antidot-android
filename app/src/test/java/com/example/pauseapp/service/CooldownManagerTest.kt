package com.example.pauseapp.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CooldownManagerTest {

    private var fakeNow = 1_000L

    @Before
    fun setUp() {
        CooldownManager.resetForTests()
        fakeNow = 1_000L
        CooldownManager.clock = { fakeNow }
    }

    @After
    fun tearDown() {
        CooldownManager.resetForTests()
    }

    @Test
    fun interceptsProtectedAppInitially() {
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
    }

    @Test
    fun unlimitedSessionStaysAllowedUntilRealSwitch() {
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
        CooldownManager.allowCurrentSession("com.tiktok", durationMinutes = null)

        // Repeated events for the same app must not re-trigger.
        assertFalse(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
        fakeNow += 120_000L
        assertFalse(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))

        // Switching to launcher and staying there resets the session.
        assertFalse(CooldownManager.shouldIntercept("com.launcher", isProtected = false))
        fakeNow += 500L

        // Entering the protected app again triggers interception.
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
    }

    @Test
    fun transientFlashDoesNotResetActiveSession() {
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
        CooldownManager.allowCurrentSession("com.tiktok", durationMinutes = null)

        // Move past grace period, receive a brief launcher/overlay flash, return in 200ms.
        fakeNow += 1_000L
        assertFalse(CooldownManager.shouldIntercept("com.launcher", isProtected = false))
        fakeNow += 200L
        assertFalse(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))

        // Leaving for >= 400ms confirms a real exit and re-arms interception.
        fakeNow += 1_000L
        assertFalse(CooldownManager.shouldIntercept("com.launcher", isProtected = false))
        fakeNow += 500L
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
    }

    @Test
    fun switchingDirectlyToAnotherProtectedAppInterceptsImmediately() {
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
        CooldownManager.allowCurrentSession("com.tiktok", durationMinutes = null)

        assertTrue(CooldownManager.shouldIntercept("com.instagram", isProtected = true))
    }

    @Test
    fun timedSessionSchedulesCancelsAndExpires() {
        var scheduledPkg: String? = null
        var scheduledMs: Long = -1L
        var scheduledMinutes: Int = -1
        var cancelledCount = 0

        CooldownManager.setSessionTimerListener(object : CooldownManager.SessionTimerListener {
            override fun onSessionTimerScheduled(
                packageName: String,
                durationMs: Long,
                durationMinutes: Int,
            ) {
                scheduledPkg = packageName
                scheduledMs = durationMs
                scheduledMinutes = durationMinutes
            }

            override fun onSessionTimerCancelled() {
                cancelledCount += 1
            }
        })

        assertTrue(CooldownManager.shouldIntercept("com.youtube", isProtected = true))
        CooldownManager.allowCurrentSession("com.youtube", durationMinutes = 5)

        assertEquals("com.youtube", scheduledPkg)
        assertEquals(300_000L, scheduledMs)
        assertEquals(5, scheduledMinutes)

        // Before 5 min: stays allowed and expiry trigger refuses.
        fakeNow += 100_000L
        assertFalse(CooldownManager.shouldIntercept("com.youtube", isProtected = true))
        assertFalse(CooldownManager.tryTriggerExpiredSession("com.youtube", isScreenInteractive = true))

        // At 5 min with screen interactive and app in foreground: triggers interruption.
        fakeNow += 200_000L
        assertTrue(CooldownManager.tryTriggerExpiredSession("com.youtube", isScreenInteractive = true))

        // Leaving for >= 400ms before timer expires cancels timer.
        CooldownManager.allowCurrentSession("com.youtube", durationMinutes = 5)
        fakeNow += 2_000L
        assertFalse(CooldownManager.shouldIntercept("com.launcher", isProtected = false))
        fakeNow += 500L
        assertFalse(CooldownManager.shouldIntercept("com.launcher", isProtected = false))
        assertEquals(1, cancelledCount)
    }

    @Test
    fun expiredSessionWithScreenOffRearmsSilently() {
        assertTrue(CooldownManager.shouldIntercept("com.instagram", isProtected = true))
        CooldownManager.allowCurrentSession("com.instagram", durationMinutes = 5)

        fakeNow += 300_000L
        assertFalse(CooldownManager.tryTriggerExpiredSession("com.instagram", isScreenInteractive = false))

        // Next foreground event for the app triggers interception.
        assertTrue(CooldownManager.shouldIntercept("com.instagram", isProtected = true))
    }

    @Test
    fun markClosedByUserSuppressesImmediateBounceThenRearms() {
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
        CooldownManager.markClosedByUser("com.tiktok")

        fakeNow += 200L
        assertFalse(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))

        fakeNow += 300L
        assertTrue(CooldownManager.shouldIntercept("com.tiktok", isProtected = true))
    }
}
