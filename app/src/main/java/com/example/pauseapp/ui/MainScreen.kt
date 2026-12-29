package com.example.pauseapp.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pauseapp.data.AnalyticsSnapshot
import com.example.pauseapp.data.AttemptStore
import com.example.pauseapp.data.InstalledApp
import com.example.pauseapp.data.MAX_PAUSE_SECONDS
import com.example.pauseapp.data.PEAK_HOUR_BONUS_SECONDS
import com.example.pauseapp.data.SettingsStore
import com.example.pauseapp.data.TodayStats
import com.example.pauseapp.data.formatMinuteOfDay
import com.example.pauseapp.data.formatPeakHoursLabel
import com.example.pauseapp.data.isNightLockActiveNow
import com.example.pauseapp.data.loadInstalledApps
import com.example.pauseapp.permissions.hasOverlayPermission
import com.example.pauseapp.permissions.isAccessibilityServiceEnabled
import com.example.pauseapp.permissions.openAccessibilitySettings
import com.example.pauseapp.permissions.openAppDetailsSettings
import com.example.pauseapp.permissions.openOverlayPermissionSettings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class NightTimeTarget {
    START,
    END,
}

private sealed interface PendingFrictionAction {
    data class DisableApp(val packageName: String, val label: String) : PendingFrictionAction
    data object DisableNightLock : PendingFrictionAction
    data class EditNightTime(val target: NightTimeTarget) : PendingFrictionAction
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsStore(context) }
    val attemptStore = remember(context) { AttemptStore.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var protectedPackages by remember { mutableStateOf(settingsStore.getProtectedPackages()) }
    var pauseDurationSeconds by remember { mutableIntStateOf(settingsStore.getPauseDurationSeconds()) }
    var escalatingPauseEnabled by remember { mutableStateOf(settingsStore.isEscalatingPauseEnabled()) }
    var peakHourBoostEnabled by remember { mutableStateOf(settingsStore.isPeakHourBoostEnabled()) }
    var peakAutopilotHours by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var nightLockEnabled by remember { mutableStateOf(settingsStore.isNightLockEnabled()) }
    var nightLockStartMinute by remember { mutableIntStateOf(settingsStore.getNightLockStartMinute()) }
    var nightLockEndMinute by remember { mutableIntStateOf(settingsStore.getNightLockEndMinute()) }
    var currentStreakDays by remember { mutableIntStateOf(0) }
    var showStreakDialog by remember { mutableStateOf(false) }
    var editingNightTimeTarget by remember { mutableStateOf<NightTimeTarget?>(null) }
    var pendingFrictionAction by remember { mutableStateOf<PendingFrictionAction?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var hasOverlay by remember { mutableStateOf(hasOverlayPermission(context)) }
    var todayStats by remember { mutableStateOf(TodayStats(0, 0)) }
    var showAnalytics by remember { mutableStateOf(false) }
    var analyticsSnapshot by remember { mutableStateOf<AnalyticsSnapshot?>(null) }

    BackHandler(enabled = showAnalytics) {
        showAnalytics = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccessibility = isAccessibilityServiceEnabled(context)
                hasOverlay = hasOverlayPermission(context)
                coroutineScope.launch(Dispatchers.IO) {
                    val freshStats = attemptStore.getTodayStats()
                    val freshStreak = attemptStore.getCurrentStreakDays()
                    val freshPeakHours = attemptStore.getPeakAutopilotHours()
                    val freshSnapshot = if (showAnalytics) {
                        attemptStore.getAnalyticsSnapshot()
                    } else {
                        null
                    }
                    withContext(Dispatchers.Main) {
                        todayStats = freshStats
                        currentStreakDays = freshStreak
                        peakAutopilotHours = freshPeakHours
                        if (freshSnapshot != null) {
                            analyticsSnapshot = freshSnapshot
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(showAnalytics) {
        if (showAnalytics) {
            analyticsSnapshot = withContext(Dispatchers.IO) {
                attemptStore.getAnalyticsSnapshot()
            }
        }
    }

    LaunchedEffect(Unit) {
        val (freshStats, freshStreak, freshPeakHours) = withContext(Dispatchers.IO) {
            Triple(
                attemptStore.getTodayStats(),
                attemptStore.getCurrentStreakDays(),
                attemptStore.getPeakAutopilotHours(),
            )
        }
        todayStats = freshStats
        currentStreakDays = freshStreak
        peakAutopilotHours = freshPeakHours
        apps = withContext(Dispatchers.IO) {
            loadInstalledApps(context)
        }
        isLoading = false
    }

    val displayedApps = remember(apps, protectedPackages, searchQuery) {
        val query = searchQuery.trim()
        val filtered = if (query.isBlank()) {
            apps
        } else {
            apps.filter { app ->
                app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
            }
        }
        filtered.sortedBy { it.label.lowercase() }
    }

    val protectedList = remember(displayedApps, protectedPackages) {
        displayedApps.filter { it.packageName in protectedPackages }
    }
    val otherList = remember(displayedApps, protectedPackages) {
        displayedApps.filter { it.packageName !in protectedPackages }
    }
    val allPermissionsGranted = hasAccessibility && hasOverlay
    val isNightLockActive = isNightLockActiveNow(
        enabled = nightLockEnabled,
        startMinute = nightLockStartMinute,
        endMinute = nightLockEndMinute,
    )
    val appsByPackage = remember(apps) { apps.associateBy { it.packageName } }

    if (showStreakDialog) {
        StreakInfoDialog(
            streakDays = currentStreakDays,
            cancelledToday = todayStats.cancelledCount,
            onDismiss = { showStreakDialog = false },
        )
    }

    val currentFriction = pendingFrictionAction
    if (currentFriction != null) {
        when (currentFriction) {
            is PendingFrictionAction.DisableApp -> {
                HoldConfirmDialog(
                    title = "СНЯТЬ ЗАЩИТУ",
                    message = "Убрать «${currentFriction.label}» из списка защищённых приложений?",
                    holdDurationMs = 3_000,
                    holdLabel = "Удерживай 3с, чтобы снять",
                    cancelLabel = "Оставить защиту",
                    onConfirmed = {
                        protectedPackages = settingsStore.setPackageProtected(
                            packageName = currentFriction.packageName,
                            enabled = false,
                        )
                        pendingFrictionAction = null
                    },
                    onDismiss = { pendingFrictionAction = null },
                )
            }

            PendingFrictionAction.DisableNightLock -> {
                HoldConfirmDialog(
                    title = "НОЧНОЙ ЗАМОК АКТИВЕН",
                    message = "Сейчас время отдыха (до ${formatMinuteOfDay(nightLockEndMinute)}). Отключить ночной замок?",
                    holdDurationMs = 5_000,
                    holdLabel = "Удерживай 5с, чтобы отключить",
                    cancelLabel = "Оставить замок",
                    onConfirmed = {
                        nightLockEnabled = false
                        settingsStore.setNightLockEnabled(false)
                        pendingFrictionAction = null
                    },
                    onDismiss = { pendingFrictionAction = null },
                )
            }

            is PendingFrictionAction.EditNightTime -> {
                HoldConfirmDialog(
                    title = "НОЧНОЙ ЗАМОК АКТИВЕН",
                    message = "Сейчас время отдыха (до ${formatMinuteOfDay(nightLockEndMinute)}). Изменить границы ночного замка?",
                    holdDurationMs = 5_000,
                    holdLabel = "Удерживай 5с, чтобы изменить",
                    cancelLabel = "Оставить как есть",
                    onConfirmed = {
                        pendingFrictionAction = null
                        editingNightTimeTarget = currentFriction.target
                    },
                    onDismiss = { pendingFrictionAction = null },
                )
            }
        }
    }

    val currentTarget = editingNightTimeTarget
    if (currentTarget != null) {
        val isStart = currentTarget == NightTimeTarget.START
        NightTimePickerDialog(
            title = if (isStart) "НАЧАЛО НОЧНОГО ЗАМКА" else "КОНЕЦ НОЧНОГО ЗАМКА",
            initialMinuteOfDay = if (isStart) nightLockStartMinute else nightLockEndMinute,
            onDismiss = { editingNightTimeTarget = null },
            onConfirm = { chosenMinute ->
                if (isStart) {
                    nightLockStartMinute = chosenMinute
                    settingsStore.setNightLockStartMinute(chosenMinute)
                } else {
                    nightLockEndMinute = chosenMinute
                    settingsStore.setNightLockEndMinute(chosenMinute)
                }
                editingNightTimeTarget = null
            },
        )
    }

    Crossfade(
        targetState = showAnalytics,
        animationSpec = tween(durationMillis = 220),
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBlack),
        label = "main_analytics_nav"
    ) { showingAnalytics ->
        if (showingAnalytics) {
            AnalyticsScreen(
                snapshot = analyticsSnapshot,
                appsByPackage = appsByPackage,
                onBack = { showAnalytics = false },
                onShareSummary = { text -> shareText(context, text) }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasBlack)
                    .systemBarsPadding()
                    .imePadding(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
            ) {
        item(key = "header") {
            HeaderRow(
                protectedCount = protectedPackages.size,
                allPermissionsGranted = allPermissionsGranted,
                isNightLockActive = isNightLockActive,
                streakDays = currentStreakDays,
                onStreakClick = { showStreakDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )
        }

        if (!allPermissionsGranted) {
            item(key = "permissions") {
                PermissionsSection(
                    hasAccessibility = hasAccessibility,
                    hasOverlay = hasOverlay,
                    onOpenAccessibility = { openAccessibilitySettings(context) },
                    onOpenOverlay = { openOverlayPermissionSettings(context) },
                    onOpenAppSettings = { openAppDetailsSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp)
                )
            }
        }

        item(key = "stats") {
            TodayStatsCard(
                stats = todayStats,
                onClick = { showAnalytics = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )
        }

        item(key = "config") {
            PauseConfigCard(
                pauseDurationSeconds = pauseDurationSeconds,
                onDurationSelected = { seconds ->
                    pauseDurationSeconds = seconds
                    settingsStore.setPauseDurationSeconds(seconds)
                },
                escalatingPauseEnabled = escalatingPauseEnabled,
                onEscalatingToggle = { enabled ->
                    escalatingPauseEnabled = enabled
                    settingsStore.setEscalatingPauseEnabled(enabled)
                },
                peakHourBoostEnabled = peakHourBoostEnabled,
                peakAutopilotHours = peakAutopilotHours,
                onPeakHourBoostToggle = { enabled ->
                    peakHourBoostEnabled = enabled
                    settingsStore.setPeakHourBoostEnabled(enabled)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )
        }

        item(key = "night_lock") {
            NightLockCard(
                enabled = nightLockEnabled,
                startMinute = nightLockStartMinute,
                endMinute = nightLockEndMinute,
                onToggle = { enabled ->
                    if (!enabled && isNightLockActive) {
                        pendingFrictionAction = PendingFrictionAction.DisableNightLock
                    } else {
                        nightLockEnabled = enabled
                        settingsStore.setNightLockEnabled(enabled)
                    }
                },
                onPickStart = {
                    if (nightLockEnabled && isNightLockActive) {
                        pendingFrictionAction = PendingFrictionAction.EditNightTime(NightTimeTarget.START)
                    } else {
                        editingNightTimeTarget = NightTimeTarget.START
                    }
                },
                onPickEnd = {
                    if (nightLockEnabled && isNightLockActive) {
                        pendingFrictionAction = PendingFrictionAction.EditNightTime(NightTimeTarget.END)
                    } else {
                        editingNightTimeTarget = NightTimeTarget.END
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )
        }

        item(key = "search") {
            CompactSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )
        }

        when {
            isLoading -> {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = InkPrimary)
                    }
                }
            }

            displayedApps.isEmpty() -> {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Приложения не найдены",
                            color = InkSecondary
                        )
                    }
                }
            }

            else -> {
                if (protectedList.isNotEmpty()) {
                    item(key = "section_protected") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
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
                                    text = "ПОД ЗАЩИТОЙ [${protectedList.size}]",
                                    fontSize = 11.sp,
                                    fontFamily = MartianMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.5.sp,
                                    color = InkSecondary
                                )
                            }
                            HorizontalDivider(color = Hairline, thickness = 1.dp)
                        }
                    }
                    items(
                        items = protectedList,
                        key = { it.packageName }
                    ) { app ->
                        Column(modifier = Modifier.animateItem()) {
                            AppRow(
                                app = app,
                                isProtected = true,
                                onToggle = { enabled ->
                                    if (!enabled) {
                                        pendingFrictionAction = PendingFrictionAction.DisableApp(
                                            packageName = app.packageName,
                                            label = app.label,
                                        )
                                    } else {
                                        protectedPackages = settingsStore.setPackageProtected(
                                            packageName = app.packageName,
                                            enabled = true
                                        )
                                    }
                                }
                            )
                            HorizontalDivider(color = Hairline, thickness = 1.dp)
                        }
                    }
                }

                if (otherList.isNotEmpty()) {
                    item(key = "section_other") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "ВСЕ ПРИЛОЖЕНИЯ",
                                fontSize = 11.sp,
                                fontFamily = MartianMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.5.sp,
                                color = InkSecondary,
                                modifier = Modifier.padding(
                                    top = if (protectedList.isNotEmpty()) 20.dp else 4.dp,
                                    bottom = 8.dp
                                )
                            )
                            HorizontalDivider(color = Hairline, thickness = 1.dp)
                        }
                    }
                    items(
                        items = otherList,
                        key = { it.packageName }
                    ) { app ->
                        Column(modifier = Modifier.animateItem()) {
                            AppRow(
                                app = app,
                                isProtected = false,
                                onToggle = { enabled ->
                                    protectedPackages = settingsStore.setPackageProtected(
                                        packageName = app.packageName,
                                        enabled = enabled
                                    )
                                }
                            )
                            HorizontalDivider(color = Hairline, thickness = 1.dp)
                        }
                    }
                }
            }
        }
            }
        }
    }
}

