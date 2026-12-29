package com.example.pauseapp.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pauseapp.data.MAX_PAUSE_SECONDS
import com.example.pauseapp.ui.theme.CanvasBlack
import com.example.pauseapp.ui.theme.Hairline
import com.example.pauseapp.ui.theme.InkPrimary
import com.example.pauseapp.ui.theme.InkSecondary
import com.example.pauseapp.ui.theme.MartianMonoFontFamily
import com.example.pauseapp.ui.theme.OnestFontFamily
import com.example.pauseapp.ui.theme.SignalAccent
import com.example.pauseapp.ui.theme.SurfaceCard
import com.example.pauseapp.ui.theme.SurfaceInset
import kotlinx.coroutines.delay

private enum class BreathPhase(val label: String) {
    INHALE("Вдох"),
    EXHALE("Выдох"),
}

private fun triggerGentleVibration(context: Context): Boolean {
    return runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(45L, 90))
            true
        } else {
            false
        }
    }.getOrDefault(false)
}

@Composable
fun BreathingCurtain(
    appName: String,
    appIcon: ImageBitmap?,
    sessionKey: Int,
    durationSeconds: Int = 10,
    bonusSeconds: Int = 0,
    isPeakHourBoost: Boolean = false,
    onCompleted: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalSeconds = durationSeconds.coerceIn(5, MAX_PAUSE_SECONDS)
    val totalDurationMs = totalSeconds * 1_000
    val cycleCount = ((totalSeconds + 5) / 10).coerceAtLeast(1)
    val cycleDurationMs = totalDurationMs / cycleCount
    val inhaleMs = cycleDurationMs / 2
    val exhaleMs = cycleDurationMs - inhaleMs

    val progress = remember(sessionKey, totalSeconds) { Animatable(0f) }
    var phase by remember(sessionKey, totalSeconds) { mutableStateOf(BreathPhase.INHALE) }
    var remainingSeconds by remember(sessionKey, totalSeconds) { mutableIntStateOf(totalSeconds) }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(sessionKey, totalSeconds) {
        while (remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(sessionKey, totalSeconds) {
        val breathEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)
        progress.snapTo(0f)

        repeat(cycleCount) {
            phase = BreathPhase.INHALE
            if (!triggerGentleVibration(context)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = inhaleMs, easing = breathEasing)
            )

            phase = BreathPhase.EXHALE
            if (!triggerGentleVibration(context)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = exhaleMs, easing = breathEasing)
            )
        }

        onCompleted()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBlack)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillFraction = progress.value.coerceIn(0f, 1f)
            val curtainTop = size.height * (1f - fillFraction)
            if (fillFraction > 0.001f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF161616),
                            Color(0xFF0B0B0B),
                        ),
                        startY = curtainTop,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, curtainTop),
                    size = Size(size.width, size.height - curtainTop)
                )

                val glowBottom = (curtainTop + 48.dp.toPx()).coerceAtMost(size.height)
                if (glowBottom > curtainTop) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                InkPrimary.copy(alpha = 0.08f),
                                Color.Transparent,
                            ),
                            startY = curtainTop,
                            endY = glowBottom
                        ),
                        topLeft = Offset(0f, curtainTop),
                        size = Size(size.width, glowBottom - curtainTop)
                    )
                }

                drawLine(
                    color = InkPrimary,
                    start = Offset(0f, curtainTop),
                    end = Offset(size.width, curtainTop),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = appName,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceInset),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = appName.firstOrNull()?.uppercase() ?: "?",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SignalAccent)
                    )
                    Text(
                        text = when {
                            isPeakHourBoost && bonusSeconds > 0 -> "${appName.uppercase()} · ПИК · +${bonusSeconds}С"
                            bonusSeconds > 0 -> "${appName.uppercase()} · +${bonusSeconds}С"
                            else -> "${appName.uppercase()} · ДЫХАНИЕ"
                        },
                        fontSize = 11.sp,
                        fontFamily = MartianMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                        color = InkSecondary
                    )
                }
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedContent(
                    targetState = phase,
                    label = "breath_phase"
                ) { currentPhase ->
                    Text(
                        text = currentPhase.label,
                        fontSize = 40.sp,
                        fontFamily = OnestFontFamily,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = remainingSeconds.toString().padStart(2, '0'),
                    fontSize = 22.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Normal,
                    color = InkSecondary
                )
            }

            val buttonShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(buttonShape)
                    .background(SurfaceCard)
                    .border(1.dp, Hairline, buttonShape)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Передумал, закрыть",
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = InkSecondary
                )
            }
        }
    }
}
