package com.example.pauseapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AnalyticsMetricsTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMs(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 12,
        minute: Int = 0,
        second: Int = 0,
        ms: Int = 0,
    ): Long = Calendar.getInstance(utc).apply {
        clear()
        set(year, month - 1, day, hour, minute, second)
        set(Calendar.MILLISECOND, ms)
    }.timeInMillis

    @Test
    fun emptyRecords_returnsZeroedSnapshotAndNullPeakHour() {
        // Sunday 2026-03-15 15:00 UTC
        val now = utcMs(2026, 3, 15, 15, 0)
        val snapshot = computeAnalyticsSnapshot(emptyList(), now, utc)

        assertEquals(0, snapshot.totalAttempts7d)
        assertEquals(0, snapshot.cancelledCount7d)
        assertEquals(0, snapshot.totalAttemptsAllTime)
        assertEquals(0, snapshot.cancelledCountAllTime)
        assertEquals(0, snapshot.estimatedMinutesSaved7d)
        assertEquals(0, snapshot.estimatedMinutesSavedAllTime)
        assertEquals(0, snapshot.holdRate7dPercent)
        assertEquals(0, snapshot.holdRateAllTimePercent)
        assertEquals(0, snapshot.currentStreakDays)
        assertEquals(7, snapshot.dailyStats7d.size)
        assertEquals(listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС"), snapshot.dailyStats7d.map { it.dayLabel })
        assertTrue(snapshot.topApps7d.isEmpty())
        assertEquals(24, snapshot.hourlyDistribution7d.size)
        assertTrue(snapshot.hourlyDistribution7d.all { it.totalAttempts == 0 })
        assertNull(snapshot.peakHour)
        assertEquals(0, snapshot.peakHourAttempts)
    }

    @Test
    fun sevenDayWindow_excludesOlderRecordsAndMapsRussianLabels() {
        // Sunday 2026-03-15 20:00 UTC -> buckets: Mon 9 .. Sun 15
        val now = utcMs(2026, 3, 15, 20, 0)
        val records = listOf(
            // Older than 7d window (2026-03-08 23:59:59.999)
            AttemptRecord("com.old.app", utcMs(2026, 3, 8, 23, 59, 59, 999), true),
            // Exact start of window (Monday 2026-03-09 00:00:00.000)
            AttemptRecord("com.alpha", utcMs(2026, 3, 9, 0, 0, 0, 0), true),
            // Wednesday 2026-03-11
            AttemptRecord("com.alpha", utcMs(2026, 3, 11, 10, 0), false),
            AttemptRecord("com.alpha", utcMs(2026, 3, 11, 14, 0), true),
            // Sunday 2026-03-15 (today)
            AttemptRecord("com.beta", now, false),
            // After nowMs -> excluded from 7d, counted in all-time
            AttemptRecord("com.future", utcMs(2026, 3, 15, 20, 0, 0, 1), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)

        assertEquals(4, snapshot.totalAttempts7d)
        assertEquals(2, snapshot.cancelledCount7d)
        assertEquals(6, snapshot.totalAttemptsAllTime)
        assertEquals(4, snapshot.cancelledCountAllTime)
        assertEquals(2 * MINUTES_SAVED_PER_CANCEL, snapshot.estimatedMinutesSaved7d)
        assertEquals(4 * MINUTES_SAVED_PER_CANCEL, snapshot.estimatedMinutesSavedAllTime)

        assertEquals(listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС"), snapshot.dailyStats7d.map { it.dayLabel })
        assertEquals(utcMs(2026, 3, 9, 0, 0, 0, 0), snapshot.dailyStats7d[0].dateStartMs)
        assertEquals(1, snapshot.dailyStats7d[0].totalAttempts)
        assertEquals(1, snapshot.dailyStats7d[0].cancelledCount)
        assertEquals(0, snapshot.dailyStats7d[1].totalAttempts)
        assertEquals(2, snapshot.dailyStats7d[2].totalAttempts)
        assertEquals(1, snapshot.dailyStats7d[2].cancelledCount)
        assertEquals(1, snapshot.dailyStats7d[6].totalAttempts)
        assertEquals(0, snapshot.dailyStats7d[6].cancelledCount)
    }

    @Test
    fun holdRates_computeIntegerPercentagesCorrectly() {
        val now = utcMs(2026, 3, 15, 18, 0)
        val records = listOf(
            // Older: 2 cancelled out of 2
            AttemptRecord("com.a", utcMs(2026, 3, 1, 10, 0), true),
            AttemptRecord("com.a", utcMs(2026, 3, 2, 10, 0), true),
            // 7d: 1 cancelled out of 3 -> 33%
            AttemptRecord("com.a", utcMs(2026, 3, 15, 9, 0), true),
            AttemptRecord("com.a", utcMs(2026, 3, 15, 10, 0), false),
            AttemptRecord("com.a", utcMs(2026, 3, 15, 11, 0), false),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)

        assertEquals(33, snapshot.holdRate7dPercent)
        assertEquals(60, snapshot.holdRateAllTimePercent) // 3 / 5 = 60%
        assertEquals(33, snapshot.topApps7d.single().holdRatePercent)
        assertEquals(0, AppStat("com.empty", 0, 0).holdRatePercent)
    }

    @Test
    fun topApps7d_sortsByTotalDescCancelledAscPackageAscAndCapsAtFive() {
        val now = utcMs(2026, 3, 15, 18, 0)
        val records = buildList {
            // pkg.e: 4 total, 1 cancel
            repeat(1) { add(AttemptRecord("pkg.e", now - 1000, true)) }
            repeat(3) { add(AttemptRecord("pkg.e", now - 2000, false)) }
            // pkg.c: 3 total, 0 cancel (beats pkg.b and pkg.a)
            repeat(3) { add(AttemptRecord("pkg.c", now - 3000, false)) }
            // pkg.b: 3 total, 1 cancel (loses tiebreak to pkg.a on name)
            repeat(1) { add(AttemptRecord("pkg.b", now - 4000, true)) }
            repeat(2) { add(AttemptRecord("pkg.b", now - 5000, false)) }
            // pkg.a: 3 total, 1 cancel
            repeat(1) { add(AttemptRecord("pkg.a", now - 6000, true)) }
            repeat(2) { add(AttemptRecord("pkg.a", now - 7000, false)) }
            // pkg.d: 2 total, 0 cancel
            repeat(2) { add(AttemptRecord("pkg.d", now - 8000, false)) }
            // pkg.f: 1 total, 0 cancel (should be dropped by take(5))
            add(AttemptRecord("pkg.f", now - 9000, false))
        }

        val snapshot = computeAnalyticsSnapshot(records, now, utc)

        assertEquals(5, snapshot.topApps7d.size)
        assertEquals(
            listOf("pkg.e", "pkg.c", "pkg.a", "pkg.b", "pkg.d"),
            snapshot.topApps7d.map { it.packageName },
        )
    }

    @Test
    fun hourlyDistribution_countsHoursAndIdentifiesPeakHour() {
        val now = utcMs(2026, 3, 15, 23, 59)
        val records = listOf(
            AttemptRecord("com.x", utcMs(2026, 3, 10, 8, 15), true),
            AttemptRecord("com.x", utcMs(2026, 3, 12, 22, 5), false),
            AttemptRecord("com.x", utcMs(2026, 3, 13, 22, 45), true),
            AttemptRecord("com.x", utcMs(2026, 3, 14, 22, 59), false),
            AttemptRecord("com.x", utcMs(2026, 3, 15, 0, 10), false),
            // Outside 7d window -> ignored for hourly stats
            AttemptRecord("com.x", utcMs(2026, 3, 1, 8, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 2, 8, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 3, 8, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 4, 8, 0), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)

        assertEquals(24, snapshot.hourlyDistribution7d.size)
        assertEquals(1, snapshot.hourlyDistribution7d[0].totalAttempts)
        assertEquals(1, snapshot.hourlyDistribution7d[8].totalAttempts)
        assertEquals(3, snapshot.hourlyDistribution7d[22].totalAttempts)
        assertEquals(22, snapshot.peakHour)
        assertEquals(3, snapshot.peakHourAttempts)
    }

    @Test
    fun streak_activeTodayCountsConsecutiveBackwardsDays() {
        val now = utcMs(2026, 3, 15, 18, 0)
        val records = listOf(
            AttemptRecord("com.x", utcMs(2026, 3, 15, 9, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 14, 12, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 13, 23, 0), true),
            // Uncancelled attempt on March 12 must not extend streak
            AttemptRecord("com.x", utcMs(2026, 3, 12, 12, 0), false),
            AttemptRecord("com.x", utcMs(2026, 3, 11, 12, 0), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)
        assertEquals(3, snapshot.currentStreakDays)
    }

    @Test
    fun streak_activeYesterdayWithZeroTodayCountsFromYesterday() {
        val now = utcMs(2026, 3, 15, 18, 0)
        val records = listOf(
            AttemptRecord("com.x", utcMs(2026, 3, 15, 10, 0), false),
            AttemptRecord("com.x", utcMs(2026, 3, 14, 12, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 13, 8, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 12, 23, 59), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)
        assertEquals(3, snapshot.currentStreakDays)
    }

    @Test
    fun streak_brokenWhenTodayAndYesterdayHaveNoCancels() {
        val now = utcMs(2026, 3, 15, 18, 0)
        val records = listOf(
            AttemptRecord("com.x", utcMs(2026, 3, 13, 12, 0), true),
            AttemptRecord("com.x", utcMs(2026, 3, 12, 12, 0), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)
        assertEquals(0, snapshot.currentStreakDays)
    }

    @Test
    fun streak_handlesYearBoundary() {
        val now = utcMs(2026, 1, 2, 10, 0)
        val records = listOf(
            AttemptRecord("com.x", utcMs(2026, 1, 2, 8, 0), true),
            AttemptRecord("com.x", utcMs(2026, 1, 1, 12, 0), true),
            AttemptRecord("com.x", utcMs(2025, 12, 31, 22, 0), true),
            AttemptRecord("com.x", utcMs(2025, 12, 30, 15, 0), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)
        assertEquals(4, snapshot.currentStreakDays)
    }

    @Test
    fun formatSavedTimeShort_handlesEdgeCases() {
        assertEquals("0 МИН", formatSavedTimeShort(-15))
        assertEquals("0 МИН", formatSavedTimeShort(0))
        assertEquals("40 МИН", formatSavedTimeShort(40))
        assertEquals("1Ч", formatSavedTimeShort(60))
        assertEquals("2Ч 50М", formatSavedTimeShort(170))
    }

    @Test
    fun formatAnonymousSummary_includesMetricsAndExcludesPackageNames() {
        val now = utcMs(2026, 3, 15, 21, 0)
        val secretPkg1 = "com.instagram.android"
        val secretPkg2 = "com.zhiliaoapp.musically"
        val records = listOf(
            AttemptRecord(secretPkg1, utcMs(2026, 3, 15, 20, 0), true),
            AttemptRecord(secretPkg1, utcMs(2026, 3, 15, 20, 30), false),
            AttemptRecord(secretPkg2, utcMs(2026, 3, 14, 15, 0), true),
            AttemptRecord(secretPkg2, utcMs(2026, 3, 1, 12, 0), true),
        )

        val snapshot = computeAnalyticsSnapshot(records, now, utc)
        val summary = formatAnonymousSummary(snapshot)

        assertFalse(summary.contains(secretPkg1))
        assertFalse(summary.contains(secretPkg2))
        assertFalse(summary.contains("instagram", ignoreCase = true))
        assertFalse(summary.contains("musically", ignoreCase = true))
        assertTrue(summary.contains("3"))
        assertTrue(summary.contains("66%"))
        assertTrue(summary.contains("20 МИН"))
        assertTrue(summary.contains("20:00"))
        assertTrue(summary.contains("2 дн."))
        assertTrue(summary.contains("30 МИН"))
    }
}
