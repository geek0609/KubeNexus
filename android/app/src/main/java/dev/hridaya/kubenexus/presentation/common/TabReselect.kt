package dev.hridaya.kubenexus.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow

/** Emits when the navigation bar item of the tab being shown is tapped again. */
val LocalTabReselect = staticCompositionLocalOf<Flow<*>> { emptyFlow<Unit>() }

@Composable
fun OnTabReselect(action: suspend () -> Unit) {
    val reselects = LocalTabReselect.current
    val current by rememberUpdatedState(action)
    LaunchedEffect(reselects) { reselects.collectLatest { current() } }
}
