package com.example.pauseapp.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

const val MINUTES_SAVED_PER_CANCEL = 10

private data class DayKey(
    val year: Int,
    val dayOfYear: Int,
)

private fun Calendar.resetToStartOfDay() {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun Calendar.toDayKey(): DayKey = DayKey(
    year = get(Calendar.YEAR),
    dayOfYear = get(Calendar.DAY_OF_YEAR),
)

private fun russianDayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
    Calendar.MONDAY -> "ПН"
    Calendar.TUESDAY -> "ВТ"
    Calendar.WEDNESDAY -> "СР"
    Calendar.THURSDAY -> "ЧТ"
    Calendar.FRIDAY -> "ПТ"
    Calendar.SATURDAY -> "СБ"
    Calendar.SUNDAY -> "ВС"
    else -> ""
}

fun computeAnalyticsSnapshot(
    records: List<AttemptRecord>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): AnalyticsSnapshot {
    val dailyTotals = IntArray(7)
    val dailyCancels = IntArray(7)
    val dayStarts = LongArray(7)
    val dayLabels = Array(7) { "" }
    val dayIndexByKey = HashMap<DayKey, Int>(7)

    val cal = Calendar.getInstance(timeZone)
    for (index in 0 until 7) {
        val offsetFromToday = index - 6
        cal.timeInMillis = nowMs
        cal.resetToStartOfDay()
        cal.add(Calendar.DAY_OF_YEAR, offsetFromToday)
        cal.resetToStartOfDay()

        dayStarts[index] = cal.timeInMillis
        dayLabels[index] = russianDayLabel(cal.get(Calendar.DAY_OF_WEEK))
        dayIndexByKey[cal.toDayKey()] = index
    }

    val windowStartMs = dayStarts[0]
    val records7d = ArrayList<AttemptRecord>()
    var cancelledCountAllTime = 0
    val cancelledDayKeys = HashSet<DayKey>()

    for (record in records) {
        if (record.userCancelled) {
            cancelledCountAllTime++
            cal.timeInMillis = record.timestampMs
            cancelledDayKeys.add(cal.toDayKey())
        }
        if (record.timestampMs in windowStartMs..nowMs) {
            records7d.add(record)
        }
    }

    val hourlyCounts = IntArray(24)
    val appCounts = HashMap<String, IntArray>()
    var cancelledCount7d = 0

    for (record in records7d) {
        cal.timeInMillis = record.timestampMs
        val dayIndex = dayIndexByKey[cal.toDayKey()]
        if (dayIndex != null) {
            dailyTotals[dayIndex]++
            if (record.userCancelled) {
                dailyCancels[dayIndex]++
            }
        }
        if (record.userCancelled) {
            cancelledCount7d++
        }

        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour in 0..23) {
            hourlyCounts[hour]++
        }

        val counts = appCounts.getOrPut(record.packageName) { IntArray(2) }
        counts[0]++
        if (record.userCancelled) {
            counts[1]++
        }
    }

    val dailyStats7d = List(7) { index ->
        DailyStat(
            dayLabel = dayLabels[index],
            dateStartMs = dayStarts[index],
            totalAttempts = dailyTotals[index],
            cancelledCount = dailyCancels[index],
        )
    }

    val topApps7d = appCounts.entries
        .map { (pkg, counts) ->
            AppStat(
                packageName = pkg,
                totalAttempts = counts[0],
                cancelledCount = counts[1],
            )
        }
        .sortedWith(
            compareByDescending<AppStat> { it.totalAttempts }
                .thenBy { it.cancelledCount }
                .thenBy { it.packageName }
        )
        .take(5)

    val hourlyDistribution7d = List(24) { hour ->
        HourStat(
            hour = hour,
            totalAttempts = hourlyCounts[hour],
        )
    }

    val peakStat = hourlyDistribution7d.maxByOrNull { it.totalAttempts }
    val peakHourAttempts = peakStat?.totalAttempts ?: 0
    val peakHour = if (peakHourAttempts > 0) peakStat?.hour else null

    val currentStreakDays = computeStreakDays(cancelledDayKeys, nowMs, timeZone)

    return AnalyticsSnapshot(
        totalAttempts7d = records7d.size,
        cancelledCount7d = cancelledCount7d,
        totalAttemptsAllTime = records.size,
        cancelledCountAllTime = cancelledCountAllTime,
        estimatedMinutesSavedAllTime = cancelledCountAllTime * MINUTES_SAVED_PER_CANCEL,
        estimatedMinutesSaved7d = cancelledCount7d * MINUTES_SAVED_PER_CANCEL,
        currentStreakDays = currentStreakDays,
        dailyStats7d = dailyStats7d,
        topApps7d = topApps7d,
        hourlyDistribution7d = hourlyDistribution7d,
        peakHour = peakHour,
        peakHourAttempts = peakHourAttempts,
    )
}

private fun computeStreakDays(
    cancelledDayKeys: Set<DayKey>,
    nowMs: Long,
    timeZone: TimeZone,
): Int {
    if (cancelledDayKeys.isEmpty()) return 0

    val cursor = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        resetToStartOfDay()
    }

    if (cursor.toDayKey() !in cancelledDayKeys) {
        cursor.add(Calendar.DAY_OF_YEAR, -1)
        cursor.resetToStartOfDay()
        if (cursor.toDayKey() !in cancelledDayKeys) {
            return 0
        }
    }

    var streak = 0
    while (cursor.toDayKey() in cancelledDayKeys) {
        streak++
        cursor.add(Calendar.DAY_OF_YEAR, -1)
        cursor.resetToStartOfDay()
    }
    return streak
}

fun formatSavedTimeShort(minutes: Int): String {
    val safeMinutes = minutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val remainingMinutes = safeMinutes % 60
    return when {
        hours == 0 -> "$remainingMinutes МИН"
        remainingMinutes == 0 -> "${hours}Ч"
        else -> "${hours}Ч ${remainingMinutes}М"
    }
}

fun formatAnonymousSummary(snapshot: AnalyticsSnapshot): String {
    val lines = mutableListOf(
        "Antidot — сводка за 7 дней",
        "Попыток: ${snapshot.totalAttempts7d}",
        "Удержано: ${snapshot.cancelledCount7d} (${snapshot.holdRate7dPercent}%)",
        "Сэкономлено: ${formatSavedTimeShort(snapshot.estimatedMinutesSaved7d)}",
    )
    if (snapshot.peakHour != null) {
        val formattedHour = String.format(Locale.US, "%02d:00", snapshot.peakHour)
        lines.add("Пиковый час: $formattedHour (${snapshot.peakHourAttempts})")
    }
    lines.add("Серия: ${snapshot.currentStreakDays} дн.")
    lines.add(
        "За всё время: ${snapshot.totalAttemptsAllTime} попыток, " +
            "${snapshot.cancelledCountAllTime} удержано (${snapshot.holdRateAllTimePercent}%), " +
            formatSavedTimeShort(snapshot.estimatedMinutesSavedAllTime)
    )
    return lines.joinToString(separator = "\n")
}
