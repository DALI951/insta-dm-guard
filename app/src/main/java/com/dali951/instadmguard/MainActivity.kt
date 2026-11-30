package com.dali951.instadmguard

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dali951.instadmguard.ui.DashboardScreen
import com.dali951.instadmguard.ui.InstaDmGuardTheme
import com.dali951.instadmguard.ui.OnboardingScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        GuardPreferencesRepository.init(applicationContext)
        PauseTimerService.ensureNotificationChannel(applicationContext)

        setContent {
            InstaDmGuardTheme {
                val settings by GuardPreferencesRepository.settingsFlow.collectAsState()
                val restrictedAck by GuardPreferencesRepository.restrictedSettingsAckFlow.collectAsState()

                var permissions by remember { mutableStateOf(PermissionHelper.queryStatus(this)) }
                var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var forceShowSetupWizard by remember { mutableStateOf(false) }

                val installedVersion = remember { GitHubUpdater.getInstalledVersionName(this) }
                var updateInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
                var isCheckingUpdate by remember { mutableStateOf(false) }
                var downloadProgressPct by remember { mutableStateOf<Int?>(null) }
                var updateStatusMessage by remember { mutableStateOf<String?>(null) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    permissions = PermissionHelper.queryStatus(this)
                }

                fun triggerReleaseCheck(isManual: Boolean) {
                    if (isCheckingUpdate) return
                    isCheckingUpdate = true
                    if (isManual) {
                        updateStatusMessage = "Checking GitHub Releases..."
                    }
                    GitHubUpdater.checkLatestRelease(this) { result ->
                        isCheckingUpdate = false
                        result.onSuccess { info ->
                            updateInfo = info
                            updateStatusMessage = if (info.isNewerAvailable) {
                                "Update ${info.latestTag} is ready to install."
                            } else if (isManual) {
                                "You are on the latest release (${info.latestTag})."
                            } else {
                                null
                            }
                        }.onFailure { err ->
                            if (isManual) {
                                updateStatusMessage = "Could not check releases: ${err.message}"
                            }
                        }
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            permissions = PermissionHelper.queryStatus(this@MainActivity)
                            nowEpochMs = System.currentTimeMillis()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // 1-second live ticker for pause countdown auto-resume & live permission status
                LaunchedEffect(Unit) {
                    triggerReleaseCheck(isManual = false)
                    while (true) {
                        val now = System.currentTimeMillis()
                        nowEpochMs = now
                        permissions = PermissionHelper.queryStatus(this@MainActivity)
                        val pauseUntil = GuardPreferencesRepository.currentSnapshot.pauseUntilEpochMs
                        if (pauseUntil in 1L..now) {
                            PauseTimerService.resumeNow(this@MainActivity)
                        }
                        delay(1_000L)
                    }
                }

                val showWizard = !settings.onboardingCompleted || forceShowSetupWizard

                if (showWizard) {
                    OnboardingScreen(
                        permissions = permissions,
                        restrictedSettingsAck = restrictedAck,
                        onAcknowledgeRestrictedSettings = { ack ->
                            GuardPreferencesRepository.setRestrictedSettingsAck(this, ack)
                        },
                        onOpenAppInfo = { PermissionHelper.openAppDetailsSettings(this) },
                        onOpenAccessibility = { PermissionHelper.openAccessibilitySettings(this) },
                        onOpenOverlay = { PermissionHelper.openOverlayPermissionSettings(this) },
                        onRequestBatteryUnrestricted = { PermissionHelper.requestIgnoreBatteryOptimizations(this) },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenUnknownSources = { PermissionHelper.openInstallUnknownAppsSettings(this) },
                        onOpenInstagramNotifications = { PermissionHelper.openInstagramNotificationSettings(this) },
                        onFinishOnboarding = {
                            GuardPreferencesRepository.setOnboardingCompleted(this, true)
                            forceShowSetupWizard = false
                        }
                    )
                } else {
                    DashboardScreen(
                        settings = settings,
                        permissions = permissions,
                        nowEpochMs = nowEpochMs,
                        installedVersion = installedVersion,
                        updateInfo = updateInfo,
                        isCheckingUpdate = isCheckingUpdate,
                        downloadProgressPct = downloadProgressPct,
                        updateStatusMessage = updateStatusMessage,
                        onOpenSetupWizard = { forceShowSetupWizard = true },
                        onLaunchInstagram = { PermissionHelper.launchInstagram(this) },
                        onOpenAccessibilitySettings = { PermissionHelper.openAccessibilitySettings(this) },
                        onOpenOverlaySettings = { PermissionHelper.openOverlayPermissionSettings(this) },
                        onRequestBatteryUnrestricted = { PermissionHelper.requestIgnoreBatteryOptimizations(this) },
                        onOpenUnknownSources = { PermissionHelper.openInstallUnknownAppsSettings(this) },
                        onSetMasterEnabled = { enabled ->
                            if (enabled) {
                                PauseTimerService.resumeNow(this)
                            }
                            GuardPreferencesRepository.setMasterEnabled(this, enabled)
                        },
                        onStartFiveMinutePause = {
                            PauseTimerService.startFiveMinutePause(this)
                            nowEpochMs = System.currentTimeMillis()
                        },
                        onResumePauseNow = {
                            PauseTimerService.resumeNow(this)
                            nowEpochMs = System.currentTimeMillis()
                        },
                        onSetVisualShield = { GuardPreferencesRepository.setVisualShieldEnabled(this, it) },
                        onSetAllowSingleDmMedia = { GuardPreferencesRepository.setAllowSingleDmMedia(this, it) },
                        onSetImpulseFriction = { GuardPreferencesRepository.setImpulseFrictionEnabled(this, it) },
                        onOpenInstagramNotifications = { PermissionHelper.openInstagramNotificationSettings(this) },
                        onCheckUpdates = { triggerReleaseCheck(isManual = true) },
                        onDownloadAndInstallUpdate = { apkUrl ->
                            downloadProgressPct = 0
                            updateStatusMessage = null
                            GitHubUpdater.downloadAndInstallApk(
                                context = this,
                                apkUrl = apkUrl,
                                onProgress = { pct ->
                                    downloadProgressPct = if (pct >= 100) null else pct
                                },
                                onError = { errMsg ->
                                    downloadProgressPct = null
                                    updateStatusMessage = errMsg
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}
