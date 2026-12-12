package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.domain.model.PodConditionDetail
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn

@Composable
internal fun ConditionsCard(
    conditions: List<PodConditionDetail>,
    modifier: Modifier = Modifier,
) {
    SegmentedColumn(items = conditions, modifier = modifier) { condition ->
        ConditionRow(condition = condition)
    }
}
