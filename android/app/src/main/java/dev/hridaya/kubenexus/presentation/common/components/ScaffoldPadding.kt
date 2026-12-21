package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * Scaffold padding without its bottom, for a screen whose scrolling content takes
 * [PaddingValues.calculateBottomPadding] as its own bottom padding, so it scrolls under the
 * navigation bar instead of stopping above it.
 */
@Composable
fun PaddingValues.excludingBottom(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
    )
}
