package dev.hridaya.kubenexus.presentation.main

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

private const val PARALLAX_DIVISOR = 4
internal val slide = tween<IntOffset>(durationMillis = GESTURE_MS, easing = LinearOutSlowInEasing)

/**
 * Telegram's page slide: the new screen covers the old one from the right while the old one
 * drifts a quarter of its width to the left.
 */
internal fun pushTransition(motion: BackMotion): ContentTransform {
    motion.popping = false
    motion.gesture = false
    return pushSpec
}

private val pushSpec = ContentTransform(
    targetContentEnter = slideInHorizontally(slide) { it },
    initialContentExit = slideOutHorizontally(slide) { -it / PARALLAX_DIVISOR },
    targetContentZIndex = 1f,
)

/** The reverse, for back presses and the back gesture: the top screen peels off to the right. */
internal fun popTransition(motion: BackMotion): ContentTransform {
    motion.popping = true
    motion.gesture = false
    return popSpec
}

private val popSpec = ContentTransform(
    targetContentEnter = slideInHorizontally(slide) { -it / PARALLAX_DIVISOR },
    initialContentExit = slideOutHorizontally(slide) { it },
    targetContentZIndex = -1f,
)

internal const val CLOSING_SCALE = 0.85f
private const val ENTERING_SCALE = 0.95f
internal const val GESTURE_MS = 375

/** How far a released gesture has travelled before the closing page starts flying off. */
private const val GESTURE_REACH = 0.7f

/** Width fraction a page scaled to [CLOSING_SCALE] must move to touch the screen edge. */
internal const val EDGE_SHIFT = (1f - CLOSING_SCALE) / 2f

internal val gestureEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** Holds the closing page near the screen while dragging, then carries it off on commit. */
private val closingSlideEasing = Easing { p ->
    if (p < GESTURE_REACH) {
        p / GESTURE_REACH * EDGE_SHIFT
    } else {
        EDGE_SHIFT + (p - GESTURE_REACH) / (1f - GESTURE_REACH) * (1f - EDGE_SHIFT)
    }
}

/**
 * Back gesture in the style of exteraGram: the closing page shrinks and slides towards the
 * side opposite the swipe while the page beneath grows into place. [swipeEdge] is a
 * `NavigationEvent` edge. The rounded corners and scrim come from [backMotionDecorator].
 */
internal fun predictivePopTransition(motion: BackMotion, swipeEdge: Int): ContentTransform {
    val direction = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1
    motion.popping = true
    motion.gesture = true
    motion.direction = direction
    return ContentTransform(
        targetContentEnter = scaleIn(
            animationSpec = tween(GESTURE_MS, easing = gestureEasing),
            initialScale = ENTERING_SCALE,
        ) + slideInHorizontally(tween(GESTURE_MS, easing = gestureEasing)) {
            -direction * it / ENTERING_OFFSET_DIVISOR
        },
        initialContentExit = scaleOut(
            animationSpec = tween(GESTURE_MS, easing = gestureEasing),
            targetScale = CLOSING_SCALE,
        ) + slideOutHorizontally(tween(GESTURE_MS, easing = closingSlideEasing)) {
            direction * it
        },
        targetContentZIndex = -1f,
    )
}

private const val ENTERING_OFFSET_DIVISOR = 8

internal val CLOSING_CORNER = 40.dp
internal const val SCRIM_ALPHA_LIGHT = 0.2f
internal const val SCRIM_ALPHA_DARK = 0.5f

/**
 * Whether the screens in motion are going back. The transition specs set it as they are chosen
 * and [backMotionDecorator] reads it every frame, because an exiting page looks the same to the
 * decorator whether it is closing or being covered by a new screen. Opening a screen gets no
 * corners or scrim.
 */
internal class BackMotion {
    var popping = false
    var gesture = false
    var direction = 1
}

/**
 * Rounds the corners of the page that is closing and dims the page beneath it, both following
 * the transition so they track the back gesture and settle when it commits or is cancelled.
 */
internal fun backMotionDecorator(motion: BackMotion) = NavEntryDecorator<NavKey>(decorate = { entry ->
    val transition = LocalNavAnimatedContentScope.current.transition
    val closing by transition.animateFloat(
        transitionSpec = { tween(GESTURE_MS, easing = gestureEasing) },
        label = "closing",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    val covered by transition.animateFloat(
        transitionSpec = { tween(GESTURE_MS, easing = gestureEasing) },
        label = "covered",
    ) { if (it == EnterExitState.PreEnter) 1f else 0f }
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    val dragging = dispatcher?.transitionState?.collectAsState()?.value is NavigationEventTransitionState.InProgress
    var fadeFrom by remember { mutableFloatStateOf(0f) }
    val slideProgress by transition.animateFloat(
        transitionSpec = { tween(GESTURE_MS, easing = closingSlideEasing) },
        label = "slide",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    var releasedSlide by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dragging) {
        fadeFrom = if (dragging) 2f else closing
        releasedSlide = if (dragging) -1f else slideProgress
    }
    val scrim = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        SCRIM_ALPHA_DARK
    } else {
        SCRIM_ALPHA_LIGHT
    }

    Box(
        Modifier
            .graphicsLayer {
                val rounding = closing
                val from = fadeFrom
                val slid = slideProgress
                val released = releasedSlide
                if (motion.popping && rounding > 0f) {
                    if (motion.gesture) {
                        val scale = 1f - (1f - CLOSING_SCALE) * rounding
                        translationX = motion.direction * size.width *
                            (heldSlide(slid, released) - slid) / scale
                    }
                    if (from < 1f) alpha = 1f - ((rounding - from) / (1f - from)).coerceIn(0f, 1f)
                    shape = RoundedCornerShape(CLOSING_CORNER.toPx() * rounding)
                    clip = true
                }
            }
            .background(MaterialTheme.colorScheme.background)
            .drawWithContent {
                val dimming = covered
                drawContent()
                if (motion.popping && dimming > 0f) {
                    drawRect(Color.Black.copy(alpha = scrim * dimming))
                }
            },
    ) { entry.Content() }
})

private fun heldSlide(slid: Float, released: Float): Float = when {
    released < 0f -> minOf(slid, EDGE_SHIFT)
    released <= EDGE_SHIFT || released >= 0.999f -> slid
    slid < released -> EDGE_SHIFT * slid / released
    else -> EDGE_SHIFT + (slid - released) * (1f - EDGE_SHIFT) / (1f - released)
}
