package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt

internal enum class RevealValue { Closed, Open, Full }

private val ActionWidth = 48.dp
private val MinActionWidth = 6.dp

/**
 * A row that slides aside to reveal [actions], [actionCount] of them, the primary one last.
 * A full swipe runs [onFullSwipe], then the row closes again in case it stays listed.
 */
@Composable
internal fun SwipeToReveal(
    state: AnchoredDraggableState<RevealValue>,
    actionCount: Int,
    onFullSwipe: () -> Unit,
    actions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (revealed: Boolean) -> Unit,
) {
    val currentOnFullSwipe by rememberUpdatedState(onFullSwipe)
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.collect {
            if (it == RevealValue.Full) {
                currentOnFullSwipe()
                state.animateTo(RevealValue.Closed)
            }
        }
    }
    val revealed by remember(state) { derivedStateOf { state.offset < 0f } }
    val settle = AnchoredDraggableDefaults.flingBehavior(state)
    val fling = remember(state, settle) {
        object : FlingBehavior {
            // From closed, only distance reaches the primary action; a quick flick must not.
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val pastOpen = state.offset < state.anchors.positionOf(RevealValue.Open)
                val flick = initialVelocity < 0f && state.settledValue == RevealValue.Closed && pastOpen
                return with(settle) { performFling(if (flick) 0f else initialVelocity) }
            }
        }
    }

    Box(
        modifier.anchoredDraggable(
            state = state,
            orientation = Orientation.Horizontal,
            // A grab while the row closes again would leave it stuck fully swiped.
            enabled = state.settledValue != RevealValue.Full,
            flingBehavior = fling,
        ),
    ) {
        Layout(
            content = { if (revealed) actions() },
            modifier = Modifier.matchParentSize(),
        ) { measurables, constraints ->
            val full = constraints.maxWidth
            val gap = ListItemDefaults.SegmentedGap.roundToPx()
            val action = ActionWidth.roundToPx()
            val open = actionCount * (action + gap)
            val width = if (state.offset.isNaN()) 0 else -state.offset.roundToInt()
            val others = if (width <= open) {
                width / actionCount - gap
            } else {
                lerp(action, MinActionWidth.roundToPx(), (width - open) / (full - open).toFloat())
            }.coerceAtLeast(0)
            val placeables = measurables.mapIndexed { i, measurable ->
                val last = width - (actionCount - 1) * (others + gap) - gap
                val w = if (i == measurables.lastIndex) last.coerceAtLeast(0) else others
                measurable.measure(Constraints.fixed(w, constraints.maxHeight))
            }
            layout(full, constraints.maxHeight) {
                state.updateAnchors(
                    DraggableAnchors {
                        RevealValue.Closed at 0f
                        RevealValue.Open at -open.toFloat()
                        RevealValue.Full at -full.toFloat()
                    },
                )
                var x = full - width
                placeables.forEach {
                    x += gap
                    it.placeRelative(x, 0)
                    x += it.width
                }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(if (state.offset.isNaN()) 0 else state.offset.roundToInt(), 0) }
                .graphicsLayer { alpha = 1f - (state.progress(RevealValue.Open, RevealValue.Full) * 2f - 1f).coerceIn(0f, 1f) },
        ) { content(revealed) }
    }
}
