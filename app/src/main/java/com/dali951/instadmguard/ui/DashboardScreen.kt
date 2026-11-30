package com.dali951.instadmguard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dali951.instadmguard.PauseTimerService
import com.dali951.instadmguard.ReleaseUpdateInfo
import com.dali951.instadmguard.SystemPermissionsStatus
import com.dali951.instadmguard.core.GuardSettings

@Composable
fun DashboardScreen(
    settings: GuardSettings,
    permissions: SystemPermissionsStatus,
    nowEpochMs: Long,
    installedVersion: String,
    updateInfo: ReleaseUpdateInfo?,
    isCheckingUpdate: Boolean,
    downloadProgressPct: Int?,
    updateStatusMessage: String?,
    onOpenSetupWizard: () -> Unit,
    onLaunchInstagram: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    onSetMasterEnabled: (Boolean) -> Unit,
    onStartFiveMinutePause: () -> Unit,
    onResumePauseNow: () -> Unit,
    onSetVisualShield: (Boolean) -> Unit,
    onSetAllowSingleDmMedia: (Boolean) -> Unit,
    onSetImpulseFriction: (Boolean) -> Unit,
    onOpenInstagramNotifications: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstallUpdate: (String) -> Unit
) {
    val isPaused = settings.isPausedAt(nowEpochMs)
    val remainingPauseMs = (settings.pauseUntilEpochMs - nowEpochMs).coerceAtLeast(0L)
    var pendingMasterDisableConfirm by remember { mutableStateOf(false) }

    val activeGuardStateLabel = when {
        !permissions.accessibilityEnabled -> "SERVICE DISABLED"
        !settings.masterEnabled -> "GUARD OFF"
        isPaused -> "PAUSED"
        else -> "PROTECTING DMS"
    }
    val activeStateColor = when {
        !permissions.accessibilityEnabled -> GuardColors.Rose
        !settings.masterEnabled -> GuardColors.Rose
        isPaused -> GuardColors.Amber
        else -> GuardColors.Emerald
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuardColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = activeStateColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "InstaDM Guard",
                    color = GuardColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Messages-only companion for Instagram",
                    color = GuardColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            OutlinedButton(
                onClick = onOpenSetupWizard,
                border = BorderStroke(1.dp, GuardColors.CardBorder),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = "Setup Wizard",
                    tint = GuardColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Setup", color = GuardColors.TextPrimary, fontSize = 12.5.sp)
            }
        }

        // Quick Launch Instagram DMs Button
        Button(
            onClick = onLaunchInstagram,
            colors = ButtonDefaults.buttonColors(
                containerColor = GuardColors.Emerald,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Open Instagram Direct Messages",
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp
            )
        }

        // 1. Service Status Card
        DashboardCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(activeStateColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Accessibility Service",
                        color = GuardColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (permissions.accessibilityEnabled) {
                            "Scoped strictly to com.instagram.android"
                        } else {
                            "Disabled in Android Settings — tap below to enable"
                        },
                        color = GuardColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
                StatusPill(text = activeGuardStateLabel, color = activeStateColor)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HealthChip(
                    label = if (permissions.overlayGranted) "Shield: Ready" else "Shield: Fallback",
                    ok = permissions.overlayGranted,
                    onClick = onOpenOverlaySettings,
                    modifier = Modifier.weight(1f)
                )
                HealthChip(
                    label = if (permissions.batteryUnrestricted) "Battery: OK" else "Battery: Optimize",
                    ok = permissions.batteryUnrestricted,
                    onClick = onRequestBatteryUnrestricted,
                    modifier = Modifier.weight(1f)
                )
                HealthChip(
                    label = if (permissions.canInstallUnknownApps) "Updater: OK" else "Updater: Locked",
                    ok = permissions.canInstallUnknownApps,
                    onClick = onOpenUnknownSources,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenAccessibilitySettings,
                border = BorderStroke(
                    1.dp,
                    if (permissions.accessibilityEnabled) GuardColors.CardBorder else GuardColors.Rose
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (permissions.accessibilityEnabled) {
                        "Manage Accessibility Settings"
                    } else {
                        "Enable Accessibility Service Now"
                    },
                    color = if (permissions.accessibilityEnabled) GuardColors.TextPrimary else GuardColors.Rose,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
            }
        }

        // 2. Guard Toggle & Temporary Pause Card
        DashboardCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Master DM-Only Guard",
                        color = GuardColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${settings.blockedCount} Reels & Feed visits deflected",
                        color = GuardColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
                Switch(
                    checked = settings.masterEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (wantEnabled) {
                            pendingMasterDisableConfirm = false
                            onSetMasterEnabled(true)
                        } else if (settings.impulseFrictionEnabled) {
                            pendingMasterDisableConfirm = true
                        } else {
                            onSetMasterEnabled(false)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = GuardColors.Emerald,
                        uncheckedThumbColor = GuardColors.TextSecondary,
                        uncheckedTrackColor = GuardColors.CardSurfaceElevated
                    )
                )
            }

            if (pendingMasterDisableConfirm && settings.masterEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                HoldToConfirmButton(
                    label = "Hold 5s to Turn Master Guard OFF",
                    requireHold = true,
                    accentColor = GuardColors.Rose,
                    onConfirmed = {
                        pendingMasterDisableConfirm = false
                        onSetMasterEnabled(false)
                    }
                )
                TextButton(
                    onClick = { pendingMasterDisableConfirm = false },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Keep Guard ON", color = GuardColors.Emerald, fontSize = 12.5.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = GuardColors.CardBorder)
            Spacer(modifier = Modifier.height(12.dp))

            if (isPaused) {
                val totalSec = (remainingPauseMs + 999L) / 1000L
                val mins = totalSec / 60L
                val secs = totalSec % 60L
                val progress = (remainingPauseMs.toFloat() / PauseTimerService.PAUSE_DURATION_MS.toFloat())
                    .coerceIn(0f, 1f)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guard Paused Temporarily",
                            color = GuardColors.Amber,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Protection auto-resumes when countdown reaches 00:00",
                            color = GuardColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        color = GuardColors.Amber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    color = GuardColors.Amber,
                    trackColor = GuardColors.CardSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onResumePauseNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuardColors.Emerald,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Resume Protection Now", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            } else {
                HoldToConfirmButton(
                    label = if (settings.impulseFrictionEnabled) {
                        "Hold 5s to Pause for 5 minutes"
                    } else {
                        "Pause for 5 minutes"
                    },
                    requireHold = settings.impulseFrictionEnabled,
                    accentColor = GuardColors.Amber,
                    onConfirmed = onStartFiveMinutePause
                )
            }
        }

        // 3. Protection Rules Card
        DashboardCard {
            Text(
                text = "Protection Rules",
                color = GuardColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))

            RuleToggleRow(
                title = "Pure-Black Transition Shield",
                subtitle = "Flash #000000 black overlay during ~200ms Feed → DM auto-jumps so zero feed frames appear.",
                checked = settings.visualShieldEnabled,
                onCheckedChange = onSetVisualShield
            )

            HorizontalDivider(color = GuardColors.CardBorder, modifier = Modifier.padding(vertical = 10.dp))

            RuleToggleRow(
                title = "Allow Single DM-Shared Reel/Post",
                subtitle = "View 1 Reel or carousel post tapped inside a DM chat; immediately blocks vertical scrolling to a second item.",
                checked = settings.allowSingleDmMedia,
                onCheckedChange = onSetAllowSingleDmMedia
            )

            HorizontalDivider(color = GuardColors.CardBorder, modifier = Modifier.padding(vertical = 10.dp))

            RuleToggleRow(
                title = "5-Second Hold Impulse Friction",
                subtitle = "Require a 5-second press-and-hold before pausing or turning Master Guard OFF.",
                checked = settings.impulseFrictionEnabled,
                onCheckedChange = onSetImpulseFriction
            )
        }

        // 4. Notification Setup Shortcut Card
        DashboardCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = GuardColors.Blue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Instagram Push Notifications",
                    color = GuardColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "• Keep ON: Instagram Direct, Direct Video Chat, Message Requests\n" +
                    "• Turn OFF: Likes, Comments, Reels, Live Videos, Story/Feed Suggestions",
                color = GuardColors.TextSecondary,
                fontSize = 12.8.sp,
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenInstagramNotifications,
                border = BorderStroke(1.dp, GuardColors.Blue.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Open Instagram Notification Settings",
                    color = GuardColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
            }
        }

        // 5. In-App GitHub Releases Updater Card
        DashboardCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = GuardColors.Emerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GitHub Releases Updater",
                        color = GuardColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Installed v$installedVersion • DALI951/insta-dm-guard",
                        color = GuardColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (updateInfo?.isNewerAvailable == true) {
                    StatusPill(text = "NEW ${updateInfo.latestTag}", color = GuardColors.Emerald)
                }
            }

            if (updateStatusMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = updateStatusMessage,
                    color = GuardColors.TextSecondary,
                    fontSize = 12.5.sp
                )
            }

            if (updateInfo?.isNewerAvailable == true) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = GuardColors.CardSurfaceElevated),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = updateInfo.releaseNotes.trim().take(280),
                        color = GuardColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (downloadProgressPct != null) {
                    LinearProgressIndicator(
                        progress = { (downloadProgressPct / 100f).coerceIn(0f, 1f) },
                        color = GuardColors.Emerald,
                        trackColor = GuardColors.CardSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Downloading APK... $downloadProgressPct%",
                        color = GuardColors.Emerald,
                        fontSize = 12.sp
                    )
                } else {
                    Button(
                        onClick = { onDownloadAndInstallUpdate(updateInfo.apkDownloadUrl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardColors.Emerald,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Download & Install ${updateInfo.latestTag}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = !isCheckingUpdate && downloadProgressPct == null,
                border = BorderStroke(1.dp, GuardColors.CardBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isCheckingUpdate) "Checking GitHub Releases..." else "Check for Updates",
                    color = GuardColors.TextPrimary,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun DashboardCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = GuardColors.CardSurface),
        border = BorderStroke(1.dp, GuardColors.CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun HealthChip(
    label: String,
    ok: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (ok) GuardColors.Emerald else GuardColors.Amber
    Card(
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                color = tint,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GuardColors.TextPrimary,
                fontSize = 14.2.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = GuardColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.5.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = GuardColors.Emerald,
                uncheckedThumbColor = GuardColors.TextSecondary,
                uncheckedTrackColor = GuardColors.CardSurfaceElevated
            )
        )
    }
}
