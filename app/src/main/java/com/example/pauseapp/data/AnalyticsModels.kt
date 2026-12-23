package com.example.pauseapp.data

data class AttemptRecord(
    val packageName: String,
    val timestampMs: Long,
    val userCancelled: Boolean,
)

data class DailyStat(
    val dayLabel: String,
    val dateStartMs: Long,
    val totalAttempts: Int,
    val cancelledCount: Int,
)

data class AppStat(
    val packageName: String,
    val totalAttempts: Int,
    val cancelledCount: Int,
) {
    val holdRatePercent: Int
        get() = if (totalAttempts > 0) (cancelledCount * 100) / totalAttempts else 0
}

data class HourStat(
    val hour: Int,
    val totalAttempts: Int,
)

data class AnalyticsSnapshot(
    val totalAttempts7d: Int,
    val cancelledCount7d: Int,
    val totalAttemptsAllTime: Int,
    val cancelledCountAllTime: Int,
    val estimatedMinutesSavedAllTime: Int,
    val estimatedMinutesSaved7d: Int,
    val currentStreakDays: Int,
    val dailyStats7d: List<DailyStat>,
    val topApps7d: List<AppStat>,
    val hourlyDistribution7d: List<HourStat>,
    val peakHour: Int?,
    val peakHourAttempts: Int,
) {
    val holdRate7dPercent: Int
        get() = if (totalAttempts7d > 0) (cancelledCount7d * 100) / totalAttempts7d else 0

    val holdRateAllTimePercent: Int
        get() = if (totalAttemptsAllTime > 0) (cancelledCountAllTime * 100) / totalAttemptsAllTime else 0
}
