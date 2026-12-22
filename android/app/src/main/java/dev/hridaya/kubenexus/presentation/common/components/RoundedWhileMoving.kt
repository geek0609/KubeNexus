package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Rounds a page's corners while it is in transition. Material's navigation transforms move and
 * scale pages but do not clip them.
 */
@Composable
internal fun Modifier.roundedWhileMoving(moving: Boolean): Modifier {
    val radius by animateDpAsState(
        targetValue = if (moving) 32.dp else 0.dp,
        // An effects spec, because a bouncing one would take the radius below zero.
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "page_corners",
    )
    return graphicsLayer {
        clip = radius > 0.dp
        shape = RoundedCornerShape(radius)
    }
}
