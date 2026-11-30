package com.dali951.instadmguard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun HoldToConfirmButton(
    label: String,
    requireHold: Boolean,
    holdDurationMs: Long = 5_000L,
    accentColor: Color = GuardColors.Amber,
    containerColor: Color = GuardColors.CardSurfaceElevated,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val currentOnConfirmed by rememberUpdatedState(onConfirmed)
    var holdProgress by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(12.dp)

    val gestureModifier = if (!requireHold) {
        Modifier.clickable { currentOnConfirmed() }
    } else {
        Modifier.pointerInput(holdDurationMs) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val ticker: Job = scope.launch {
                    val start = System.currentTimeMillis()
                    while (true) {
                        val elapsed = System.currentTimeMillis() - start
                        val pct = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                        holdProgress = pct
                        if (pct >= 1f) {
                            currentOnConfirmed()
                            break
                        }
                        delay(16L)
                    }
                }
                try {
                    waitForUpOrCancellation()
                } finally {
                    ticker.cancel()
                    holdProgress = 0f
                }
            }
        }
    }

    val remainingSeconds = ((1f - holdProgress) * (holdDurationMs / 1000f))
    val displayLabel = if (requireHold && holdProgress > 0.02f) {
        "Keep holding (${String.format(Locale.US, "%.1fs", remainingSeconds)})..."
    } else {
        label
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(containerColor)
            .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)), shape)
            .then(gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        if (requireHold && holdProgress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(holdProgress)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.30f))
            )
        }
        Text(
            text = displayLabel,
            color = GuardColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}
