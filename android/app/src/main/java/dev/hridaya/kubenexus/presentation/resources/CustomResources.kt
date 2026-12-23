package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.resource.BUILT_IN_API_GROUPS
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** API groups the Kubernetes distribution itself serves; everything else is taken to be a custom resource. */
/**
 * The custom resources among [apiResources], shown through the generic list and detail screens.
 *
 * shortcut: custom resources are told apart by their API group, not by listing the cluster's
 * CustomResourceDefinitions, so a CRD in a `*.k8s.io` group that is not named above shows too;
 * upgrade if that matters.
 */
fun customResourcePresentations(apiResources: List<APIResource>): List<GenericPresentation> =
    apiResources
        .asSequence()
        .map { it.copy(group = it.group.ifBlank { it.groupVersion.substringBefore('/', "") }) }
        .filter { it.group !in BUILT_IN_API_GROUPS && '/' !in it.name }
        .filter { "list" in it.verbs && "get" in it.verbs }
        .map { it.copy(version = it.version.ifBlank { it.groupVersion.substringAfter('/') }) }
        .distinctBy { "${it.group}/${it.name}" }
        .sortedBy { it.kind.lowercase() }
        .map { resource ->
            val gateway =
                GATEWAY_KINDS[resource.kind].takeIf { resource.group == GATEWAY_API_GROUP }
            GenericPresentation(
                kind = ResourceKinds.generic(
                    ResourceType(
                        group = resource.group,
                        version = resource.version,
                        plural = resource.name,
                        kind = resource.kind,
                        namespaced = resource.namespaced,
                    ),
                ),
                title = gateway?.title ?: resource.kind,
                description = gateway?.description ?: resource.name,
                icon = gateway?.icon ?: AppIcons.Outlined.Extension,
                creatable = false,
            )
        }
        .toList()

/**
 * The custom resources of the active cluster. Screens look kinds up here by
 * [ResourceType.key] because, unlike [ResourceCatalog], they are only known once the cluster has
 * been asked.
 */
object CustomResourceCatalog {

    private val current = MutableStateFlow<List<GenericPresentation>>(emptyList())

    val presentations: StateFlow<List<GenericPresentation>> = current.asStateFlow()

    fun update(presentations: List<GenericPresentation>) {
        current.value = presentations
    }
}