private fun shareText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Поделиться сводкой Antidot")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

@Composable
private fun HeaderRow(
    protectedCount: Int,
    allPermissionsGranted: Boolean,
    isNightLockActive: Boolean,
    streakDays: Int,
    onStreakClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when {
        !allPermissionsGranted -> "НУЖНЫ ПРАВА"
        isNightLockActive -> "НОЧНОЙ ЗАМОК"
        else -> "АКТИВНО"
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Antidot",
                fontSize = 22.sp,
                fontFamily = OnestFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "ПОД ЗАЩИТОЙ · ${protectedCount.toString().padStart(2, '0')}",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StreakFlamePill(
                streakDays = streakDays,
                onClick = onStreakClick
            )

            val badgeShape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(SurfaceCard)
                    .border(1.dp, Hairline, badgeShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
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
                    text = statusText,
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = if (allPermissionsGranted) InkPrimary else SignalAccent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FlameCanvasIcon(
    active: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outer = Path().apply {
            moveTo(w * 0.52f, h * 0.06f)
            cubicTo(w * 0.54f, h * 0.28f, w * 0.88f, h * 0.36f, w * 0.88f, h * 0.64f)
            cubicTo(w * 0.88f, h * 0.85f, w * 0.72f, h * 0.96f, w * 0.50f, h * 0.96f)
            cubicTo(w * 0.28f, h * 0.96f, w * 0.12f, h * 0.85f, w * 0.12f, h * 0.64f)
            cubicTo(w * 0.12f, h * 0.50f, w * 0.20f, h * 0.39f, w * 0.30f, h * 0.33f)
            cubicTo(w * 0.29f, h * 0.43f, w * 0.34f, h * 0.48f, w * 0.39f, h * 0.46f)
            cubicTo(w * 0.36f, h * 0.28f, w * 0.43f, h * 0.16f, w * 0.52f, h * 0.06f)
            close()
        }
        drawPath(
            path = outer,
            color = if (active) SignalAccent else InkMuted
        )
        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.54f)
            cubicTo(w * 0.58f, h * 0.62f, w * 0.66f, h * 0.68f, w * 0.66f, h * 0.77f)
            cubicTo(w * 0.66f, h * 0.86f, w * 0.59f, h * 0.91f, w * 0.50f, h * 0.91f)
            cubicTo(w * 0.41f, h * 0.91f, w * 0.34f, h * 0.86f, w * 0.34f, h * 0.77f)
            cubicTo(w * 0.34f, h * 0.68f, w * 0.42f, h * 0.62f, w * 0.50f, h * 0.54f)
            close()
        }
        drawPath(
            path = inner,
            color = SurfaceCard
        )
    }
}

