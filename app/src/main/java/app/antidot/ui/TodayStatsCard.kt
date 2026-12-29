package app.antidot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antidot.data.TodayStats
import app.antidot.ui.theme.Hairline
import app.antidot.ui.theme.InkMuted
import app.antidot.ui.theme.InkPrimary
import app.antidot.ui.theme.InkSecondary
import app.antidot.ui.theme.MartianMonoFontFamily
import app.antidot.ui.theme.SurfaceCard

@Composable
fun TodayStatsCard(
    stats: TodayStats,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val holdRate = if (stats.totalAttempts > 0) {
        (stats.cancelledCount * 100) / stats.totalAttempts
    } else {
        0
    }
    val progressFraction = if (stats.totalAttempts > 0) {
        (stats.cancelledCount.toFloat() / stats.totalAttempts.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(SurfaceCard)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(1.dp, Hairline, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "СЕГОДНЯ",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary
            )

            Text(
                text = "$holdRate% УДЕРЖАНО",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = if (stats.totalAttempts > 0) InkPrimary else InkMuted
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stats.totalAttempts.toString().padStart(2, '0'),
                    fontSize = 32.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp,
                    color = InkPrimary
                )
                Text(
                    text = "ПЕРЕХВАЧЕНО",
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = InkSecondary
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Hairline)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stats.cancelledCount.toString().padStart(2, '0'),
                    fontSize = 32.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp,
                    color = InkPrimary
                )
                Text(
                    text = "УДЕРЖАЛСЯ",
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = InkSecondary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Hairline)
        ) {
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(InkPrimary)
                )
            }
        }

        if (onClick != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "АНАЛИТИКА →",
                    fontSize = 10.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = InkSecondary
                )
            }
        }
    }
}
