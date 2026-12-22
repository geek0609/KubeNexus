package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun PreferenceNavigationItem(
    title: String,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = icon?.let { rememberVectorPainter(it) },
    subtitle: String? = null,
) {
    PreferenceRow(
        title = title,
        subtitle = subtitle,
        shapes = shapes,
        modifier = modifier,
        onClick = onClick,
        leadingContent = painter?.let { { Icon(painter = it, contentDescription = null) } },
        trailingContent = {
            Icon(
                imageVector = AppIcons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
            )
        },
    )
}

@Composable
fun PreferenceSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PreferenceRow(
        title = title,
        subtitle = subtitle,
        shapes = shapes,
        modifier = modifier,
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        leadingContent = { Icon(imageVector = icon, contentDescription = null) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        Icon(
                            imageVector = AppIcons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        },
    )
}

@Composable
fun AboutItem(
    versionName: String,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    PreferenceRow(
        title = "KubeNexus",
        // Registered mark of LF Projects, LLC: adjectival use only, never in the product
        // name. See legal/TRADEMARK-NOTICE.md.
        subtitle = "Client for Kubernetes® clusters\nv$versionName",
        shapes = shapes,
        modifier = modifier,
        leadingContent = { Icon(imageVector = AppIcons.Outlined.Info, contentDescription = null) },
    )
}

data class ModuleInfo(
    val title: String,
    val subtitle: String,
    val version: String,
    val icon: ImageVector,
)

@Composable
fun ModuleItem(
    module: ModuleInfo,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    PreferenceRow(
        title = module.title,
        subtitle = module.subtitle,
        shapes = shapes,
        modifier = modifier,
        leadingContent = { Icon(imageVector = module.icon, contentDescription = null) },
        trailingContent = {
            Text(
                text = module.version,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
            )
        },
    )
}

@Composable
private fun PreferenceRow(
    title: String,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val supportingContent: (@Composable () -> Unit)? = subtitle?.let { { Text(it) } }
    val content: @Composable () -> Unit = { Text(title) }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = segmentedListItemColors(),
            content = content,
        )
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = segmentedListItemColors(),
            content = content,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreferenceItemsPreview() {
    KubeNexusTheme {
        SegmentedListSection(title = "Preview") {
            PreferenceNavigationItem(
                icon = AppIcons.Outlined.BugReport,
                title = "Logcat",
                subtitle = "Inspect application logs",
                onClick = {},
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
            )
            ModuleItem(
                module = ModuleInfo(
                    title = "Android App",
                    subtitle = "dev.hridaya.kubenexus",
                    version = "abc1234",
                    icon = AppIcons.Outlined.Android,
                ),
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
            )
            AboutItem(
                versionName = "1.0.2",
                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
            )
        }
    }
}
