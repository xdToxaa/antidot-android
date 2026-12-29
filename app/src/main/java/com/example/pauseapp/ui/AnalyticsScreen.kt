package com.example.pauseapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pauseapp.data.AnalyticsSnapshot
import com.example.pauseapp.data.AppStat
import com.example.pauseapp.data.DailyStat
import com.example.pauseapp.data.HourStat
import com.example.pauseapp.data.InstalledApp
import com.example.pauseapp.data.formatAnonymousSummary
import com.example.pauseapp.data.formatSavedTimeShort
import com.example.pauseapp.ui.theme.CanvasBlack
import com.example.pauseapp.ui.theme.Hairline
import com.example.pauseapp.ui.theme.InkMuted
import com.example.pauseapp.ui.theme.InkPrimary
import com.example.pauseapp.ui.theme.InkSecondary
import com.example.pauseapp.ui.theme.MartianMonoFontFamily
import com.example.pauseapp.ui.theme.OnestFontFamily
import com.example.pauseapp.ui.theme.SignalAccent
import com.example.pauseapp.ui.theme.SurfaceCard
import com.example.pauseapp.ui.theme.SurfaceInset

private fun formatRussianPlural(count: Int, one: String, few: String, many: String): String {
    val safe = count.coerceAtLeast(0)
    val mod100 = safe % 100
    val mod10 = safe % 10
    val word = when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
    return "$safe $word"
}

private val OpenedBarColor = Color(0xFF333333)
private val CardShape = RoundedCornerShape(12.dp)

