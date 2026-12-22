package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.core.common.util.TimeFormatter
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.groupsWith
import dev.hridaya.kubenexus.presentation.resources.isGatewayApi
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** The resource kinds of the active cluster, grouped as [groupsWith] lists them. */
@Composable
fun HomeWorkloadsList(
    lastRefreshedAt: Long?,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    customResources: List<ResourcePresentation<*>> = emptyList(),
    listState: LazyListState = rememberLazyListState(),
) {
    val groups = remember(customResources) { ResourceCatalog.groupsWith(customResources) }
    val customGroups = remember(customResources) {
        customResources.filterNot { it.isGatewayApi }.groupBy { it.kind.type.group }.toSortedMap()
    }
    var expandedGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = modifier.fillMaxSize(),
    ) {
        groups.forEachIndexed { groupIndex, group ->
            item(key = "header/${group.title}", contentType = "header") {
                Box(itemMotion()) {
                    // The refresh time belongs to the whole list, so it is shown once.
                    ResourceGroupHeader(
                        title = group.title,
                        lastRefreshedAt = lastRefreshedAt.takeIf { groupIndex == 0 },
                        modifier = Modifier.padding(top = GROUP_SPACING),
                    )
                }
            }
            item(key = "group/${group.title}", contentType = "group") {
                Box(itemMotion()) {
                    GroupEntries(
                        group = group,
                        onOpenResources = onOpenResources,
                    )
                }
            }
        }

        if (customGroups.isNotEmpty()) {
            item(key = "header/custom", contentType = "header") {
                Box(itemMotion()) {
                    ResourceGroupHeader(
                        title = "Custom resources",
                        lastRefreshedAt = null,
                        modifier = Modifier.padding(top = GROUP_SPACING),
                    )
                }
            }
            val segments = accordionSegments(
                groups = customGroups.map { (apiGroup, resources) -> apiGroup to resources.size },
                isOpen = { it in expandedGroups },
            )
            customGroups.forEach { (apiGroup, resources) ->
                val expanded = apiGroup in expandedGroups
                val segment = segments.getValue(apiGroup)
                item(key = "custom/$apiGroup", contentType = "accordion") {
                    AccordionHeader(
                        title = apiGroup,
                        subtitle = if (resources.size == 1) "1 resource" else "${resources.size} resources",
                        expanded = expanded,
                        onClick = {
                            expandedGroups =
                                if (expanded) expandedGroups - apiGroup else expandedGroups + apiGroup
                        },
                        shapes = segment.shapes(),
                        modifier = itemMotion()
                            .padding(top = if (segment.index == 0) ACCORDION_SPACING else 0.dp),
                    )
                }
                if (expanded) {
                    itemsIndexed(
                        resources,
                        key = { _, presentation -> presentation.key },
                        contentType = { _, _ -> "custom-resource" },
                    ) { index, presentation ->
                        ResourcePreferenceCard(
                            title = presentation.title,
                            subtitle = presentation.description,
                            icon = null,
                            onClick = { onOpenResources(presentation) },
                            shapes = segment.shapes(child = index),
                            modifier = itemMotion(),
                        )
                    }
                }
            }
        }
    }
}

/** Where an accordion's header sits in its segmented block; its open rows follow it. */
internal data class AccordionSegment(val index: Int, val count: Int) {
    @Composable
    fun shapes(child: Int? = null): ListItemShapes = ListItemDefaults.segmentedShapes(
        index = if (child == null) index else index + 1 + child,
        count = count,
    )
}

/**
 * Lays accordions out as segmented blocks: a run of collapsed headers joins into one block,
 * and an open group (its header plus its [groups] row count) stands alone.
 */
internal fun <K> accordionSegments(
    groups: List<Pair<K, Int>>,
    isOpen: (K) -> Boolean,
): Map<K, AccordionSegment> {
    val blocks = mutableListOf<MutableList<Pair<K, Int>>>()
    for (group in groups) {
        val last = blocks.lastOrNull()
        if (last == null || isOpen(group.first) || isOpen(last.first().first)) {
            blocks += mutableListOf(group)
        } else {
            last += group
        }
    }
    val segments = mutableMapOf<K, AccordionSegment>()
    for (block in blocks) {
        val count = block.sumOf { (key, rows) -> if (isOpen(key)) rows + 1 else 1 }
        var index = 0
        for ((key, rows) in block) {
            segments[key] = AccordionSegment(index, count)
            index += if (isOpen(key)) rows + 1 else 1
        }
    }
    return segments
}

private val GROUP_SPACING = 10.dp
private val ACCORDION_SPACING = 6.dp

/** A collapsible group of custom resources: tapping it shows or hides the group's kinds. */
@Composable
internal fun AccordionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    icon: ImageVector = AppIcons.Outlined.Folder,
    expandable: Boolean = true,
) {
    val colors = segmentedListItemColors()
    ResourcePreferenceCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onClick,
        shapes = shapes,
        enabled = expandable,
        // With nothing to open it is still information, so it is not faded out.
        colors = colors.copy(
            disabledContainerColor = colors.containerColor,
            disabledContentColor = colors.contentColor,
            disabledLeadingContentColor = colors.leadingContentColor,
            disabledSupportingContentColor = colors.supportingContentColor,
        ),
        modifier = modifier.semantics {
            if (!expandable) return@semantics
            stateDescription = if (expanded) "Expanded" else "Collapsed"
            if (expanded) collapse { onClick(); true } else expand { onClick(); true }
        },
        trailing = {
            if (!expandable) return@ResourcePreferenceCard
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "accordion_chevron",
            )
            Icon(
                imageVector = AppIcons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation),
            )
        },
    )
}

@Composable
internal fun ResourceGroupHeader(
    title: String?,
    lastRefreshedAt: Long?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = if (title == null) Arrangement.End else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
        }

        if (lastRefreshedAt != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = TimeFormatter.formatLastRefreshed(lastRefreshedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GroupEntries(
    group: ResourceGroup,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
) {
    val count = group.resources.size + group.upcoming.size
    Column(
        modifier = Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        group.resources.forEachIndexed { index, presentation ->
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description,
                icon = presentation.icon,
                onClick = { onOpenResources(presentation) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            )
        }
        group.upcoming.forEachIndexed { index, upcoming ->
            ResourcePreferenceCard(
                title = upcoming.title,
                subtitle = upcoming.description,
                icon = upcoming.icon,
                onClick = {},
                shapes = ListItemDefaults.segmentedShapes(
                    index = group.resources.size + index,
                    count = count
                ),
                enabled = false,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeWorkloadsListPreview() {
    KubeNexusTheme {
        HomeWorkloadsList(
            lastRefreshedAt = System.currentTimeMillis(),
            onOpenResources = {},
        )
    }
}
