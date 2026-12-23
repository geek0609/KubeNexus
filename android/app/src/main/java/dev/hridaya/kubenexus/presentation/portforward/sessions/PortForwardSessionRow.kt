package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import dev.hridaya.kubenexus.domain.model.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.model.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.model.PortForwardTargetKind
import dev.hridaya.kubenexus.presentation.portforward.ForwardRowState
import dev.hridaya.kubenexus.presentation.portforward.PortForwardListItem
import dev.hridaya.kubenexus.presentation.portforward.StopForwardButton
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.launch

/** One tunnel in the global sheet; Stop while live, Dismiss once stopped. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val remove = {
        onAction(
            if (session.isStopped) PortForwardSessionsUiAction.DismissStopped(session.handleId)
            else PortForwardSessionsUiAction.Stop(session.handleId),
        )
    }
    val reveal = remember { AnchoredDraggableState(RevealValue.Closed) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val canOpen = session.status == PortForwardSessionStatus.READY
    val open = { uriHandler.openUri("http://127.0.0.1:${session.localPort}") }
    val close = { scope.launch { reveal.animateTo(RevealValue.Closed) } }
    val removeLabel = if (session.isStopped) "Dismiss" else "Stop"
    val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    SwipeToReveal(
        state = reveal,
        actionCount = if (canOpen) 2 else 1,
        onFullSwipe = remove,
        modifier = modifier,
        actions = {
            if (canOpen) {
                FilledTonalIconButton(onClick = { open(); close() }, shape = CircleShape) {
                    Icon(AppIcons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open in browser")
                }
            }
            FilledIconButton(onClick = { remove(); close() }, shape = CircleShape) {
                Icon(
                    if (session.isStopped) AppIcons.Outlined.Close else AppIcons.Outlined.Stop,
                    contentDescription = removeLabel,
                )
            }
        },
    ) { revealed ->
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
            shapes = if (revealed) shapes.copy(shape = MaterialTheme.shapes.large) else shapes,
            modifier = Modifier.semantics {
                customActions = listOfNotNull(
                    if (canOpen) CustomAccessibilityAction("Open in browser") { open(); true } else null,
                    CustomAccessibilityAction(removeLabel) { remove(); true },
                )
            },
        ) {
            if (session.isStopped) {
                TextButton(
                    onClick = remove,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text("Dismiss")
                }
            } else {
                StopForwardButton(session.localPort, remove)
            }
        }
    }
}
