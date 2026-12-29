package com.example.pauseapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PauseDurationTest {

    @Test
    fun escalatingDisabled_returnsBaseDurationForAnyAttempts() {
        assertEquals(5, computeEffectivePauseSeconds(5, 1, escalatingEnabled = false))
        assertEquals(5, computeEffectivePauseSeconds(5, 12, escalatingEnabled = false))
        assertEquals(10, computeEffectivePauseSeconds(10, 1, escalatingEnabled = false))
        assertEquals(10, computeEffectivePauseSeconds(10, 20, escalatingEnabled = false))
        assertEquals(15, computeEffectivePauseSeconds(15, 7, escalatingEnabled = false))
    }

    @Test
    fun escalatingEnabled_base10_stepsEveryTwoAttemptsAndCapsAt60() {
        assertEquals(10, computeEffectivePauseSeconds(10, 1, escalatingEnabled = true))
        assertEquals(10, computeEffectivePauseSeconds(10, 2, escalatingEnabled = true))
        assertEquals(15, computeEffectivePauseSeconds(10, 3, escalatingEnabled = true))
        assertEquals(15, computeEffectivePauseSeconds(10, 4, escalatingEnabled = true))
        assertEquals(20, computeEffectivePauseSeconds(10, 5, escalatingEnabled = true))
        assertEquals(20, computeEffectivePauseSeconds(10, 6, escalatingEnabled = true))
        assertEquals(25, computeEffectivePauseSeconds(10, 7, escalatingEnabled = true))
        assertEquals(25, computeEffectivePauseSeconds(10, 8, escalatingEnabled = true))
        assertEquals(30, computeEffectivePauseSeconds(10, 9, escalatingEnabled = true))
        assertEquals(45, computeEffectivePauseSeconds(10, 15, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(10, 21, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(10, 30, escalatingEnabled = true))
    }

    @Test
    fun escalatingEnabled_base5And15_respectCapAndSafeLowerBounds() {
        assertEquals(5, computeEffectivePauseSeconds(5, 0, escalatingEnabled = true))
        assertEquals(5, computeEffectivePauseSeconds(5, 2, escalatingEnabled = true))
        assertEquals(10, computeEffectivePauseSeconds(5, 3, escalatingEnabled = true))
        assertEquals(30, computeEffectivePauseSeconds(5, 11, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(5, 23, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(5, 35, escalatingEnabled = true))

        assertEquals(15, computeEffectivePauseSeconds(15, 2, escalatingEnabled = true))
        assertEquals(20, computeEffectivePauseSeconds(15, 3, escalatingEnabled = true))
        assertEquals(25, computeEffectivePauseSeconds(15, 5, escalatingEnabled = true))
        assertEquals(30, computeEffectivePauseSeconds(15, 7, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(15, 19, escalatingEnabled = true))
        assertEquals(60, computeEffectivePauseSeconds(15, 25, escalatingEnabled = true))
    }

    @Test
    fun peakHourBoost_addsTenSecondsStacksWithEscalationAndCapsAt60() {
        // Standalone peak boost
        assertEquals(
            20,
            computeEffectivePauseSeconds(
                baseSeconds = 10,
                attemptsLast24h = 1,
                escalatingEnabled = false,
                peakHourBoostEnabled = true,
                isCurrentHourPeak = true,
            )
        )
        // Not a peak hour -> no bonus
        assertEquals(
            10,
            computeEffectivePauseSeconds(
                baseSeconds = 10,
                attemptsLast24h = 1,
                escalatingEnabled = false,
                peakHourBoostEnabled = true,
                isCurrentHourPeak = false,
            )
        )
        // Toggle disabled -> no bonus even in peak hour
        assertEquals(
            10,
            computeEffectivePauseSeconds(
                baseSeconds = 10,
                attemptsLast24h = 1,
                escalatingEnabled = false,
                peakHourBoostEnabled = false,
                isCurrentHourPeak = true,
            )
        )
        // Stacked with escalation: base 10 + 5 (3 attempts) + 10 (peak) = 25
        assertEquals(
            25,
            computeEffectivePauseSeconds(
                baseSeconds = 10,
                attemptsLast24h = 3,
                escalatingEnabled = true,
                peakHourBoostEnabled = true,
                isCurrentHourPeak = true,
            )
        )
        // Capped at 60: base 15 + 40 (17 attempts) + 10 (peak) = 65 -> 60
        assertEquals(
            60,
            computeEffectivePauseSeconds(
                baseSeconds = 15,
                attemptsLast24h = 17,
                escalatingEnabled = true,
                peakHourBoostEnabled = true,
                isCurrentHourPeak = true,
            )
        )
    }

    @Test
    fun nightLock_handlesOvernightSameDayDisabledAndEqualBoundaries() {
        // Disabled always false
        assertFalse(isNightLockActiveAt(enabled = false, startMinute = 23 * 60, endMinute = 7 * 60, currentMinuteOfDay = 0))
        // Equal start and end always false
        assertFalse(isNightLockActiveAt(enabled = true, startMinute = 22 * 60, endMinute = 22 * 60, currentMinuteOfDay = 22 * 60))

        // Overnight 23:00 -> 07:00
        assertFalse(isNightLockActiveAt(true, 23 * 60, 7 * 60, 22 * 60 + 59))
        assertTrue(isNightLockActiveAt(true, 23 * 60, 7 * 60, 23 * 60))
        assertTrue(isNightLockActiveAt(true, 23 * 60, 7 * 60, 0))
        assertTrue(isNightLockActiveAt(true, 23 * 60, 7 * 60, 6 * 60 + 59))
        assertFalse(isNightLockActiveAt(true, 23 * 60, 7 * 60, 7 * 60))
        assertFalse(isNightLockActiveAt(true, 23 * 60, 7 * 60, 12 * 60))

        // Same-day 01:00 -> 07:00
        assertFalse(isNightLockActiveAt(true, 1 * 60, 7 * 60, 0 * 60 + 59))
        assertTrue(isNightLockActiveAt(true, 1 * 60, 7 * 60, 1 * 60))
        assertTrue(isNightLockActiveAt(true, 1 * 60, 7 * 60, 6 * 60 + 59))
        assertFalse(isNightLockActiveAt(true, 1 * 60, 7 * 60, 7 * 60))
    }

    @Test
    fun formatMinuteOfDay_formatsAndClamps() {
        assertEquals("00:00", formatMinuteOfDay(-5))
        assertEquals("00:00", formatMinuteOfDay(0))
        assertEquals("07:05", formatMinuteOfDay(7 * 60 + 5))
        assertEquals("23:30", formatMinuteOfDay(23 * 60 + 30))
        assertEquals("23:59", formatMinuteOfDay(2000))
    }

    @Test
    fun nightLockClamping_limitsSessionBeforeNightStart() {
        val utc = TimeZone.getTimeZone("UTC")
        fun utcMs(hour: Int, minute: Int): Long = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.MARCH, 15, hour, minute, 0)
        }.timeInMillis

        val start = 23 * 60
        val end = 8 * 60

        // Disabled -> null / unchanged
        assertNull(minutesUntilNightLockStart(false, start, end, utcMs(22, 55), utc))
        assertEquals(20, clampSessionMinutesToNightLock(20, false, start, end, utcMs(22, 55), utc))

        // 22:55 with night lock at 23:00 -> 5 minutes left
        assertEquals(5, minutesUntilNightLockStart(true, start, end, utcMs(22, 55), utc))
        assertEquals(5, clampSessionMinutesToNightLock(20, true, start, end, utcMs(22, 55), utc))
        assertEquals(5, clampSessionMinutesToNightLock(5, true, start, end, utcMs(22, 55), utc))

        // 20:00 -> 180 minutes left, requested 20 stays 20
        assertEquals(180, minutesUntilNightLockStart(true, start, end, utcMs(20, 0), utc))
        assertEquals(20, clampSessionMinutesToNightLock(20, true, start, end, utcMs(20, 0), utc))

        // Inside night lock (23:30) -> 0 minutes left (clamped to 1 safety floor)
        assertEquals(0, minutesUntilNightLockStart(true, start, end, utcMs(23, 30), utc))
        assertEquals(1, clampSessionMinutesToNightLock(20, true, start, end, utcMs(23, 30), utc))
    }
}
