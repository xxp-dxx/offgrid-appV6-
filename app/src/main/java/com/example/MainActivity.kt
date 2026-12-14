package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.security.BiometricLockHelper
import com.example.ui.*
import com.example.ui.components.ByokDialog
import com.example.ui.components.GlassSurface
import com.example.ui.components.JsonImportDialog
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.MonthlyZineDialog
import com.example.ui.components.PreviewBanner
import com.example.ui.components.SquircleShape
import com.example.ui.theme.LocalOffgridTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.OffgridTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.OffgridViewModel
import com.example.widget.OffgridGlanceWidget

class MainActivity : FragmentActivity() {
    private val viewModel: OffgridViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val action = intent?.action ?: intent?.getStringExtra(OffgridGlanceWidget.EXTRA_WIDGET_ACTION)
        if (action == OffgridGlanceWidget.ACTION_WIDGET_WRITE_TODAY) {
            viewModel.openFromWidgetWriteToday()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWidgetIntent(intent)

        setContent {
            val currentTheme by viewModel.currentTheme.collectAsState()
            val currentScreen by viewModel.currentScreen.collectAsState()
            val previewTheme by viewModel.previewTheme.collectAsState()
            val secondsLeft by viewModel.previewSecondsRemaining.collectAsState()

            val showNewDiary by viewModel.showNewDiaryDialog.collectAsState()
            val showTimeCapsule by viewModel.showTimeCapsuleDialog.collectAsState()
            val showThemeStudio by viewModel.showThemeStudioDialog.collectAsState()
            val lockedDiary by viewModel.lockedDiaryToUnlock.collectAsState()
            val pepperOpen by viewModel.pepperOpen.collectAsState()
            val showByok by viewModel.showByokDialog.collectAsState()
            val showMonthlyZine by viewModel.showMonthlyZineDialog.collectAsState()
            val showJsonImport by viewModel.showJsonImportDialog.collectAsState()
            val lockUntilDate by viewModel.lockUntilDate.collectAsState()
            val settings by viewModel.appSettings.collectAsState()
            val solarState by viewModel.solarState.collectAsState()
            val isAppLocked by viewModel.isAppLocked.collectAsState()
            val billingState by viewModel.billingUiState.collectAsState()

            LaunchedEffect(billingState.statusMessage) {
                val msg = billingState.statusMessage
                if (!msg.isNullOrBlank()) {
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    viewModel.clearBillingMessage()
                }
            }

            var lastBackgroundedAtMs by remember { mutableLongStateOf(0L) }
            var biometricPromptError by remember { mutableStateOf<String?>(null) }
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner, settings.biometricLockEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            if (settings.biometricLockEnabled) {
                                lastBackgroundedAtMs = System.currentTimeMillis()
                            }
                        }
                        Lifecycle.Event.ON_START -> {
                            if (settings.biometricLockEnabled && lastBackgroundedAtMs > 0L) {
                                val elapsed = System.currentTimeMillis() - lastBackgroundedAtMs
                                if (elapsed > 15_000L) {
                                    biometricPromptError = null
                                    viewModel.lockAppNow()
                                }
                            }
                            lastBackgroundedAtMs = 0L
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            viewModel.refreshBillingStatus()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(isAppLocked, settings.biometricLockEnabled) {
                if (isAppLocked && settings.biometricLockEnabled) {
                    biometricPromptError = null
                    BiometricLockHelper.authenticate(
                        activity = this@MainActivity,
                        onSuccess = {
                            biometricPromptError = null
                            viewModel.unlockApp()
                        },
                        onError = { err ->
                            biometricPromptError = err
                        }
                    )
                }
            }

            // Swallow Back press when Biometric Lock overlay is active
            BackHandler(enabled = isAppLocked) {}

            // Back handler
            BackHandler(enabled = !isAppLocked && currentScreen != AppScreen.LIBRARY) {
                when (currentScreen) {
                    AppScreen.FLOW_STATE -> viewModel.navigateTo(AppScreen.EDITOR)
                    AppScreen.EDITOR -> {
                        viewModel.saveCurrentEntry()
                        viewModel.navigateTo(AppScreen.LIBRARY)
                    }
                    AppScreen.DYSTOPIA -> viewModel.navigateTo(AppScreen.LIBRARY)
                    AppScreen.SETTINGS -> viewModel.navigateTo(AppScreen.LIBRARY)
                    AppScreen.ACCOUNT -> viewModel.navigateTo(AppScreen.LIBRARY)
                    AppScreen.LIBRARY -> {}
                }
            }

            OffgridTheme(
                themeSpec = currentTheme,
                solarLightState = solarState,
                mosaicLightAngleDeg = settings.mosaicLightAngleDeg
            ) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(currentTheme.paperColor),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        AnimatedVisibility(
                            visible = previewTheme != null,
                            enter = slideInVertically(
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                            ) { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut()
                        ) {
                            PreviewBanner(
                                themeName = previewTheme?.name ?: "",
                                secondsLeft = secondsLeft,
                                priceLabel = billingState.formattedPrice,
                                onCancel = { viewModel.cancelThemePreview() },
                                onUnlock = {
                                    viewModel.launchPremiumPurchase(this@MainActivity)
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                val enter = fadeIn(animationSpec = tween(280)) +
                                    scaleIn(
                                        initialScale = 0.945f,
                                        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow)
                                    ) +
                                    slideInVertically(
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)
                                    ) { it / 20 }
                                val exit = fadeOut(animationSpec = tween(200)) +
                                    scaleOut(
                                        targetScale = 1.03f,
                                        animationSpec = tween(220)
                                    )
                                enter togetherWith exit
                            },
                            label = "LiquidScreenTransition"
                        ) { screen ->
                            when (screen) {
                                AppScreen.LIBRARY -> LibraryView(viewModel = viewModel)
                                AppScreen.EDITOR -> EditorView(viewModel = viewModel)
                                AppScreen.FLOW_STATE -> FlowStateView(viewModel = viewModel)
                                AppScreen.DYSTOPIA -> DystopiaView(viewModel = viewModel)
                                AppScreen.SETTINGS -> SettingsView(viewModel = viewModel)
                                AppScreen.ACCOUNT -> AccountView(viewModel = viewModel)
                            }
                        }

                        // Dialogs
                        if (showNewDiary) {
                            NewDiaryDialog(
                                onDismiss = { viewModel.showNewDiaryDialog.value = false },
                                onCreate = { name, colorHex, password ->
                                    viewModel.showNewDiaryDialog.value = false
                                    viewModel.createDiary(name, colorHex, password)
                                }
                            )
                        }

                        if (showTimeCapsule) {
                            TimeCapsuleDialog(
                                currentUnlockDate = lockUntilDate,
                                onDismiss = { viewModel.showTimeCapsuleDialog.value = false },
                                onSaveLock = { newLockDate ->
                                    viewModel.showTimeCapsuleDialog.value = false
                                    viewModel.setTimeCapsule(newLockDate)
                                }
                            )
                        }

                        if (lockedDiary != null) {
                            UnlockDiaryDialog(
                                diary = lockedDiary!!,
                                onDismiss = { viewModel.lockedDiaryToUnlock.value = null },
                                onUnlock = { password ->
                                    viewModel.unlockDiaryWithPassword(password)
                                }
                            )
                        }

                        if (showThemeStudio) {
                            ThemeStudioSheet(
                                viewModel = viewModel,
                                onDismiss = { viewModel.showThemeStudioDialog.value = false }
                            )
                        }

                        if (pepperOpen) {
                            PepperModalSheet(
                                viewModel = viewModel,
                                onDismiss = { viewModel.togglePepper(false) }
                            )
                        }

                        if (showByok) {
                            ByokDialog(
                                currentSettings = settings,
                                onSaveConfig = { provider, key, model, baseUrl ->
                                    viewModel.saveAiByokConfig(provider, key, model, baseUrl)
                                    viewModel.showByokDialog.value = false
                                },
                                onDismiss = { viewModel.showByokDialog.value = false }
                            )
                        }

                        if (showMonthlyZine) {
                            val selectedDiary by viewModel.selectedDiary.collectAsState()
                            val entries by viewModel.diaryEntries.collectAsState()
                            val allEntries by viewModel.allEntries.collectAsState()
                            MonthlyZineDialog(
                                diary = selectedDiary,
                                allEntries = if (entries.isNotEmpty()) entries else allEntries,
                                onDismiss = { viewModel.showMonthlyZineDialog.value = false }
                            )
                        }

                        if (showJsonImport) {
                            val selectedDiary by viewModel.selectedDiary.collectAsState()
                            val diaries by viewModel.diaries.collectAsState()
                            JsonImportDialog(
                                targetDiary = selectedDiary,
                                availableDiaries = diaries,
                                onImport = { parsed ->
                                    viewModel.importParsedResult(parsed)
                                    viewModel.showJsonImportDialog.value = false
                                },
                                onDismiss = { viewModel.showJsonImportDialog.value = false }
                            )
                        }

                        AnimatedVisibility(
                            visible = isAppLocked && settings.biometricLockEnabled,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(220))
                        ) {
                            OffgridBiometricLockOverlay(
                                errorMessage = biometricPromptError,
                                onUnlockClick = {
                                    biometricPromptError = null
                                    BiometricLockHelper.authenticate(
                                        activity = this@MainActivity,
                                        onSuccess = {
                                            biometricPromptError = null
                                            viewModel.unlockApp()
                                        },
                                        onError = { err ->
                                            biometricPromptError = err
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OffgridBiometricLockOverlay(
    errorMessage: String?,
    onUnlockClick: () -> Unit
) {
    val theme = LocalOffgridTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_lock_overlay")
    ) {
        LiquidGlassBackground(theme = theme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.paperColor.copy(alpha = if (theme.isDark) 0.72f else 0.78f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(SquircleShape(22.dp))
                                .background(theme.accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Offgrid Vault Locked",
                                tint = theme.accentColor,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = "Offgrid Vault Locked",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = theme.textColor,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Verify with your fingerprint, face, or device PIN to read your private journals.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = SquircleShape(14.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = errorMessage,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LiquidButton(
                            onClick = onUnlockClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("biometric_unlock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unlock Journal", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// Backward compatibility for Robolectric Greeting test
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MyApplicationTheme { Greeting("Android") }
}
