package com.example.pauseapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pauseapp.ui.theme.CanvasBlack
import com.example.pauseapp.ui.theme.Hairline
import com.example.pauseapp.ui.theme.InkPrimary
import com.example.pauseapp.ui.theme.InkSecondary
import com.example.pauseapp.ui.theme.MartianMonoFontFamily
import com.example.pauseapp.ui.theme.OnestFontFamily
import com.example.pauseapp.ui.theme.SignalAccent
import com.example.pauseapp.ui.theme.SurfaceCard
import com.example.pauseapp.ui.theme.SurfaceInset

@Composable
fun PermissionsSection(
    hasAccessibility: Boolean,
    hasOverlay: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenAppSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(SurfaceCard)
            .border(1.dp, SignalAccent.copy(alpha = 0.5f), shape)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "НАСТРОЙКА ДОСТУПА",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = SignalAccent
            )
            Text(
                text = "Нужно только для показа паузы. У Antidot нет доступа в интернет — пароли и переписки не читаются и не покидают телефон.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        PermissionRow(
            stepNumber = "01",
            title = "Спецвозможности",
            description = "Замечает открытие выбранных приложений",
            isGranted = hasAccessibility,
            buttonLabel = "Включить",
            onAction = onOpenAccessibility
        )

        if (!hasAccessibility) {
            HorizontalDivider(color = Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceInset)
                    .then(
                        if (onOpenAppSettings != null) {
                            Modifier.clickable(onClick = onOpenAppSettings)
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANDROID 13+ · ЕСЛИ ТУМБЛЕР СЕРЫЙ",
                        fontSize = 10.sp,
                        fontFamily = MartianMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        color = InkSecondary
                    )
                    if (onOpenAppSettings != null) {
                        Text(
                            text = "ОТКРЫТЬ →",
                            fontSize = 10.sp,
                            fontFamily = MartianMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                            color = InkPrimary
                        )
                    }
                }
                Text(
                    text = "О приложении Antidot → ⋮ (или внизу экрана) → Разрешить ограниченные настройки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        PermissionRow(
            stepNumber = "02",
            title = "Поверх других окон",
            description = "Показывает экран паузы поверх окна",
            isGranted = hasOverlay,
            buttonLabel = "Разрешить",
            onAction = onOpenOverlay
        )
    }
}

@Composable
private fun PermissionRow(
    stepNumber: String,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = if (isGranted) "✓" else stepNumber,
                fontSize = 12.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = if (isGranted) InkPrimary else SignalAccent
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontFamily = OnestFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = InkPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }

        if (isGranted) {
            Text(
                text = "OK",
                fontSize = 12.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = InkSecondary
            )
        } else {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = CanvasBlack
                )
            ) {
                Text(
                    text = buttonLabel,
                    fontFamily = OnestFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