@Composable
fun AnalyticsScreen(
    snapshot: AnalyticsSnapshot?,
    appsByPackage: Map<String, InstalledApp>,
    onBack: () -> Unit,
    onShareSummary: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBlack)
            .systemBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            AnalyticsHeaderRow(
                onBack = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            )
        }

        if (snapshot == null) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = InkPrimary)
                }
            }
        } else {
            item(key = "kpi_grid") {
                KpiGridCard(
                    snapshot = snapshot,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "daily_chart") {
                DailyStackedBarCard(
                    dailyStats = snapshot.dailyStats7d,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "hourly_chart") {
                HourlyAutopilotCard(
                    hourlyStats = snapshot.hourlyDistribution7d,
                    peakHour = snapshot.peakHour,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "top_apps") {
                TopAppsCard(
                    topApps = snapshot.topApps7d,
                    appsByPackage = appsByPackage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "footer") {
                AnalyticsFooterSection(
                    snapshot = snapshot,
                    onShareSummary = { onShareSummary(formatAnonymousSummary(snapshot)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AnalyticsHeaderRow(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonShape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(buttonShape)
                .background(SurfaceCard)
                .border(1.dp, Hairline, buttonShape)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "←",
                fontSize = 16.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = InkPrimary,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Аналитика",
                fontSize = 22.sp,
                fontFamily = OnestFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                color = InkPrimary,
            )
            Text(
                text = "ЛОКАЛЬНАЯ БАЗА · 7 ДНЕЙ",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary,
            )
        }
    }
}

@Composable
private fun KpiGridCard(
    snapshot: AnalyticsSnapshot,
    modifier: Modifier = Modifier,
) {
    val peakHour = snapshot.peakHour

    Column(
        modifier = modifier
            .clip(CardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, CardShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            KpiCell(
                label = "УДЕРЖАНО (7Д)",
                value = "${snapshot.holdRate7dPercent}%",
                valueColor = InkPrimary,
                subtitle = "${snapshot.cancelledCount7d} из ${snapshot.totalAttempts7d}",
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Hairline),
            )
            KpiCell(
                label = "СЭКОНОМЛЕНО",
                value = formatSavedTimeShort(snapshot.estimatedMinutesSaved7d),
                valueColor = InkPrimary,
                subtitle = "~10 мин за отказ",
                modifier = Modifier.weight(1f),
            )
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            KpiCell(
                label = "СТРИК",
                value = "${snapshot.currentStreakDays.toString().padStart(2, '0')} ДН.",
                valueColor = InkPrimary,
                subtitle = "дней подряд",
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Hairline),
            )
            KpiCell(
                label = "ПИК АВТОПИЛОТА",
                value = if (peakHour != null) "${peakHour.toString().padStart(2, '0')}:00" else "—",
                valueColor = if (peakHour != null) SignalAccent else InkMuted,
                subtitle = if (peakHour != null) formatRussianPlural(snapshot.peakHourAttempts, "попытка", "попытки", "попыток") else "нет данных",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun KpiCell(
    label: String,
    value: String,
    valueColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontSize = 22.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.5).sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            fontSize = 11.sp,
            fontFamily = OnestFontFamily,
            fontWeight = FontWeight.Normal,
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DailyStackedBarCard(
    dailyStats: List<DailyStat>,
    modifier: Modifier = Modifier,
) {
    val maxTotal = remember(dailyStats) {
        dailyStats.maxOfOrNull { it.totalAttempts } ?: 0
    }

    Column(
        modifier = modifier
            .clip(CardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, CardShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "ДИНАМИКА · 7 ДНЕЙ",
            fontSize = 11.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = InkSecondary,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendItem(color = InkPrimary, label = "Удержался")
            LegendItem(color = OpenedBarColor, label = "Открыл")
        }

        if (dailyStats.isEmpty() || maxTotal == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Нет попыток за последние 7 дней",
                    fontSize = 13.sp,
                    fontFamily = OnestFontFamily,
                    color = InkMuted,
                )
            }
        } else {
            val barMaxHeight = 112.dp

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    dailyStats.forEach { stat ->
                        val total = stat.totalAttempts.coerceAtLeast(0)
                        val cancelled = stat.cancelledCount.coerceIn(0, total)
                        val opened = (total - cancelled).coerceAtLeast(0)
                        val barHeight = if (total > 0) {
                            (barMaxHeight * (total.toFloat() / maxTotal.toFloat())).coerceAtLeast(4.dp)
                        } else {
                            2.dp
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (total > 0) total.toString() else "",
                                fontSize = 10.sp,
                                fontFamily = MartianMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = InkSecondary,
                                maxLines = 1,
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barMaxHeight),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (total == 0) {
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(Hairline),
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .height(barHeight)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                                    ) {
                                        if (opened > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(opened.toFloat())
                                                    .background(OpenedBarColor),
                                            )
                                        }
                                        if (cancelled > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(cancelled.toFloat())
                                                    .background(InkPrimary),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Hairline, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dailyStats.forEach { stat ->
                        Text(
                            text = stat.dayLabel,
                            fontSize = 10.sp,
                            fontFamily = MartianMonoFontFamily,
                            fontWeight = FontWeight.Normal,
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontFamily = OnestFontFamily,
            color = InkSecondary,
        )
    }
}

@Composable
private fun HourlyAutopilotCard(
    hourlyStats: List<HourStat>,
    peakHour: Int?,
    modifier: Modifier = Modifier,
) {
    val hourCounts = remember(hourlyStats) {
        IntArray(24).also { counts ->
            hourlyStats.forEach { stat ->
                if (stat.hour in 0..23) {
                    counts[stat.hour] = stat.totalAttempts.coerceAtLeast(0)
                }
            }
        }
    }
    val maxAttempts = remember(hourCounts) {
        hourCounts.maxOrNull() ?: 0
    }

    Column(
        modifier = modifier
            .clip(CardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, CardShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ЧАСЫ АВТОПИЛОТА · 00–23",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary,
            )
            if (peakHour != null) {
                Text(
                    text = "${peakHour.toString().padStart(2, '0')}:00",
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = SignalAccent,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
            ) {
                val slotWidth = size.width / 24f
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(2.dp.toPx())
                val cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                val baselineHeight = 2.dp.toPx()
                val minBarHeight = 4.dp.toPx()

                for (hour in 0..23) {
                    val count = hourCounts[hour]
                    val left = hour * slotWidth + (slotWidth - barWidth) / 2f

                    if (count == 0 || maxAttempts == 0) {
                        drawRoundRect(
                            color = Hairline,
                            topLeft = Offset(left, size.height - baselineHeight),
                            size = Size(barWidth, baselineHeight),
                            cornerRadius = cornerRadius,
                        )
                    } else {
                        val barHeight = (size.height * (count.toFloat() / maxAttempts.toFloat()))
                            .coerceAtLeast(minBarHeight)
                        val barColor = if (hour == peakHour) {
                            SignalAccent
                        } else {
                            InkPrimary.copy(alpha = 0.72f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = cornerRadius,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("00", "06", "12", "18", "23").forEach { tick ->
                    Text(
                        text = tick,
                        fontSize = 10.sp,
                        fontFamily = MartianMonoFontFamily,
                        color = InkMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopAppsCard(
    topApps: List<AppStat>,
    appsByPackage: Map<String, InstalledApp>,
    modifier: Modifier = Modifier,
) {
    val displayedApps = remember(topApps) { topApps.take(5) }
    val maxAttempts = remember(displayedApps) {
        (displayedApps.maxOfOrNull { it.totalAttempts } ?: 0).coerceAtLeast(1)
    }

    Column(
        modifier = modifier
            .clip(CardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, CardShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "ТОП ПРИЛОЖЕНИЙ · 7 ДНЕЙ",
            fontSize = 11.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = InkSecondary,
        )

        if (displayedApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Пока нет данных по приложениям",
                    fontSize = 13.sp,
                    fontFamily = OnestFontFamily,
                    color = InkMuted,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                displayedApps.forEachIndexed { index, stat ->
                    TopAppRow(
                        stat = stat,
                        app = appsByPackage[stat.packageName],
                        maxAttempts = maxAttempts,
                        isTopRank = index == 0,
                    )
                    if (index < displayedApps.lastIndex) {
                        HorizontalDivider(color = Hairline, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAppRow(
    stat: AppStat,
    app: InstalledApp?,
    maxAttempts: Int,
    isTopRank: Boolean,
) {
    val label = app?.label?.takeIf { it.isNotBlank() } ?: stat.packageName
    val progressFraction = (stat.totalAttempts.toFloat() / maxAttempts.toFloat()).coerceIn(0f, 1f)
    val iconShape = RoundedCornerShape(8.dp)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (app?.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = label,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(iconShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(iconShape)
                        .background(SurfaceInset)
                        .border(1.dp, Hairline, iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label.firstOrNull()?.uppercase() ?: "?",
                        fontSize = 13.sp,
                        fontFamily = OnestFontFamily,
                        fontWeight = FontWeight.Medium,
                        color = InkPrimary,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontFamily = OnestFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatRussianPlural(stat.totalAttempts, "попытка", "попытки", "попыток")} · " +
                        formatRussianPlural(stat.cancelledCount, "удержание", "удержания", "удержаний"),
                    fontSize = 10.sp,
                    fontFamily = MartianMonoFontFamily,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = "${stat.holdRatePercent}%",
                fontSize = 12.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = InkPrimary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Hairline),
        ) {
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isTopRank) SignalAccent else InkPrimary),
                )
            }
        }
    }
}

@Composable
private fun AnalyticsFooterSection(
    snapshot: AnalyticsSnapshot,
    onShareSummary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "ЗА ВСЁ ВРЕМЯ: ${snapshot.totalAttemptsAllTime} ПОПЫТОК · " +
                "${snapshot.cancelledCountAllTime} УДЕРЖАНИЙ · " +
                formatSavedTimeShort(snapshot.estimatedMinutesSavedAllTime),
            fontSize = 10.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            lineHeight = 15.sp,
            color = InkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(CardShape)
                .background(SurfaceCard)
                .border(1.dp, Hairline, CardShape)
                .clickable(role = Role.Button, onClick = onShareSummary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Поделиться анонимной сводкой",
                fontSize = 14.sp,
                fontFamily = OnestFontFamily,
                fontWeight = FontWeight.Medium,
                color = InkPrimary,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
