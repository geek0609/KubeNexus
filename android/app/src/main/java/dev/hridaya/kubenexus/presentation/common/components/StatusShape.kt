package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.resources.StatusTone
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.statusColors

/**
 * A health status as a shape, a colour and an icon, so it never rests on the
 * colour alone. [prominent] is for a page's [HeroCard]: solid, and
 * turning while the thing is alive. [label] is what a
 * screen reader says; null when the text beside it already says it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatusShape(
    tone: StatusTone,
    label: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    prominent: Boolean = false,
) {
    val shape = when (tone) {
        StatusTone.Healthy -> MaterialShapes.Cookie9Sided
        StatusTone.Pending, StatusTone.Warning -> MaterialShapes.Pentagon
        StatusTone.Completed -> MaterialShapes.Cookie4Sided
        StatusTone.Failed -> MaterialShapes.SoftBurst
        StatusTone.Unknown -> MaterialShapes.Gem
    }
    // The pale containers all but vanish on a light page.
    val solid = prominent || MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val colors = if (solid) tone.solidColors() else tone.containerColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { if (label != null) contentDescription = label },
    ) {
        TurningShape(
            shape = shape.toShape(),
            color = colors.container,
            turning = prominent && (tone == StatusTone.Healthy || tone == StatusTone.Pending),
        )
        Icon(
            imageVector = tone.icon,
            contentDescription = null,
            tint = colors.content,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

/** Fills the box with [shape], slowly rotating while [turning]; what is drawn over it stays upright. */
@Composable
private fun BoxScope.TurningShape(shape: Shape, color: Color, turning: Boolean) {
    val angle = if (turning) {
        rememberInfiniteTransition(label = "turning_shape").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(
                    durationMillis = 12_000,
                    easing = LinearEasing
                )
            ),
            label = "angle",
        )
    } else {
        null
    }
    Box(
        modifier = Modifier
            .matchParentSize()
            .graphicsLayer { rotationZ = angle?.value ?: 0f }
            .background(color, shape),
    )
}

private val StatusTone.icon: ImageVector
    get() = when (this) {
        StatusTone.Healthy, StatusTone.Completed -> AppIcons.Filled.Check
        StatusTone.Pending -> AppIcons.Outlined.Schedule
        StatusTone.Warning -> AppIcons.Outlined.WarningAmber
        StatusTone.Failed -> AppIcons.Filled.Close
        StatusTone.Unknown -> AppIcons.Filled.Remove
    }

@Composable
private fun StatusTone.containerColors(): TileColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        StatusTone.Healthy -> TileColors(
            statusColors.successContainer,
            statusColors.onSuccessContainer
        )

        StatusTone.Pending, StatusTone.Warning ->
            TileColors(statusColors.warningContainer, statusColors.onWarningContainer)

        StatusTone.Completed -> TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
        StatusTone.Failed -> TileColors(scheme.errorContainer, scheme.onErrorContainer)
        StatusTone.Unknown -> TileColors(scheme.surfaceContainerHighest, scheme.onSurface)
    }
}

@Composable
private fun StatusTone.solidColors(): TileColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        StatusTone.Healthy -> TileColors(statusColors.running, scheme.surface)
        StatusTone.Pending, StatusTone.Warning -> TileColors(statusColors.pending, scheme.surface)
        StatusTone.Completed -> TileColors(scheme.secondary, scheme.onSecondary)
        // Not the scheme's error, which is a pale pink in dark theme.
        StatusTone.Failed -> TileColors(statusColors.failed, scheme.surface)
        StatusTone.Unknown -> TileColors(scheme.onSurfaceVariant, scheme.surface)
    }
}
