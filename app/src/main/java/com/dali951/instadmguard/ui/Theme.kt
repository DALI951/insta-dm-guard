package com.dali951.instadmguard.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GuardColors {
    val OledBlack = Color(0xFF000000)
    val CardSurface = Color(0xFF0B0D12)
    val CardSurfaceElevated = Color(0xFF121620)
    val CardBorder = Color(0xFF1E2433)

    val Emerald = Color(0xFF10B981)
    val EmeraldContainer = Color(0xFF063729)
    val Amber = Color(0xFFF59E0B)
    val AmberContainer = Color(0xFF3B2506)
    val Rose = Color(0xFFEF4444)
    val RoseContainer = Color(0xFF3B0D11)
    val Blue = Color(0xFF3B82F6)
    val BlueContainer = Color(0xFF102A56)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val OledColorScheme = darkColorScheme(
    primary = GuardColors.Emerald,
    onPrimary = Color.Black,
    primaryContainer = GuardColors.EmeraldContainer,
    onPrimaryContainer = GuardColors.TextPrimary,
    secondary = GuardColors.Blue,
    onSecondary = Color.White,
    background = GuardColors.OledBlack,
    onBackground = GuardColors.TextPrimary,
    surface = GuardColors.CardSurface,
    onSurface = GuardColors.TextPrimary,
    surfaceVariant = GuardColors.CardSurfaceElevated,
    onSurfaceVariant = GuardColors.TextSecondary,
    error = GuardColors.Rose
)

@Composable
fun InstaDmGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledColorScheme,
        content = content
    )
}
