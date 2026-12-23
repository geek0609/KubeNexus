package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.ResourceType

internal data class KnownKind(val title: String, val description: String, val icon: ImageVector)

/**
 * A project whose custom resources are listed with the built-in kinds, in the order of [kinds]
 * and in the [ResourceGroup] called [title].
 */
internal class KnownApi(
    val group: String,
    val title: String,
    /** Whether kinds of [group] missing from [kinds], such as newer ones, are the project's too. */
    val ownsGroup: Boolean,
    val kinds: Map<String, KnownKind>,
) {
    operator fun contains(type: ResourceType): Boolean =
        type.group == group && (ownsGroup || type.kind in kinds)

    fun orderOf(type: ResourceType): Int =
        kinds.keys.indexOf(type.kind).takeIf { it >= 0 } ?: kinds.size
}

private val KNOWN_APIS = listOf(GATEWAY_API, ARGO_CD)

internal val ResourceType.knownApi: KnownApi?
    get() = KNOWN_APIS.find { this in it }

/** The built-in groups, with the kinds among [discovered] that belong to a [KnownApi]. */
fun ResourceCatalog.groupsWith(discovered: List<ResourcePresentation<*>>): List<ResourceGroup> =
    KNOWN_APIS.fold(groups) { groups, api ->
        val known = discovered
            .filter { it.kind.type in api }
            .sortedBy { api.orderOf(it.kind.type) }
        when {
            known.isEmpty() -> groups
            groups.none { it.title == api.title } -> groups + ResourceGroup(api.title, known)
            else -> groups.map { group ->
                if (group.title == api.title) group.copy(resources = group.resources + known) else group
            }
        }
    }

fun ResourceCatalog.allWith(discovered: List<ResourcePresentation<*>>): List<ResourcePresentation<*>> =
    groupsWith(discovered).flatMap { it.resources }
