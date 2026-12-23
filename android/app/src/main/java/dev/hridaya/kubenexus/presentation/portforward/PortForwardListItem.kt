package dev.hridaya.kubenexus.presentation.portforward

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import dev.hridaya.kubenexus.presentation.common.components.StatusDot
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** How a tunnel row reads, whichever model it came from. */
internal enum class ForwardRowState { Starting, Ready, Error, Stopped }

/**
 * One tunnel as a segmented list row: status dot, the local address (tap to copy), where it
 * goes, and an open-in-browser shortcut while it is up. [trailing] holds the row's own
 * control, such as Stop.
 */
@Composable
internal fun PortForwardListItem(
    localPort: Int,
    target: String,
    state: ForwardRowState,
    message: String?,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    overline: String? = null,
    shapes: ListItemShapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    trailing: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val address = "127.0.0.1:$localPort"
    val isError = state == ForwardRowState.Error

    SegmentedListItem(
        onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Port forward", address))
        },
        shapes = shapes,
        colors = segmentedListItemColors(),
        modifier = modifier,
        leadingContent = {
            StatusDot(
                color = when (state) {
                    ForwardRowState.Starting -> MaterialTheme.colorScheme.tertiary
                    ForwardRowState.Ready -> MaterialTheme.colorScheme.primary
                    ForwardRowState.Error -> MaterialTheme.colorScheme.error
                    ForwardRowState.Stopped -> MaterialTheme.colorScheme.outline
                },
                pulsing = state == ForwardRowState.Starting || isError,
            )
        },
        overlineContent = overline?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        supportingContent = {
            Text(
                text = when (state) {
                    ForwardRowState.Starting -> "$target · Connecting"
                    ForwardRowState.Ready -> target
                    ForwardRowState.Error -> message ?: "$target · Failed"
                    ForwardRowState.Stopped -> "$target · Stopped"
                },
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                // Pod names are one long word, so cut their middle and keep the port.
                maxLines = if (isError) 2 else 1,
                overflow = if (isError) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state == ForwardRowState.Ready) {
                    IconButton(
                        onClick = { uriHandler.openUri("http://$address") },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open $address in browser",
                        )
                    }
                }
                trailing()
            }
        },
    ) {
        Text(
            text = address,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
        )
    }
}

/** Stop control for a live tunnel row. */
@Composable
internal fun StopForwardButton(localPort: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(AppIcons.Outlined.Stop, contentDescription = "Stop forwarding port $localPort")
    }
}