@Composable
private fun StreakFlamePill(
    streakDays: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = streakDays > 0
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlameCanvasIcon(active = active, size = 13.dp)
        Text(
            text = streakDays.toString(),
            fontSize = 11.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = if (active) InkPrimary else InkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(SurfaceCard)
            .border(1.dp, if (isFocused) InkSecondary else Hairline, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 1.6.dp.toPx()
            val radius = size.minDimension * 0.32f
            val cx = size.width * 0.42f
            val cy = size.height * 0.42f
            drawCircle(
                color = InkSecondary,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
            drawLine(
                color = InkSecondary,
                start = Offset(cx + radius * 0.72f, cy + radius * 0.72f),
                end = Offset(size.width * 0.9f, size.height * 0.9f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Поиск...",
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    color = InkSecondary
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    color = InkPrimary
                ),
                cursorBrush = SolidColor(InkPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
            )
        }

        if (query.isNotEmpty()) {
            Text(
                text = "✕",
                fontSize = 13.sp,
                color = InkSecondary,
                modifier = Modifier
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    isProtected: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onToggle(!isProtected) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Hairline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
            }
        }

        Text(
            text = app.label,
            fontFamily = OnestFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        PauseToggle(checked = isProtected)
    }
}

@Composable
private fun PauseToggle(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) InkPrimary else SurfaceInset,
        animationSpec = tween(durationMillis = 120, easing = EaseOut),
        label = "toggle_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) InkPrimary else Hairline,
        animationSpec = tween(durationMillis = 120, easing = EaseOut),
        label = "toggle_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) CanvasBlack else InkSecondary,
        animationSpec = tween(durationMillis = 120, easing = EaseOut),
        label = "toggle_thumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = tween(durationMillis = 120, easing = EaseOut),
        label = "toggle_offset"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .align(Alignment.CenterStart)
                .size(16.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
private fun PauseConfigCard(
    pauseDurationSeconds: Int,
    onDurationSelected: (Int) -> Unit,
    escalatingPauseEnabled: Boolean,
    onEscalatingToggle: (Boolean) -> Unit,
    peakHourBoostEnabled: Boolean,
    peakAutopilotHours: Set<Int>,
    onPeakHourBoostToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(12.dp)
    val badgeText = when {
        escalatingPauseEnabled -> "${pauseDurationSeconds}–${MAX_PAUSE_SECONDS}С"
        peakHourBoostEnabled -> "${pauseDurationSeconds}–${(pauseDurationSeconds + PEAK_HOUR_BONUS_SECONDS).coerceAtMost(MAX_PAUSE_SECONDS)}С"
        else -> "${pauseDurationSeconds}С"
    }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "СТОП-КРАН",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary
            )
            Text(
                text = badgeText,
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkPrimary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 10, 15).forEach { seconds ->
                SegmentPill(
                    label = "$seconds СЕК",
                    selected = pauseDurationSeconds == seconds,
                    onClick = { onDurationSelected(seconds) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Switch) { onEscalatingToggle(!escalatingPauseEnabled) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Усиливать при повторах",
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkPrimary
                )
                Text(
                    text = "+5с каждые 2 захода за 24ч · до ${MAX_PAUSE_SECONDS}с",
                    fontSize = 10.sp,
                    fontFamily = MartianMonoFontFamily,
                    color = InkSecondary
                )
            }
            PauseToggle(checked = escalatingPauseEnabled)
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Switch) { onPeakHourBoostToggle(!peakHourBoostEnabled) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Усиливать в пик автопилота",
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkPrimary
                )
                Text(
                    text = formatPeakHoursLabel(peakAutopilotHours),
                    fontSize = 10.sp,
                    fontFamily = MartianMonoFontFamily,
                    color = InkSecondary
                )
            }
            PauseToggle(checked = peakHourBoostEnabled)
        }
    }
}

