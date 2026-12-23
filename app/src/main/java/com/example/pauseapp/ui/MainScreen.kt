package com.example.pauseapp.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pauseapp.data.AnalyticsSnapshot
import com.example.pauseapp.data.AttemptStore
import com.example.pauseapp.data.InstalledApp
import com.example.pauseapp.data.SettingsStore
import com.example.pauseapp.data.TodayStats
import com.example.pauseapp.data.loadInstalledApps
import com.example.pauseapp.permissions.hasOverlayPermission
import com.example.pauseapp.permissions.isAccessibilityServiceEnabled
import com.example.pauseapp.permissions.openAccessibilitySettings
import com.example.pauseapp.permissions.openAppDetailsSettings
import com.example.pauseapp.permissions.openOverlayPermissionSettings
import com.example.pauseapp.ui.theme.CanvasBlack
import com.example.pauseapp.ui.theme.Hairline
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
                    val freshSnapshot = if (showAnalytics) {
                        attemptStore.getAnalyticsSnapshot()
                    } else {
                        null
                    }
                    withContext(Dispatchers.Main) {
                        todayStats = freshStats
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
        todayStats = withContext(Dispatchers.IO) {
            attemptStore.getTodayStats()
        }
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
    val appsByPackage = remember(apps) { apps.associateBy { it.packageName } }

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
    modifier: Modifier = Modifier,
) {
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
                color = InkPrimary
            )
            Text(
                text = "ПОД ЗАЩИТОЙ · ${protectedCount.toString().padStart(2, '0')}",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = InkSecondary
            )
        }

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
                text = if (allPermissionsGranted) "АКТИВНО" else "НУЖНЫ ПРАВА",
                fontSize = 11.sp,
                fontFamily = MartianMonoFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = if (allPermissionsGranted) InkPrimary else SignalAccent
            )
        }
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
                text = "${pauseDurationSeconds}С",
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
