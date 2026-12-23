package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateBounds
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.SpoilerText
import dev.hridaya.kubenexus.presentation.common.components.StatusDot
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.home.UsageStat
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.LocalStatusColors

private val MinTileWidth = 140.dp
private val MinStatWidth = 92.dp
private val TileGap = 8.dp

/**
 * Home category of clusters: the active one as the page's hero with its live [usage], then the
 * others as tiles that switch to them, ending with Manage clusters. Switching makes the two
 * clusters trade places: each card stays the same element and moves, resizes and recolours.
 */
@Composable
fun ClusterSelectorSection(
    clusters: List<Cluster>,
    activeClusterId: String?,
    connectionStatus: ClusterConnectionStatus,
    onSelectCluster: (String) -> Unit,
    onManageClustersClick: () -> Unit,
    modifier: Modifier = Modifier,
    usage: List<UsageStat> = emptyList(),
    onRenameCluster: (Cluster) -> Unit = {},
    onDeleteCluster: (Cluster) -> Unit = {},
    onShowClusterInfo: (Cluster) -> Unit = {},
) {
    val byId = clusters.associateBy { it.id }
    var order by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val current = tradePlaces(order, byId.keys, activeClusterId)
    if (current != order) order = current

    val hasHero = activeClusterId in byId
    val turn = rememberFirstLoadTurn(ready = hasHero)

    // Bounds are measured from the parent, so without this box a list's padding shifts the motion.
    Box(modifier = modifier.fillMaxWidth()) {
        SharedTransitionLayout {
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
            val moving = Modifier.animateBounds(
                lookaheadScope = this,
                boundsTransform = { _, _ -> spatial },
            )
            HeroGrid(
                hasHero = hasHero,
                minTileWidth = MinTileWidth,
                gap = TileGap,
                modifier = Modifier.fillMaxWidth(),
            ) {
                current.mapNotNull(byId::get).forEach { cluster ->
                    key(cluster.id) {
                        val active = cluster.id == activeClusterId
                        var menuExpanded by remember { mutableStateOf(false) }
                        Box(
                            propagateMinConstraints = true,
                            // The card that grows passes over the one that shrinks.
                            modifier = Modifier
                                .zIndex(if (active) 1f else 0f)
                                .then(moving),
                        ) {
                            ClusterCard(
                                cluster = cluster,
                                active = active,
                                connectionStatus = connectionStatus,
                                usage = usage,
                                turn = turn,
                                onClick = {
                                    if (active) onShowClusterInfo(cluster) else onSelectCluster(
                                        cluster.id
                                    )
                                },
                                onLongClick = { menuExpanded = true },
                            )
                            ClusterActionsMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                onEdit = { onRenameCluster(cluster) },
                                onDelete = { onDeleteCluster(cluster) },
                                onInfo = { onShowClusterInfo(cluster) },
                            )
                        }
                    }
                }
                Surface(
                    onClick = onManageClustersClick,
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = moving,
                ) {
                    TileContent(label = "Manage clusters", icon = AppIcons.Outlined.Tune)
                }
            }
        }
    }
}

/**
 * [order] with the active cluster first. A newly active one swaps with the previous one, so no
 * other cluster moves.
 */
internal fun tradePlaces(order: List<String>, ids: Set<String>, activeId: String?): List<String> {
    val current = order.filter { it in ids } + (ids - order.toSet())
    val index = current.indexOf(activeId)
    if (index <= 0) return current
    return current.toMutableList().apply {
        this[index] = this[0]
        this[0] = current[index]
    }
}

/**
 * Degrees for the active cluster's icon: one full turn in four springy steps, the first time the
 * page is [ready] after the app opens, and never again when coming back or switching clusters.
 */
@Composable
private fun rememberFirstLoadTurn(ready: Boolean): () -> Float {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val angle = remember { Animatable(0f) }
    var turned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready || turned) return@LaunchedEffect
        turned = true
        repeat(4) { step -> angle.animateTo(90f * (step + 1), spec) }
    }
    return { angle.value }
}

/** One cluster, as the hero while [active] and as a tile otherwise. */
@Composable
private fun SharedTransitionScope.ClusterCard(
    cluster: Cluster,
    active: Boolean,
    connectionStatus: ClusterConnectionStatus,
    usage: List<UsageStat>,
    turn: () -> Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else scheme.surfaceContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "cluster_container",
    )
    val corner by animateDpAsState(
        targetValue = if (active) 32.dp else 20.dp,
        animationSpec = motion.defaultEffectsSpec(),
        label = "cluster_corner",
    )
    val shape = RoundedCornerShape(corner)
    Surface(
        shape = shape,
        color = container,
        contentColor = if (active) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onClickLabel = if (active) "Show cluster information" else "Switch to this cluster",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
                onLongClickLabel = "Show cluster options",
                role = Role.Button,
            ),
    ) {
        AnimatedContent(
            targetState = active,
            transitionSpec = {
                fadeIn(motion.defaultEffectsSpec()) togetherWith
                        fadeOut(motion.fastEffectsSpec()) using null
            },
            label = "cluster_content",
        ) { isActive ->
            val spatial = motion.defaultSpatialSpec<Rect>()

            @Composable
            fun Modifier.travelling(part: String) = sharedBounds(
                sharedContentState = rememberSharedContentState("$part/${cluster.id}"),
                animatedVisibilityScope = this@AnimatedContent,
                boundsTransform = { _, _ -> spatial },
                renderInOverlayDuringTransition = false,
            )

            val contentModifier = Modifier
                .skipToLookaheadSize()
                .keepWidthOnExit(leaving = isActive != active)
            if (isActive) {
                HeroContent(
                    cluster = cluster,
                    connectionStatus = connectionStatus,
                    usage = usage,
                    turn = turn,
                    modifier = contentModifier,
                    iconModifier = Modifier.travelling("icon"),
                    nameModifier = Modifier.travelling("name"),
                )
            } else {
                TileContent(
                    label = cluster.name,
                    icon = AppIcons.Outlined.CloudQueue,
                    modifier = contentModifier,
                    iconModifier = Modifier.travelling("icon"),
                    labelModifier = Modifier.travelling("name"),
                )
            }
        }
    }
}

