package dev.hridaya.kubenexus.data.repository

import android.util.Log
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.WatchHandle
import dev.hridaya.kubenexus.data.nativebridge.WatchListener
import dev.hridaya.kubenexus.data.resource.LiveList
import dev.hridaya.kubenexus.data.resource.ManifestEditing
import dev.hridaya.kubenexus.data.resource.ManifestParser
import dev.hridaya.kubenexus.data.resource.ResourceCodec
import dev.hridaya.kubenexus.data.resource.ResourceCodecRegistry
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventListDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.model.resource.EditableManifest
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.KubeObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import javax.inject.Inject

/**
 * The single [ResourceRepository] implementation for every kind.
 *
 * Per-kind knowledge lives in the [ResourceCodec]s held by [codecs]; this class
 * only moves JSON between the bridge and those codecs. Nothing about a resource
 * is stored: [observe] lists and then watches the cluster, see [LiveListFollower].
 */
class ResourceRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val codecs: ResourceCodecRegistry,
    private val dispatcherProvider: DispatcherProvider,
) : ResourceRepository {

    /** Lists handed to [observe]rs by [sync], so a manual refresh also refreshes what is on screen. */
    private val synced = MutableSharedFlow<SyncedList>(extraBufferCapacity = SYNCED_BUFFER)
    private val lastSynced = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** Why the live list of each observed [ListKey] is interrupted; a key is absent while it is flowing. */
    private val liveIssues = MutableStateFlow<Map<ListKey, String>>(emptyMap())

    override fun <S : KubeObjectSummary> observe(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
    ): Flow<List<S>> {
        if (clusterId == null) return flowOf(emptyList())
        val namespace = scope.namespaceFor(kind.type)
        val key = ListKey(clusterId, kind.type, namespace.orEmpty())
        return channelFlow {
            LiveListFollower(
                codec = codecs.codecFor(kind),
                list = { listLive(clusterId, kind, namespace) },
                startWatch = { resourceVersion, listener ->
                    watch(clusterId, kind.type, namespace, resourceVersion, listener)
                },
                adopted = synced.filter { it.key == key }.map {
                    @Suppress("UNCHECKED_CAST")
                    it.list as LiveList<S>
                },
                onListed = { stampSynced(clusterId, kind.type) },
                onIssue = { issue ->
                    liveIssues.update { if (issue == null) it - key else it + (key to issue) }
                },
            ).run { send(it) }
        }
            .onCompletion { liveIssues.update { it - key } }
            .distinctUntilChanged()
            .flowOn(dispatcherProvider.io)
    }

    override fun observeLiveIssue(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Flow<String?> {
        if (clusterId == null) return flowOf(null)
        val key = ListKey(clusterId, kind.type, scope.namespaceFor(kind.type).orEmpty())
        return liveIssues.map { it[key] }.distinctUntilChanged()
    }

    override suspend fun sync(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Result<Unit> {
        val namespace = scope.namespaceFor(kind.type)
        return listLive(clusterId, kind, namespace)
            .onSuccess { list ->
                stampSynced(clusterId.orEmpty(), kind.type)
                synced.tryEmit(SyncedList(ListKey(clusterId.orEmpty(), kind.type, namespace.orEmpty()), list))
            }
            .map { }
    }

    override fun observeLastSynced(clusterId: String?, kind: ResourceKind<*, *>): Flow<Long?> {
        if (clusterId == null) return flowOf(null)
        val key = syncKey(clusterId, kind.type)
        return lastSynced.map { it[key] }.distinctUntilChanged()
    }

    private suspend fun <S : KubeObjectSummary> listLive(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        namespace: String?,
    ): Result<LiveList<S>> =
        clusterCalls.run(clusterId, "Failed to sync ${kind.type.plural}") { cluster ->
            nativeBridge.listResources(cluster.kubeconfig, kind.type, namespace.orEmpty())
                .map { listJson -> codecs.codecFor(kind).decodeList(listJson) }
        }

    private suspend fun watch(
        clusterId: String,
        type: ResourceType,
        namespace: String?,
        resourceVersion: String,
        listener: WatchListener,
    ): Result<WatchHandle> =
        clusterCalls.run(clusterId, "Failed to watch ${type.plural}") { cluster ->
            nativeBridge.watchResources(
                cluster.kubeconfig,
                type,
                namespace.orEmpty(),
                resourceVersion,
                listener
            )
        }

    private fun stampSynced(clusterId: String, type: ResourceType) {
        val now = System.currentTimeMillis()
        lastSynced.update { it + (syncKey(clusterId, type) to now) }
    }

    override suspend fun <S : KubeObjectSummary> list(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
        labelSelector: String,
    ): Result<List<S>> =
        clusterCalls.run(clusterId, "Failed to list ${kind.type.plural}") { cluster ->
            val namespace = scope.namespaceFor(kind.type).orEmpty()
            nativeBridge.listResources(cluster.kubeconfig, kind.type, namespace, labelSelector)
                .map { listJson -> codecs.codecFor(kind).decodeSummaries(listJson) }
        }

    override suspend fun <D : Any> describe(
        clusterId: String?,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
    ): Result<D> =
        clusterCalls.run(clusterId, "Failed to describe ${kind.type.kind} '$name'") { cluster ->
            val codec = codecs.codecFor(kind)
            nativeBridge.getResource(cluster.kubeconfig, kind.type, namespace, name)
                .map { objectJson ->
                    val events = if (codec.showsEvents) {
                        eventsFor(cluster.kubeconfig, kind.type, namespace, name)
                    } else {
                        emptyList()
                    }
                    codec.toDetails(objectJson, events)
                }
        }

    override suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to delete ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.deleteResource(cluster.kubeconfig, kind.type, namespace, name)
        }

    override suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to update ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.patchResource(cluster.kubeconfig, kind.type, namespace, name, mergePatch)
                .map { }
        }

    override suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest> {
        if ((kind as? GenericKind)?.sensitive == true) {
            return Result.Error(AppError.Validation("${kind.type.kind} values can only be edited as entries"))
        }
        return clusterCalls.run(clusterId, "Failed to read ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.getResource(cluster.kubeconfig, kind.type, namespace, name)
                .flatMap { ManifestEditing.editable(it) }
        }
    }

    override suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        original: EditableManifest,
        editedText: String,
    ): Result<Unit> = when (val patch = ManifestEditing.patch(original, editedText)) {
        is Result.Error -> patch
        is Result.Success -> patch.data?.let { patch(clusterId, kind, namespace, name, it) }
            ?: Result.Success(Unit)
    }

    override suspend fun create(clusterId: String?, manifest: String): Result<Unit> =
        ManifestParser.parse(manifest).flatMap { documents ->
            val types = documents.map { document ->
                codecs.typeOf(document.apiVersion, document.kind)
                    ?: return@flatMap Result.Error(
                        AppError.Validation("Creating '${document.kind}' (${document.apiVersion}) is not supported"),
                    )
            }
            clusterCalls.run(clusterId, "Failed to create resources") { cluster ->
                for ((index, pair) in documents.zip(types).withIndex()) {
                    val (document, type) = pair
                    val created =
                        nativeBridge.createResource(cluster.kubeconfig, type, document.text)
                    if (created is Result.Error && index > 0) {
                        return@run Result.Error(
                            AppError.Unknown(
                                "Created ${documents.take(index).joinToString { it.label }}, " +
                                        "but ${document.label} failed: ${created.error.message}",
                            ),
                        )
                    }
                    if (created is Result.Error) return@run created
                }
                Result.Success(Unit)
            }
        }

    /**
     * Events are a separate, field-selected list. Failing to load them must not
     * lose the object itself, which is the primary payload.
     */
    private fun eventsFor(
        kubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String
    ): List<EventDto> =
        when (val events = nativeBridge.listEvents(kubeconfig, namespace, type.kind, name)) {
            is Result.Success -> try {
                K8sJson.decodeFromString(EventListDto.serializer(), events.data).items
            } catch (e: SerializationException) {
                Log.w(
                    TAG,
                    "Unreadable events for ${type.kind} '$name': ${LogSanitizer.sanitize(e.message)}"
                )
                emptyList()
            }

            is Result.Error -> {
                Log.w(
                    TAG,
                    "Failed to load events for ${type.kind} '$name': ${LogSanitizer.sanitize(events.error.message)}"
                )
                emptyList()
            }
        }

    /** The namespace to list, or null for every namespace (always so for cluster-scoped types). */
    private fun NamespaceScope.namespaceFor(type: ResourceType): String? = when {
        !type.namespaced -> null
        this is NamespaceScope.Only -> namespace
        else -> null
    }

    private fun syncKey(clusterId: String, type: ResourceType): String = "${clusterId}_${type.key}"

    private data class ListKey(val clusterId: String, val type: ResourceType, val namespace: String)

    private class SyncedList(val key: ListKey, val list: LiveList<*>)

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/ResourceRepositoryImpl"
        const val SYNCED_BUFFER = 16
    }
}
