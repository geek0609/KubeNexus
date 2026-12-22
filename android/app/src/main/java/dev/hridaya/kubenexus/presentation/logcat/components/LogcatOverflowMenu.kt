package dev.hridaya.kubenexus.presentation.logcat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
fun LogcatOverflowMenu(
    onCopyLogs: () -> Unit,
    onShareLogs: () -> Unit,
    onUploadLogs: () -> Unit,
    onRefreshLogs: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { menuExpanded = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(
                imageVector = AppIcons.Outlined.MoreVert,
                contentDescription = "More Options",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenuPopup(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, 5).shape,
                    text = { Text("Copy All") },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.ContentCopy, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onCopyLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(1, 5).shape,
                    text = { Text("Share Logs") },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.Share, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onShareLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(2, 5).shape,
                    text = { Text("Share as link") },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.CloudUpload, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onUploadLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(3, 5).shape,
                    text = { Text("Refresh Dump") },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.Refresh, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onRefreshLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(4, 5).shape,
                    text = { Text("Clear Logs") },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.DeleteOutline, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onClearLogs()
                    },
                )
            }
        }
    }
}
