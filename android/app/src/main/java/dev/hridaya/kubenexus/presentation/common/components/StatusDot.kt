package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.ui.theme.FullShape

/** A round status dot; [pulsing] fades it in and out to show something is in progress. */
@Composable
fun StatusDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
) {
    val pulseModifier = if (pulsing) {
        val pulseAlpha = rememberInfiniteTransition(label = "connecting_pulse").animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            // Duration-based: an infinite repeat cannot use the motion scheme's springs.
            animationSpec = infiniteRepeatable(
                animation = tween(500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse_alpha",
        )
        Modifier.graphicsLayer { alpha = pulseAlpha.value }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(size)
            .then(pulseModifier)
            .background(color = color, shape = FullShape),
    )
}
