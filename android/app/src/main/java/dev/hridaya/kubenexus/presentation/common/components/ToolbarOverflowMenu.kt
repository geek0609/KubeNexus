package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.ui.icons.AppIcons

internal data class OverflowItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

/** The "more" button of a floating toolbar, with its menu. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ToolbarOverflowMenu(items: List<OverflowItem>, contentDescription: String) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(AppIcons.Outlined.MoreVert, contentDescription = contentDescription)
        }
        DropdownMenuPopup(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                items.forEachIndexed { index, item ->
                    DropdownMenuItem(
                        shape = MenuDefaults.itemShape(index, items.size).shape,
                        text = { Text(item.label) },
                        leadingIcon = { Icon(item.icon, contentDescription = null) },
                        enabled = item.enabled,
                        onClick = {
                            menuOpen = false
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}
