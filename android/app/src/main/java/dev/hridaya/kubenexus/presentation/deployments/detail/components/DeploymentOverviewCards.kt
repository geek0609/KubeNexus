package dev.hridaya.kubenexus.presentation.deployments.detail.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.DeploymentDetails
import dev.hridaya.kubenexus.domain.model.DeploymentSummary
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.ImageName
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentHealth

/** How many replicas are ready, large, over the rollout's progress. */
@Composable
internal fun DeploymentStatusCard(
    deployment: DeploymentSummary,
    modifier: Modifier = Modifier,
    details: DeploymentDetails? = null,
) {
    val desired = details?.desiredReplicas ?: deployment.desiredReplicas
    val ready = details?.readyReplicas ?: deployment.readyReplicas
    val available = details?.availableReplicas ?: deployment.availableReplicas
    val updated = details?.updatedReplicas ?: ready
    val health = DeploymentHealth.of(desired, ready, available)
    val scheme = MaterialTheme.colorScheme

    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            StatusShape(
                tone = health.tone,
                label = null,
                size = 64.dp,
                prominent = true,
            )
            Column {
                Text(
                    text = health.label,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "$ready/$desired ready",
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
            }
        }
        LinearWavyProgressIndicator(
            progress = { if (desired > 0) ready.toFloat() / desired else 0f },
            trackColor = scheme.onPrimaryContainer.copy(alpha = 0.2f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
        FactGrid(
            facts = listOf(
                Fact("Desired", "$desired"),
                Fact("Ready", "$ready"),
                Fact("Available", "$available"),
                Fact("Updated", "$updated"),
            ),
            minColumnWidth = 60.dp,
        )
        Text(
            text = DateUtils.getRelativeTimeSpanString(deployment.creationTimestampMillis).toString(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
internal fun DeploymentImagesCard(images: List<String>, modifier: Modifier = Modifier) {
    SegmentedListSection(title = "Images", modifier = modifier) {
        SegmentedColumn(items = images) { image ->
            ImageName(image = image, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
