package dev.hridaya.kubenexus.presentation.pods.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
internal fun LogViewerHeaderBar(
    isStreaming: Boolean,
    visibleCount: Int,
    showSearch: Boolean,
    wrapLines: Boolean,
    onToggleSearch: () -> Unit,
    onToggleWrap: () -> Unit,
    onCopyAll: () -> Unit,
    onExportFile: () -> Unit,
    onExportPastebin: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showExportMenu by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .background(TerminalHeaderBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (isStreaming) TerminalGreen else TerminalYellow,
                        shape = MaterialTheme.shapes.full,
                    ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isStreaming) "LIVE LOGS" else "LOGS",
                style = MaterialTheme.typography.bodySmallEmphasized.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = TerminalText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "($visibleCount)",
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = TerminalGutter,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconToggleButton(
                checked = showSearch,
                onCheckedChange = { onToggleSearch() },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = TerminalText,
                    checkedContentColor = TerminalCyan,
                ),
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.Search,
                    contentDescription = "Search",
                    modifier = Modifier.size(16.dp),
                )
            }

            IconToggleButton(
                checked = wrapLines,
                onCheckedChange = { onToggleWrap() },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = TerminalGutter,
                    checkedContentColor = TerminalGreen,
                ),
            ) {
                Icon(
                    imageVector = AppIcons.AutoMirrored.Outlined.WrapText,
                    contentDescription = "Wrap lines",
                    modifier = Modifier.size(16.dp),
                )
            }

            IconButton(
                onClick = onCopyAll,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.ContentCopy,
                    contentDescription = "Copy all",
                    tint = TerminalText,
                    modifier = Modifier.size(16.dp),
                )
            }

            Box {
                IconButton(
                    onClick = { showExportMenu = true },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = AppIcons.Outlined.FileUpload,
                        contentDescription = "Export logs",
                        tint = TerminalText,
                        modifier = Modifier.size(16.dp),
                    )
                }

                DropdownMenuPopup(
                    expanded = showExportMenu,
                    onDismissRequest = { showExportMenu = false },
                ) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                        DropdownMenuItem(
                            shape = MenuDefaults.itemShape(0, 2).shape,
                            text = { Text("Export as file") },
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.Outlined.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showExportMenu = false
                                onExportFile()
                            },
                        )
                        DropdownMenuItem(
                            shape = MenuDefaults.itemShape(1, 2).shape,
                            text = { Text("Upload to dpaste.org…") },
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.Outlined.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showExportMenu = false
                                onExportPastebin()
                            },
                        )
                    }
                }
            }

            IconButton(
                onClick = onClearLogs,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.Clear,
                    contentDescription = "Clear",
                    tint = TerminalText,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
