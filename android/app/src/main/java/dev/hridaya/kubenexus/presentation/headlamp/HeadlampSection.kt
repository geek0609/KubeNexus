package dev.hridaya.kubenexus.presentation.headlamp

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.headlamp.HeadlampService
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** Home category of the cluster's Headlamp installs, one row each. */
@Composable
fun HeadlampSection(
    services: List<HeadlampService>,
    opening: HeadlampService?,
    onOpen: (HeadlampService) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = "Web UI", modifier = modifier) {
        services.forEachIndexed { index, service ->
            val isOpening = service == opening
            ResourcePreferenceCard(
                title = "Headlamp",
                subtitle = "${service.namespace}/${service.name}",
                icon = AppIcons.Outlined.Language,
                onClick = { onOpen(service) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = services.size),
                modifier = Modifier.semantics {
                    if (isOpening) stateDescription = "Opening"
                },
                trailing = {
                    if (isOpening) {
                        AppLoadingIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open in browser",
                        )
                    }
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HeadlampSectionPreview() {
    val services = listOf(
        HeadlampService("1", "kube-system", "headlamp", 80),
        HeadlampService("1", "tools", "my-headlamp", 80),
    )
    KubeNexusTheme {
        HeadlampSection(services = services, opening = services.last(), onOpen = {})
    }
}