@Composable
private fun NightLockCard(
    enabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    onToggle: (Boolean) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Switch) { onToggle(!enabled) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "НОЧНОЙ ЗАМОК",
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = InkSecondary
                )
                Text(
                    text = "Без кнопки «Открыть» в выбранные часы",
                    fontFamily = OnestFontFamily,
                    fontSize = 12.sp,
                    color = InkSecondary
                )
            }
            PauseToggle(checked = enabled)
        }

        HorizontalDivider(color = Hairline, thickness = 1.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NightTimePill(
                label = "С",
                timeText = formatMinuteOfDay(startMinute),
                onClick = onPickStart,
                modifier = Modifier.weight(1f)
            )
            NightTimePill(
                label = "ДО",
                timeText = formatMinuteOfDay(endMinute),
                onClick = onPickEnd,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NightTimePill(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(SurfaceInset)
            .border(1.dp, Hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = InkSecondary
        )
        Text(
            text = timeText,
            fontSize = 15.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            color = InkPrimary
        )
    }
}

@Composable
private fun HoldConfirmDialog(
    title: String,
    message: String,
    holdDurationMs: Int,
    holdLabel: String,
    cancelLabel: String,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val buttonShape = RoundedCornerShape(10.dp)
    var isHolding by remember(title, message) { mutableStateOf(false) }
    val holdProgress = remember(title, message) { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(isHolding, holdDurationMs) {
        if (isHolding) {
            val remainingMs = ((1f - holdProgress.value) * holdDurationMs.toFloat()).toInt().coerceAtLeast(1)
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            if (isHolding && holdProgress.value >= 0.999f) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isHolding = false
                onConfirmed()
            }
        } else {
            holdProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150)
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(SurfaceCard)
                .border(1.dp, Hairline, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = SignalAccent,
                textAlign = TextAlign.Center
            )

            Text(
                text = message,
                fontFamily = OnestFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(buttonShape)
                    .background(InkPrimary)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = cancelLabel,
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CanvasBlack
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(buttonShape)
                    .background(SurfaceInset)
                    .border(1.dp, if (isHolding) SignalAccent else Hairline, buttonShape)
                    .pointerInput(title, message) {
                        detectTapGestures(
                            onPress = {
                                isHolding = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isHolding = false
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(SignalAccent.copy(alpha = 0.24f))
                )
                Text(
                    text = if (isHolding) "Удерживай..." else holdLabel,
                    fontFamily = OnestFontFamily,
                    fontSize = 13.sp,
                    fontWeight = if (isHolding) FontWeight.Medium else FontWeight.Normal,
                    color = if (isHolding) InkPrimary else InkSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StreakInfoDialog(
    streakDays: Int,
    cancelledToday: Int,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val active = streakDays > 0
    val statusText = when {
        cancelledToday > 0 -> "Сегодня засчитан ✓ ($cancelledToday удерж.)"
        streakDays > 0 -> "Удержись 1 раз сегодня, чтобы продолжить серию"
        else -> "Удержись 1 раз сегодня, чтобы начать серию"
    }
    val statusColor = when {
        cancelledToday > 0 -> InkPrimary
        streakDays > 0 -> SignalAccent
        else -> InkSecondary
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(SurfaceCard)
                .border(1.dp, Hairline, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "СЕРИЯ ДНЕЙ",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlameCanvasIcon(active = active, size = 28.dp)
                Text(
                    text = "$streakDays ДН.",
                    fontSize = 28.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = InkPrimary
                )
            }

            Text(
                text = statusText,
                fontFamily = OnestFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = statusColor,
                textAlign = TextAlign.Center
            )

            HorizontalDivider(color = Hairline, thickness = 1.dp)

            Text(
                text = "Серия растёт, когда каждый день есть хотя бы один осознанный отказ.",
                fontFamily = OnestFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(InkPrimary)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Понятно",
                    fontFamily = OnestFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CanvasBlack
                )
            }
        }
    }
}

@Composable
private fun NightTimePickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val safeInitial = initialMinuteOfDay.coerceIn(0, 1439)
    var hour by remember(safeInitial) { mutableIntStateOf(safeInitial / 60) }
    var minute by remember(safeInitial) { mutableIntStateOf(safeInitial % 60) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(SurfaceCard)
                .border(1.dp, Hairline, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary
            )

            Text(
                text = formatMinuteOfDay(hour * 60 + minute),
                fontSize = 36.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = InkPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SegmentPill(
                    label = "-1 Ч",
                    selected = false,
                    onClick = { hour = (hour + 23) % 24 },
                    modifier = Modifier.weight(1f)
                )
                SegmentPill(
                    label = "+1 Ч",
                    selected = false,
                    onClick = { hour = (hour + 1) % 24 },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0, 15, 30, 45).forEach { candidate ->
                    SegmentPill(
                        label = candidate.toString().padStart(2, '0'),
                        selected = minute == candidate,
                        onClick = { minute = candidate },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = Hairline, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceInset)
                        .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Отмена",
                        fontFamily = OnestFontFamily,
                        fontSize = 14.sp,
                        color = InkSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(InkPrimary)
                        .clickable(role = Role.Button) { onConfirm(hour * 60 + minute) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Сохранить",
                        fontFamily = OnestFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CanvasBlack
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) InkPrimary else SurfaceInset)
            .border(1.dp, if (selected) InkPrimary else Hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            color = if (selected) CanvasBlack else InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
