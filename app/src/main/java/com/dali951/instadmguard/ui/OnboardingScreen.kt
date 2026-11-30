package com.dali951.instadmguard.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dali951.instadmguard.SystemPermissionsStatus

@Composable
fun OnboardingScreen(
    permissions: SystemPermissionsStatus,
    restrictedSettingsAck: Boolean,
    onAcknowledgeRestrictedSettings: (Boolean) -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    onOpenInstagramNotifications: () -> Unit,
    onFinishOnboarding: () -> Unit
) {
    var igChannelsConfigured by remember { mutableStateOf(false) }
    val showRestrictedStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val step1Done = !showRestrictedStep || restrictedSettingsAck || permissions.accessibilityEnabled
    val step2Done = permissions.accessibilityEnabled
    val step3Done = permissions.overlayGranted
    val step4Done = permissions.batteryUnrestricted
    val step5Done = permissions.notificationsGranted && permissions.canInstallUnknownApps
    val step6Done = igChannelsConfigured

    val completedSteps = listOf(step1Done, step2Done, step3Done, step4Done, step5Done, step6Done).count { it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuardColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = GuardColors.Emerald,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = "InstaDM Guard Setup",
                        color = GuardColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$completedSteps of 6 steps ready • Scoped strictly to com.instagram.android",
                        color = GuardColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (showRestrictedStep) {
                SetupStepCard(
                    stepNumber = 1,
                    title = "Unlock Restricted Settings (Android 13+)",
                    badgeText = if (step1Done) "READY" else "DO FIRST",
                    isDone = step1Done,
                    description = "For GitHub APKs, Android greys out Accessibility until unlocked once: open App Info → tap ⋮ (top-right) → tap 'Allow restricted settings'.",
                    primaryActionLabel = "Open App Info",
                    onPrimaryAction = onOpenAppInfo,
                    secondaryActionLabel = if (step1Done) null else "Mark Unlocked",
                    onSecondaryAction = if (step1Done) null else ({ onAcknowledgeRestrictedSettings(true) })
                )
            }

            SetupStepCard(
                stepNumber = 2,
                title = "Enable Accessibility Service (Required)",
                badgeText = if (step2Done) "ACTIVE" else "REQUIRED",
                isDone = step2Done,
                isRequired = true,
                description = "Open Installed Apps / Downloaded Services and turn ON 'InstaDM Guard (Messages Only)'. Only Instagram is ever inspected.",
                primaryActionLabel = if (step2Done) "Accessibility Enabled" else "Open Accessibility Settings",
                onPrimaryAction = onOpenAccessibility
            )

            SetupStepCard(
                stepNumber = 3,
                title = "Pure-Black Transition Shield Overlay",
                badgeText = if (step3Done) "GRANTED" else "RECOMMENDED",
                isDone = step3Done,
                description = "Grants 'Appear on top' (SYSTEM_ALERT_WINDOW) so a pure #000000 black shield hides Feed/Reels frames during the ~200ms jump into DMs.",
                primaryActionLabel = if (step3Done) "Overlay Granted" else "Grant Overlay Permission",
                onPrimaryAction = onOpenOverlay
            )

            SetupStepCard(
                stepNumber = 4,
                title = "Unrestricted Background Battery",
                badgeText = if (step4Done) "UNRESTRICTED" else "RECOMMENDED",
                isDone = step4Done,
                description = "Prevents Android / One UI battery optimization from putting InstagramGuardService to sleep in the background.",
                primaryActionLabel = if (step4Done) "Battery Unrestricted" else "Allow Unrestricted Battery",
                onPrimaryAction = onRequestBatteryUnrestricted
            )

            SetupStepCard(
                stepNumber = 5,
                title = "Notifications & In-App GitHub Updates",
                badgeText = if (step5Done) "READY" else "SETUP",
                isDone = step5Done,
                description = "Allows showing the live 5-minute pause countdown notification and installing signed APK updates directly from GitHub Releases.",
                primaryActionLabel = if (!permissions.notificationsGranted) {
                    "Allow Notifications"
                } else if (!permissions.canInstallUnknownApps) {
                    "Allow Install Unknown Apps"
                } else {
                    "Notifications & Updater Ready"
                },
                onPrimaryAction = {
                    if (!permissions.notificationsGranted) {
                        onRequestNotifications()
                    } else {
                        onOpenUnknownSources()
                    }
                },
                secondaryActionLabel = if (!permissions.notificationsGranted && !permissions.canInstallUnknownApps) {
                    "Unknown Apps"
                } else {
                    null
                },
                onSecondaryAction = if (!permissions.notificationsGranted && !permissions.canInstallUnknownApps) {
                    onOpenUnknownSources
                } else {
                    null
                }
            )

            SetupStepCard(
                stepNumber = 6,
                title = "Instagram DM-Only Notification Channels",
                badgeText = if (step6Done) "CONFIGURED" else "OPTIONAL",
                isDone = step6Done,
                description = "In Instagram's system notifications, keep 'Instagram Direct' & 'Video Chats' ON, and disable Likes, Comments, Reels, and Live.",
                primaryActionLabel = "Open Instagram Notifications",
                onPrimaryAction = {
                    igChannelsConfigured = true
                    onOpenInstagramNotifications()
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuardColors.CardSurface)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onFinishOnboarding,
                enabled = permissions.accessibilityEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardColors.Emerald,
                    contentColor = Color.Black,
                    disabledContainerColor = GuardColors.CardBorder,
                    disabledContentColor = GuardColors.TextMuted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (permissions.accessibilityEnabled) {
                        "Activate InstaDM Guard"
                    } else {
                        "Enable Accessibility (Step 2) to Activate"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            if (!permissions.accessibilityEnabled) {
                TextButton(onClick = onFinishOnboarding) {
                    Text(
                        text = "Continue to Dashboard for now",
                        color = GuardColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepCard(
    stepNumber: Int,
    title: String,
    badgeText: String,
    isDone: Boolean,
    isRequired: Boolean = false,
    description: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val borderColor = when {
        isDone -> GuardColors.Emerald.copy(alpha = 0.45f)
        isRequired -> GuardColors.Rose.copy(alpha = 0.55f)
        else -> GuardColors.CardBorder
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GuardColors.CardSurface),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isDone) GuardColors.Emerald else GuardColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$stepNumber. $title",
                    color = GuardColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = badgeText,
                    color = when {
                        isDone -> GuardColors.Emerald
                        isRequired -> GuardColors.Rose
                        else -> GuardColors.Amber
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                color = GuardColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onPrimaryAction,
                    border = BorderStroke(
                        1.dp,
                        if (isDone) GuardColors.CardBorder else GuardColors.Emerald.copy(alpha = 0.65f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = primaryActionLabel,
                        color = if (isDone) GuardColors.TextSecondary else GuardColors.Emerald,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        border = BorderStroke(1.dp, GuardColors.CardBorder),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            color = GuardColors.TextPrimary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
