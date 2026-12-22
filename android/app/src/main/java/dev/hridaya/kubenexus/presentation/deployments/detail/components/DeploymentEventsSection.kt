package dev.hridaya.kubenexus.presentation.deployments.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.presentation.common.components.EventCard

/**
 * Recent Deployment events.
 * The section title carries the event count; each row shows its own age, so
 * the latest event's age is always the first row's. Ages render from
 * [K8sEventSummary.lastTimestampMillis] on every composition instead of a
 * frozen preformatted string, matching how pod rows behave.
 */
@Composable
internal fun DeploymentEventsSection(
    events: List<K8sEventSummary>,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        DescribeSectionTitle(text = "Events (${events.size})")
        events.forEach { event ->
            EventCard(event = event)
        }
    }
}
