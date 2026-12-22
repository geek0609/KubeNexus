package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent

@Composable
fun ExploreExplainLoadingState(
    resourceKind: String,
    modifier: Modifier = Modifier,
) {
    LoadingContent(modifier = modifier, message = "Loading schema explanation for $resourceKind")
}