/** Keeps [leaving] content at the width it last had, so its text does not reflow as the card resizes. */
@Composable
private fun Modifier.keepWidthOnExit(leaving: Boolean): Modifier {
    val settled = remember { IntArray(1) }
    return layout { measurable, constraints ->
        if (!leaving || settled[0] == 0) settled[0] = constraints.maxWidth
        val placeable = measurable.measure(Constraints.fixedWidth(settled[0]))
        layout(
            constraints.constrainWidth(placeable.width),
            constraints.constrainHeight(placeable.height)
        ) {
            placeable.place(0, 0)
        }
    }
}

@Composable
private fun HeroContent(
    cluster: Cluster,
    connectionStatus: ClusterConnectionStatus,
    usage: List<UsageStat>,
    turn: () -> Float,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    nameModifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = iconModifier) {
                ClusterIcon(
                    colors = TileColors(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.onPrimary
                    ),
                    size = 64.dp,
                    turn = turn,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            ConnectionPill(connectionStatus)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = cluster.name,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = nameModifier,
        )
        SpoilerText(
            text = cluster.serverUrl,
            hiddenDescription = "Server address hidden",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
        AnimatedPresence(usage.ifEmpty { null }) { stats ->
            UsageRow(stats, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

/** Icon on top, label below. */
@Composable
private fun TileContent(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    labelModifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = iconModifier,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = labelModifier,
        )
    }
}

@Composable
private fun ConnectionPill(status: ClusterConnectionStatus) {
    Surface(
        shape = MaterialTheme.shapes.full,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            StatusDot(
                color = LocalStatusColors.current.forConnectionStatus(status),
                pulsing = status == ClusterConnectionStatus.CONNECTING,
            )
            Text(
                text = when (status) {
                    ClusterConnectionStatus.CONNECTED -> "Connected"
                    ClusterConnectionStatus.CONNECTING -> "Connecting"
                    ClusterConnectionStatus.DISCONNECTED -> "Disconnected"
                    ClusterConnectionStatus.OFFLINE -> "Offline"
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/** The stats side by side, wrapping onto more lines when the font is too large for one. */
@Composable
private fun UsageRow(stats: List<UsageStat>, modifier: Modifier = Modifier) {
    val minWidth = MinStatWidth * LocalDensity.current.fontScale
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        stats.forEach { stat ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = minWidth)
                    .semantics(mergeDescendants = true) {},
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                    Text(text = stat.label, style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = stat.percent,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The first child across the full width when [hasHero], and the rest below it as equal-width
 * tiles in as many columns as fit [minTileWidth]. One layout holds them all, so a card can go
 * from tile to hero without leaving it.
 */
@Composable
private fun HeroGrid(
    hasHero: Boolean,
    minTileWidth: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val columns =
            ((constraints.maxWidth + gapPx) / (minTileWidth.roundToPx() + gapPx)).coerceAtLeast(2)
        val tileWidth = (constraints.maxWidth - gapPx * (columns - 1)) / columns
        val heroes = if (hasHero) 1 else 0
        val rows = buildList {
            measurables.take(heroes).forEach {
                add(listOf(it.measure(Constraints.fixedWidth(constraints.maxWidth))))
            }
            measurables.drop(heroes).chunked(columns).forEach { row ->
                add(row.map { it.measure(Constraints.fixedWidth(tileWidth)) })
            }
        }
        val rowHeights = rows.map { row -> row.maxOf { it.height } }
        val height = rowHeights.sum() + gapPx * (rows.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            rows.forEachIndexed { rowIndex, row ->
                row.forEachIndexed { column, placeable ->
                    placeable.placeRelative(column * (tileWidth + gapPx), y)
                }
                y += rowHeights[rowIndex] + gapPx
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ClusterSelectorSectionPreview() {
    KubeNexusTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            ClusterSelectorSection(
                clusters = listOf(
                    Cluster(
                        id = "1",
                        name = "production-cluster",
                        serverUrl = "https://k8s.example.com:6443",
                        contextName = "prod",
                        userName = "admin",
                        namespace = "default",
                        isActive = true,
                    ),
                    Cluster(
                        id = "2",
                        name = "minikube",
                        serverUrl = "https://127.0.0.1:8443",
                        contextName = "minikube",
                        userName = "minikube",
                        namespace = "default",
                    ),
                ),
                activeClusterId = "1",
                connectionStatus = ClusterConnectionStatus.CONNECTED,
                usage = listOf(
                    UsageStat("CPU", 0.38f, "4.56 core", "12.00 core"),
                    UsageStat("Memory", 0.61f, "29.3 GiB", "48.0 GiB"),
                    UsageStat("Pods", 0.27f, "89", "330"),
                ),
                onSelectCluster = {},
                onManageClustersClick = {},
            )
        }
    }
}
