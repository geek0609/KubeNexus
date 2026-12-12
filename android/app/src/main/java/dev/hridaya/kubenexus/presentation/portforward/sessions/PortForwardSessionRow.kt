package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.domain.model.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.model.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.model.PortForwardTargetKind
import dev.hridaya.kubenexus.presentation.portforward.ForwardRowState
import dev.hridaya.kubenexus.presentation.portforward.PortForwardListItem
import dev.hridaya.kubenexus.presentation.portforward.StopForwardButton

/** One tunnel in the global sheet; Stop while live, Dismiss once stopped. */
@Composable
internal fun PortForwardSessionRow(
    session: ActivePortForwardSession,
    index: Int,
    count: Int,
    onAction: (PortForwardSessionsUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = when (session.kind) {
        PortForwardTargetKind.Pod -> "Pod"
        PortForwardTargetKind.Service -> "Service"
    }
    val remoteHost = session.podName?.takeIf { it.isNotBlank() } ?: session.targetName
    PortForwardListItem(
        localPort = session.localPort,
        target = "$remoteHost:${session.remotePort}",
        state = when (session.status) {
            PortForwardSessionStatus.STARTING -> ForwardRowState.Starting
            PortForwardSessionStatus.READY -> ForwardRowState.Ready
            PortForwardSessionStatus.ERROR -> ForwardRowState.Error
            PortForwardSessionStatus.STOPPED -> ForwardRowState.Stopped
        },
        message = session.message,
        index = index,
        count = count,
        overline = "$kind · ${session.title}",
        modifier = modifier,
    ) {
        if (session.isStopped) {
            TextButton(
                onClick = { onAction(PortForwardSessionsUiAction.DismissStopped(session.handleId)) },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text("Dismiss")
            }
        } else {
            StopForwardButton(session.localPort) {
                onAction(PortForwardSessionsUiAction.Stop(session.handleId))
            }
        }
    }
}
