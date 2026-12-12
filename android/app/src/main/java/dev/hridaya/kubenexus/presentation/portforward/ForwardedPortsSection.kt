package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection

/** The tunnels open to this object, listed on its detail page. */
@Composable
fun ForwardedPortsSection(
    forwards: List<ActivePortForward>,
    onStopClick: (handleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = "Forwarded ports", modifier = modifier) {
        forwards.forEachIndexed { index, forward ->
            PortForwardListItem(
                localPort = forward.localPort,
                target = forward.targetLabel,
                state = when (forward.status) {
                    PortForwardStatus.STARTING -> ForwardRowState.Starting
                    PortForwardStatus.READY -> ForwardRowState.Ready
                    PortForwardStatus.ERROR -> ForwardRowState.Error
                },
                message = forward.message,
                index = index,
                count = forwards.size,
            ) {
                StopForwardButton(forward.localPort) { onStopClick(forward.handleId) }
            }
        }
    }
}
