package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Expands and shrinks with [value], keeping the last one on screen while it leaves. */
@Composable
fun <T : Any> AnimatedPresence(value: T?, content: @Composable (T) -> Unit) {
    var held by remember { mutableStateOf(value) }
    if (value != null) held = value
    AnimatedVisibility(
        visible = value != null,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        held?.let { content(it) }
    }
}

/** Compose's item animation with the theme's motion specs. */
context(scope: LazyItemScope)
@Composable
fun Modifier.itemMotion(): Modifier = with(scope) {
    animateItem(
        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
}

/**
 * Degrees to rotate a page's main badge by: one full turn in four springy steps, the first time
 * the page is [ready], and not again when scrolling or coming back to it.
 */
@Composable
fun rememberFirstLoadTurn(ready: Boolean): () -> Float {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val angle = remember { Animatable(0f) }
    var turned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready || turned) return@LaunchedEffect
        turned = true
        repeat(4) { step -> angle.animateTo(90f * (step + 1), spec) }
    }
    return { angle.value }
}
