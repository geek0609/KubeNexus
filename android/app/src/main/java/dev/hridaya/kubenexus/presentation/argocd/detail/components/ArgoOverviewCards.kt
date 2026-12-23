package dev.hridaya.kubenexus.presentation.argocd.detail.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoSource
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.resources.kinds.ArgoHealth
import dev.hridaya.kubenexus.presentation.resources.kinds.ArgoSync

/** The application's health, large, with whether it matches its source. */
@Composable
internal fun ArgoStatusCard(details: ArgoApplicationDetails, modifier: Modifier = Modifier) {
    val health = ArgoHealth.of(details.healthStatus)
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
                    text = ArgoSync.of(details.syncStatus).label,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = health.label,
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
            }
        }
        details.healthMessage?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
internal fun ArgoOperationSection(details: ArgoApplicationDetails, modifier: Modifier = Modifier) {
    val operation = details.lastOperation
    if (operation == null && !details.operationInProgress) return
    FactSection(
        title = "Last operation",
        items = listOf(
            listOf(
                listOfNotNull(
                    Fact("Result", operation?.phase ?: "Waiting to start"),
                    operation?.finishedAtMillis?.let { Fact("Finished", relativeTime(it)) }
                        ?: operation?.startedAtMillis?.let { Fact("Started", relativeTime(it)) },
                ),
                listOfNotNull(operation?.message?.let { Fact("Message", it) }),
            ),
        ),
        modifier = modifier,
    )
}

@Composable
internal fun ArgoSourcesSection(sources: List<ArgoSource>, modifier: Modifier = Modifier) {
    if (sources.isEmpty()) return
    FactSection(
        title = if (sources.size == 1) "Source" else "Sources",
        items = sources.map { source ->
            listOf(
                listOf(Fact("Repository", source.repoUrl)),
                listOfNotNull(
                    source.path?.let { Fact("Path", it) },
                    source.chart?.let { Fact("Chart", it) },
                    source.ref?.let { Fact("Ref", it) },
                    Fact("Target revision", source.targetRevision ?: "HEAD"),
                ),
            )
        },
        modifier = modifier,
    )
}

@Composable
internal fun ArgoDestinationSection(
    details: ArgoApplicationDetails,
    modifier: Modifier = Modifier,
) {
    val destination = details.destination
    FactSection(
        title = "Destination",
        items = listOf(
            listOf(
                listOfNotNull(
                    (destination.clusterName ?: destination.server)?.let { Fact("Cluster", it) },
                ),
                listOfNotNull(
                    destination.namespace?.let { Fact("Namespace", it) },
                    details.project?.let { Fact("Project", it) },
                ),
            ),
        ),
        modifier = modifier,
    )
}

/** Each of [items] is a block of rows; long values such as URLs get a row to themselves. */
@Composable
private fun FactSection(
    title: String,
    items: List<List<List<Fact>>>,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = title, modifier = modifier) {
        SegmentedColumn(items = items) { rows ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.filter { it.isNotEmpty() }.forEach { FactGrid(it) }
            }
        }
    }
}

private fun relativeTime(millis: Long): String =
    DateUtils.getRelativeTimeSpanString(millis).toString()
