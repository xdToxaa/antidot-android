package com.example.pauseapp.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.example.pauseapp.data.AttemptStore
import com.example.pauseapp.data.SettingsStore
import com.example.pauseapp.service.CooldownManager
import com.example.pauseapp.ui.theme.CanvasBlack
import com.example.pauseapp.ui.theme.Hairline
import com.example.pauseapp.ui.theme.InkPrimary
import com.example.pauseapp.ui.theme.InkSecondary
import com.example.pauseapp.ui.theme.MartianMonoFontFamily
import com.example.pauseapp.ui.theme.OnestFontFamily
import com.example.pauseapp.ui.theme.PauseAppTheme
import com.example.pauseapp.ui.theme.SignalAccent
import com.example.pauseapp.ui.theme.SurfaceCard
import com.example.pauseapp.ui.theme.SurfaceInset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class InterventionActivity : ComponentActivity() {

    private val attemptStore by lazy { AttemptStore.getInstance(applicationContext) }
    private val settingsStore by lazy { SettingsStore(applicationContext) }

    private var targetPackage by mutableStateOf("")
    private var appName by mutableStateOf("")
    private var sessionId by mutableIntStateOf(0)
    private var isBreathingFinished by mutableStateOf(false)
    private var pauseDurationSeconds by mutableIntStateOf(10)
    private var isTimeExpired by mutableStateOf(false)
    private var expiredMinutes by mutableIntStateOf(0)
    private var attemptsLast24h by mutableIntStateOf(1)
    private var reflectionPrompt by mutableStateOf(randomReflectionPrompt())
    private var appIcon by mutableStateOf<ImageBitmap?>(null)

    @Volatile
    private var currentAttemptId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            currentAttemptId = savedInstanceState.getLong(STATE_ATTEMPT_ID, -1L)
        }
        startSessionFromIntent(intent, recordNewAttempt = savedInstanceState == null)
        if (targetPackage.isBlank()) {
            finish()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            PauseAppTheme {
                BackHandler { closeAndGoHome() }
                Crossfade(
                    targetState = isBreathingFinished,
                    animationSpec = tween(durationMillis = 450),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CanvasBlack),
                    label = "intervention_phase"
                ) { finished ->
                    if (!finished) {
                        BreathingCurtain(
                            appName = appName,
                            appIcon = appIcon,
                            sessionKey = sessionId,
                            durationSeconds = pauseDurationSeconds,
                            onCompleted = { isBreathingFinished = true },
                            onCancel = ::closeAndGoHome
                        )
                    } else {
                        InterventionChoiceScreen(
                            appName = appName,
                            appIcon = appIcon,
                            attemptsLast24h = attemptsLast24h,
                            prompt = reflectionPrompt,
                            sessionKey = sessionId,
                            isTimeExpired = isTimeExpired,
                            onClose = ::closeAndGoHome,
                            onOpenForMinutes = ::allowAndContinue
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startSessionFromIntent(intent, recordNewAttempt = true)
        if (targetPackage.isBlank()) {
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_ATTEMPT_ID, currentAttemptId)
    }

    override fun onStart() {
        super.onStart()
        CooldownManager.setInterventionActive(true)
    }

    override fun onStop() {
        CooldownManager.onInterventionStopped()
        super.onStop()
    }

    private fun startSessionFromIntent(intent: Intent?, recordNewAttempt: Boolean) {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val label = intent?.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { pkg }
        val expired = intent?.getBooleanExtra(EXTRA_TIME_EXPIRED, false) ?: false
        val minutes = intent?.getIntExtra(EXTRA_EXPIRED_MINUTES, 0) ?: 0
        targetPackage = pkg
        appName = label
        isTimeExpired = expired
        expiredMinutes = minutes
        sessionId += 1
        val activeSession = sessionId

        pauseDurationSeconds = settingsStore.getPauseDurationSeconds()
        isBreathingFinished = false
        if (pkg.isBlank()) return

        reflectionPrompt = if (expired && minutes > 0) {
            "Время вышло ($minutes мин). Тебе правда нужно остаться тут ещё?"
        } else {
            randomReflectionPrompt(previous = reflectionPrompt)
        }
        if (recordNewAttempt) {
            currentAttemptId = -1L
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val recordedId = if (recordNewAttempt) {
                attemptStore.recordAttempt(pkg).also { id ->
                    if (activeSession == sessionId) {
                        currentAttemptId = id
                    }
                }
            } else {
                currentAttemptId
            }
            val count = attemptStore.countAttemptsLast24Hours(pkg).coerceAtLeast(1)
            val loadedIcon = runCatching {
                packageManager.getApplicationIcon(pkg)
                    .toBitmap(width = 128, height = 128)
                    .asImageBitmap()
            }.getOrNull()

            withContext(Dispatchers.Main) {
                if (activeSession == sessionId) {
                    if (recordNewAttempt) {
                        currentAttemptId = recordedId
                    }
                    attemptsLast24h = count
                    appIcon = loadedIcon
                }
            }
        }
    }

    private fun closeAndGoHome() {
        val attemptId = currentAttemptId
        currentAttemptId = -1L
        if (attemptId > 0L) {
            runCatching { attemptStore.markAttemptCancelled(attemptId) }
        }
        CooldownManager.markClosedByUser(targetPackage)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(homeIntent)
        finish()
    }

    private fun allowAndContinue(durationMinutes: Int?) {
        currentAttemptId = -1L
        CooldownManager.allowCurrentSession(targetPackage, durationMinutes)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_TIME_EXPIRED = "extra_time_expired"
        const val EXTRA_EXPIRED_MINUTES = "extra_expired_minutes"
        private const val STATE_ATTEMPT_ID = "state_attempt_id"
    }
}

@Composable
private fun InterventionChoiceScreen(
    appName: String,
    appIcon: ImageBitmap?,
    attemptsLast24h: Int,
    prompt: String,
    sessionKey: Int,
    isTimeExpired: Boolean,
    onClose: () -> Unit,
    onOpenForMinutes: (Int?) -> Unit,
) {
    val safeCount = attemptsLast24h.coerceAtLeast(1)
    val iconShape = RoundedCornerShape(12.dp)
    var showDurationPicker by remember(sessionKey) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBlack)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = appName,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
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
                    text = if (isTimeExpired) {
                        "${appName.uppercase()} · ЛИМИТ ВЫШЕЛ"
                    } else {
                        "${appName.uppercase()} · 24Ч"
                    },
                    fontSize = 11.sp,
                    fontFamily = MartianMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = InkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = safeCount.toString().padStart(2, '0'),
            fontSize = 64.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1).sp,
            color = SignalAccent
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = formatAttemptsLast24Hours(appName, safeCount),
            fontFamily = OnestFontFamily,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = InkSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(Hairline)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = prompt,
            fontFamily = OnestFontFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 28.sp,
            letterSpacing = (-0.3).sp,
            color = InkPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = CanvasBlack
            )
        ) {
            Text(
                text = "Нет, закрыть",
                fontFamily = OnestFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = showDurationPicker,
            modifier = Modifier.fillMaxWidth(),
            label = "open_duration_picker"
        ) { expanded ->
            if (!expanded) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(onClick = { showDurationPicker = true }) {
                        Text(
                            text = "Всё равно открыть",
                            fontFamily = OnestFontFamily,
                            fontSize = 14.sp,
                            color = InkSecondary
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "НА СКОЛЬКО ОТКРЫТЬ?",
                        fontSize = 11.sp,
                        fontFamily = MartianMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DurationOptionPill(
                            label = "5 МИН",
                            onClick = { onOpenForMinutes(5) },
                            modifier = Modifier.weight(1f)
                        )
                        DurationOptionPill(
                            label = "15 МИН",
                            onClick = { onOpenForMinutes(15) },
                            modifier = Modifier.weight(1f)
                        )
                        DurationOptionPill(
                            label = "БЕЗ ЛИМИТА",
                            onClick = { onOpenForMinutes(null) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationOptionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(SurfaceCard)
            .border(1.dp, Hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = MartianMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp,
            color = InkPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
