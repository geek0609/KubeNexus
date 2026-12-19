package dev.hridaya.kubenexus.presentation.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch

/**
 * A screen shown over its siblings inside one navigation entry. It slides in and out, and while
 * [enabled] it follows the back gesture with the same shrinking, rounded page and dimmed backdrop
 * as the navigation transitions.
 */
@Composable
internal fun PredictiveBackLayer(
    visible: Boolean,
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInHorizontally(slide) { it },
        exit = slideOutHorizontally(slide) { it } + fadeOut(tween(GESTURE_MS)),
    ) {
        BackGesturePage(enabled, onBack, content)
    }
}

@Composable
private fun BackGesturePage(enabled: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberNavigationEventState(NavigationEventInfo.None)
    val pose = remember { Animatable(0f) }
    var edge by remember { mutableIntStateOf(NavigationEvent.EDGE_LEFT) }
    val scope = rememberCoroutineScope()
    val live = (state.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent
    LaunchedEffect(live) {
        if (live != null) {
            edge = live.swipeEdge
            pose.snapTo(live.progress)
        }
    }
    NavigationBackHandler(
        state = state,
        isBackEnabled = enabled,
        onBackCancelled = { scope.launch { pose.animateTo(0f) } },
        onBackCompleted = onBack,
    )

    val scrim = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        SCRIM_ALPHA_DARK
    } else {
        SCRIM_ALPHA_LIGHT
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val eased = gestureEasing.transform(pose.value)
                drawRect(Color.Black.copy(alpha = scrim * (1f - eased)))
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val eased = gestureEasing.transform(pose.value)
                    val direction = if (edge == NavigationEvent.EDGE_RIGHT) -1 else 1
                    val scale = 1f - (1f - CLOSING_SCALE) * eased
                    scaleX = scale
                    scaleY = scale
                    translationX = direction * size.width * EDGE_SHIFT * eased
                    if (eased > 0f) {
                        shape = RoundedCornerShape(CLOSING_CORNER.toPx() * eased)
                        clip = true
                    }
                }
                .background(MaterialTheme.colorScheme.background),
        ) { content() }
    }
}
