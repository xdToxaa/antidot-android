package com.example.pauseapp.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

const val MINUTES_SAVED_PER_CANCEL = 10
const val PEAK_HOUR_MIN_ATTEMPTS = 3
const val PEAK_HOUR_MAX_SLOTS = 6
const val PEAK_HOUR_RELATIVE_THRESHOLD = 0.6f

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

fun computeCurrentStreakDays(
    cancelledTimestampsMs: List<Long>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Int {
    if (cancelledTimestampsMs.isEmpty()) return 0
    val cal = Calendar.getInstance(timeZone)
    val cancelledDayKeys = HashSet<DayKey>()
    for (timestampMs in cancelledTimestampsMs) {
        cal.timeInMillis = timestampMs
        cancelledDayKeys.add(cal.toDayKey())
    }
    return computeStreakDays(cancelledDayKeys, nowMs, timeZone)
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

fun computePeakAutopilotHours(
    records: List<AttemptRecord>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Set<Int> {
    if (records.isEmpty()) return emptySet()
    val cal = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        resetToStartOfDay()
        add(Calendar.DAY_OF_YEAR, -6)
        resetToStartOfDay()
    }
    val windowStartMs = cal.timeInMillis
    val hourlyCounts = IntArray(24)
    for (record in records) {
        if (record.timestampMs in windowStartMs..nowMs) {
            cal.timeInMillis = record.timestampMs
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            if (hour in 0..23) {
                hourlyCounts[hour]++
            }
        }
    }
    val maxCount = hourlyCounts.maxOrNull() ?: 0
    if (maxCount < PEAK_HOUR_MIN_ATTEMPTS) return emptySet()
    val minRequired = maxOf(
        PEAK_HOUR_MIN_ATTEMPTS,
        ceil(maxCount * PEAK_HOUR_RELATIVE_THRESHOLD).toInt()
    )
    return (0..23)
        .filter { hourlyCounts[it] >= minRequired }
        .sortedWith(compareByDescending<Int> { hourlyCounts[it] }.thenBy { it })
        .take(PEAK_HOUR_MAX_SLOTS)
        .toSet()
}

fun formatPeakHoursLabel(peakHours: Set<Int>): String {
    if (peakHours.isEmpty()) return "Нужно 3+ попыток в один час за 7д"
    val formatted = peakHours.sorted().joinToString(", ") {
        String.format(Locale.US, "%02d:00", it)
    }
    return "Пик: $formatted (+${PEAK_HOUR_BONUS_SECONDS}с)"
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
    val opened7d = (snapshot.totalAttempts7d - snapshot.cancelledCount7d).coerceAtLeast(0)
    val lines = mutableListOf(
        "Antidot — анонимная сводка за 7 дней",
    )

    if (snapshot.totalAttempts7d > 0 && snapshot.dailyStats7d.isNotEmpty()) {
        val avgPerDay = String.format(Locale.US, "%.1f", snapshot.totalAttempts7d / 7.0)
        val maxDay = snapshot.dailyStats7d.maxByOrNull { it.totalAttempts }
        val minDay = snapshot.dailyStats7d.minByOrNull { it.totalAttempts }
        if (maxDay != null && minDay != null) {
            lines.add(
                "Попыток: ${snapshot.totalAttempts7d} (~$avgPerDay/день · " +
                    "макс ${maxDay.totalAttempts} в ${maxDay.dayLabel}, " +
                    "мин ${minDay.totalAttempts} в ${minDay.dayLabel})"
            )
        } else {
            lines.add("Попыток: ${snapshot.totalAttempts7d}")
        }
    } else {
        lines.add("Попыток: ${snapshot.totalAttempts7d}")
    }

    lines.add(
        "Удержано: ${snapshot.cancelledCount7d} (${snapshot.holdRate7dPercent}%) · Открыто: $opened7d"
    )
    lines.add(
        "Сэкономлено: ${formatSavedTimeShort(snapshot.estimatedMinutesSaved7d)} · Серия: ${snapshot.currentStreakDays} дн."
    )

    if (snapshot.dailyStats7d.isNotEmpty()) {
        lines.add("")
        lines.add("По дням (попытки/удержания):")
        lines.add(
            snapshot.dailyStats7d.joinToString(separator = " · ") {
                "${it.dayLabel} ${it.totalAttempts}/${it.cancelledCount}"
            }
        )
    }

    if (snapshot.totalAttempts7d > 0) {
        val night = snapshot.hourlyDistribution7d.filter { it.hour in 0..5 }.sumOf { it.totalAttempts }
        val morning = snapshot.hourlyDistribution7d.filter { it.hour in 6..11 }.sumOf { it.totalAttempts }
        val day = snapshot.hourlyDistribution7d.filter { it.hour in 12..17 }.sumOf { it.totalAttempts }
        val evening = snapshot.hourlyDistribution7d.filter { it.hour in 18..23 }.sumOf { it.totalAttempts }
        lines.add("")
        lines.add("Время суток:")
        lines.add(
            "Ночь (00–05): $night · Утро (06–11): $morning · День (12–17): $day · Вечер (18–23): $evening"
        )

        val maxHourAttempts = snapshot.hourlyDistribution7d.maxOfOrNull { it.totalAttempts } ?: 0
        val qualifyingPeaks = if (maxHourAttempts >= PEAK_HOUR_MIN_ATTEMPTS) {
            val minRequired = maxOf(
                PEAK_HOUR_MIN_ATTEMPTS,
                ceil(maxHourAttempts * PEAK_HOUR_RELATIVE_THRESHOLD).toInt()
            )
            snapshot.hourlyDistribution7d
                .filter { it.totalAttempts >= minRequired }
                .sortedWith(compareByDescending<HourStat> { it.totalAttempts }.thenBy { it.hour })
                .take(PEAK_HOUR_MAX_SLOTS)
        } else {
            emptyList()
        }

        if (qualifyingPeaks.isNotEmpty()) {
            val formattedPeaks = qualifyingPeaks.joinToString(separator = ", ") {
                "${String.format(Locale.US, "%02d:00", it.hour)} (${it.totalAttempts})"
            }
            lines.add("Пиковые часы: $formattedPeaks")
        } else if (snapshot.peakHour != null) {
            val formattedHour = String.format(Locale.US, "%02d:00", snapshot.peakHour)
            lines.add("Пиковый час: $formattedHour (${snapshot.peakHourAttempts})")
        }
    }

    if (snapshot.topApps7d.isNotEmpty()) {
        val top = snapshot.topApps7d.take(3)
        lines.add("")
        lines.add("Концентрация (анонимно, топ-${top.size}):")
        lines.add(
            top.mapIndexed { index, stat ->
                "#${index + 1}: ${stat.totalAttempts} поп. (${stat.holdRatePercent}% удерж.)"
            }.joinToString(separator = " · ")
        )
    }

    lines.add("")
    lines.add(
        "За всё время: ${snapshot.totalAttemptsAllTime} попыток, " +
            "${snapshot.cancelledCountAllTime} удержано (${snapshot.holdRateAllTimePercent}%), " +
            formatSavedTimeShort(snapshot.estimatedMinutesSavedAllTime)
    )
    return lines.joinToString(separator = "\n")
}
