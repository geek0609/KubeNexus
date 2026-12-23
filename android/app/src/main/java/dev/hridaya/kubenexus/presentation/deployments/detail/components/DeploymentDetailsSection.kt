package dev.hridaya.kubenexus.presentation.deployments.detail.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.DeploymentDetails
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ConditionRow
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.LabelTags
import dev.hridaya.kubenexus.presentation.common.components.MetadataEntriesCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * Everything below the status/images overview cards: strategy, selector,
 * conditions, labels/annotations, events. The overview stays visible while
 * this section loads or fails, mirroring the pods describe behavior of never
 * blocking the whole screen on one fetch.
 */
@Composable
internal fun DeploymentDetailsSection(
    isDetailsLoading: Boolean,
    details: DeploymentDetails?,
    detailsErrorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        when {
            details != null -> Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (details.selectorMatchLabels.isNotEmpty()) {
                    SegmentedListSection(title = "Selector") { LabelTags(details.selectorMatchLabels) }
                }

                if (details.conditions.isNotEmpty()) {
                    SegmentedListSection(title = "Conditions") {
                        SegmentedColumn(items = details.conditions) {
                            ConditionRow(it.type, it.status, it.reason, it.lastUpdateMillis)
                        }
                    }
                }

                val strategy = listOfNotNull(
                    details.strategyType?.let { Fact("Strategy", it) },
                    details.minReadySeconds?.let { Fact("Min ready seconds", "$it") },
                )
                if (strategy.isNotEmpty()) {
                    SegmentedListSection(title = "Strategy") {
                        SegmentedColumn(items = listOf(strategy)) { FactGrid(it) }
                    }
                }

                if (details.labels.isNotEmpty()) {
                    SegmentedListSection(title = "Labels") { MetadataEntriesCard(details.labels) }
                }

                if (details.annotations.isNotEmpty()) {
                    SegmentedListSection(title = "Annotations") { MetadataEntriesCard(details.annotations) }
                }

                if (details.events.isNotEmpty()) {
                    DeploymentEventsSection(events = details.events)
                }
            }

            isDetailsLoading -> DescribeProgressCard()
            else -> DescribeErrorCard(
                errorMessage = detailsErrorMessage,
                onRetry = onRetry,
            )
        }
    }
}

/** Inline indicator so the summary card above keeps rendering during load. */
@Composable
private fun DescribeProgressCard(
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Loading describe details",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppLoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun DescribeErrorCard(
    errorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Icon(
                imageVector = AppIcons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = errorMessage
                    ?: "Couldn't load details",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
                    Icon(
                        imageVector = AppIcons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry")
                }
            }
        }
    }
}
