package dev.hridaya.kubenexus.data.repository

import android.database.sqlite.SQLiteException
import android.util.Log
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.mapper.toDomain
import dev.hridaya.kubenexus.data.mapper.toEntity
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.NativeBridgeJsonParser
import dev.hridaya.kubenexus.data.source.local.dao.APIResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.ClusterDao
import dev.hridaya.kubenexus.data.source.local.dao.ExplainedResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.OpenApiSchemaDao
import dev.hridaya.kubenexus.data.source.local.entity.OpenApiSchemaEntity
import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.ResourceExplain
import dev.hridaya.kubenexus.domain.repository.ExploreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject

class ExploreRepositoryImpl @Inject constructor(
    private val clusterDao: ClusterDao,
    private val apiResourceDao: APIResourceDao,
    private val explainedResourceDao: ExplainedResourceDao,
    private val openApiSchemaDao: OpenApiSchemaDao,
    private val nativeBridge: KubeNexusNativeBridge,
    private val jsonParser: NativeBridgeJsonParser,
    private val encryptor: KubeconfigEncryptor,
    private val dispatcherProvider: DispatcherProvider,
) : ExploreRepository {

    /** Last schema download per cluster, so a CRD without a published definition does not refetch it. */
    private val schemaFetchedAt = ConcurrentHashMap<String, Long>()

    /** A schema too large to store, kept for the current session: (clusterId, json). */
    @Volatile
    private var oversizedSchema: Pair<String, String>? = null

    companion object {
        private const val SCHEMA_REFETCH_INTERVAL_MS = 10 * 60 * 1000L

        /** Leaves headroom under Android's 2 MB CursorWindow for the rest of the row. */
        private const val MAX_STORED_SCHEMA_BYTES = 1_800_000

        private const val TAG = "$APP_LOG_TAG_PREFIX/ExploreRepositoryImpl"
        private const val NO_CLUSTER_MESSAGE = "No active cluster"
    }

    override fun getAPIResourcesStream(clusterId: String?): Flow<List<APIResource>> {
        if (clusterId == null) return flowOf(emptyList())
        return apiResourceDao.getAPIResourcesStream(clusterId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getLastRefreshedStream(clusterId: String?): Flow<Long?> {
        if (clusterId == null) return flowOf(null)
        val key = "${clusterId}_api_resources"
        return apiResourceDao.getSyncMetadataStream(key)
    }

    override suspend fun fetchAPIResources(clusterId: String?): Result<List<APIResource>> =
        withContext(dispatcherProvider.io) {
            if (clusterId == null) return@withContext Result.Error(
                AppError.Network(
                    NO_CLUSTER_MESSAGE
                )
            )
            val cluster = clusterDao.getClusterById(clusterId)
            val decryptedKubeconfig =
                cluster?.let { encryptor.decryptOrEmpty(it.rawKubeconfig) } ?: ""

            try {
                val nativeResult = nativeBridge.listAPIResources(decryptedKubeconfig)
                if (nativeResult.isSuccess) {
                    val resources = nativeResult.getOrNull() ?: emptyList()
                    val entities = resources.map { it.toEntity(clusterId) }
                    apiResourceDao.syncAPIResources(
                        clusterId = clusterId,
                        resources = entities,
                        timestamp = System.currentTimeMillis(),
                    )

                    val activeIdentifiers = resources.flatMap {
                        listOf(
                            it.name.lowercase(),
                            it.kind.lowercase(),
                            it.singularName.lowercase()
                        )
                    }.filter { it.isNotBlank() }.distinct()

                    if (activeIdentifiers.isEmpty()) {
                        explainedResourceDao.deleteExplainedResourcesForCluster(clusterId)
                    } else {
                        explainedResourceDao.deleteOrphanedExplainedResources(
                            clusterId,
                            activeIdentifiers
                        )
                    }

                    Result.Success(resources)
                } else {
                    val error = nativeResult.exceptionOrNull()
                    val sanitizedMsg = LogSanitizer.sanitize(error?.message)
                    Result.Error(AppError.Network(sanitizedMsg.ifEmpty { "Failed to discover API resources" }))
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                val sanitizedMsg = LogSanitizer.sanitize(t.message)
                Log.e(
                    TAG,
                    LogSanitizer.withStackTrace("Failed to fetch API resources: $sanitizedMsg", t)
                )
                Result.Error(AppError.Network(sanitizedMsg.ifEmpty { "Failed to discover API resources" }))
            }
        }

    override fun getExplainedResourceStream(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
    ): Flow<ResourceExplain?> {
        if (clusterId == null) return flowOf(null)
        val normalizedResourceOrKind = resourceOrKind.trim().lowercase()
        return explainedResourceDao.getExplainedResourceStream(
            clusterId = clusterId,
            resourceOrKind = normalizedResourceOrKind,
            groupVersion = groupVersion,
        ).map { entity -> entity?.toDomain() }
    }

    override suspend fun getCachedExplainedResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
    ): ResourceExplain? = withContext(dispatcherProvider.io) {
        if (clusterId == null) return@withContext null
        val normalizedResourceOrKind = resourceOrKind.trim().lowercase()
        explainedResourceDao.getExplainedResource(
            clusterId = clusterId,
            resourceOrKind = normalizedResourceOrKind,
            groupVersion = groupVersion,
        )?.toDomain()
    }

    override suspend fun explainResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean,
    ): Result<ResourceExplain> = withContext(dispatcherProvider.io) {
        if (clusterId == null) return@withContext Result.Error(AppError.Network(NO_CLUSTER_MESSAGE))
        // The schema is a multi-megabyte document from the cluster; a malformed one, or one
        // too large to parse on this device, must end in an error, not a crash.
        try {
            explainResourceUnchecked(clusterId, resourceOrKind, groupVersion, forceRefresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, LogSanitizer.withStackTrace("Explaining $resourceOrKind failed", e))
            Result.Error(
                AppError.Unknown(
                    "Couldn't read the API documentation for $resourceOrKind.",
                    e
                )
            )
        } catch (e: OutOfMemoryError) {
            Result.Error(AppError.Unknown("The cluster's API documentation is too large to load on this device."))
        }
    }

    private suspend fun explainResourceUnchecked(
        clusterId: String,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean,
    ): Result<ResourceExplain> {
        val normalizedResourceOrKind = resourceOrKind.trim().lowercase()

        // kubectl-style resolution: discovery maps the name, singular name or
        // kind to an exact GVK, which handles irregular plurals ("policies" ->
        // Policy) and every custom resource installed on this cluster.
        // The same name can exist in several groups ("events", "pods"), so the
        // requested groupVersion wins over list order.
        val matches = apiResourceDao.getAPIResourcesList(clusterId)
            .filter {
                it.name.lowercase() == normalizedResourceOrKind ||
                        it.kind.lowercase() == normalizedResourceOrKind ||
                        it.singularName.lowercase() == normalizedResourceOrKind
            }
        val resolvedGVK = matches.firstOrNull { it.groupVersion == groupVersion }
            ?: matches.firstOrNull()

        fun locate(schemaJson: String?): ResourceExplain? {
            // Parsed once: the GVK lookup and the name-based fallback below would
            // otherwise each re-parse a multi-megabyte document.
            val definitions = schemaJson?.let { jsonParser.parseDefinitions(it) } ?: return null
            return resolvedGVK?.let {
                jsonParser.findDefinitionByGVK(definitions, it.group, it.version, it.kind)
            } ?: jsonParser.findDefinition(definitions, resourceOrKind, groupVersion)
        }

        var hadStoredSchema = false
        var schemaJson: String? = null
        if (!forceRefresh) {
            schemaJson = storedSchema(clusterId)
            hadStoredSchema = schemaJson != null
        }
        var explain = locate(schemaJson)
        val fetchedRecently = hadStoredSchema &&
                schemaFetchedAt[clusterId]?.let { System.currentTimeMillis() - it < SCHEMA_REFETCH_INTERVAL_MS } == true

        if (explain == null && !fetchedRecently) {
            when (val fetched = fetchFreshSchema(clusterId)) {
                is Result.Success -> {
                    schemaJson = fetched.data
                    explain = locate(schemaJson)
                }

                is Result.Error -> {
                    val sanitizedMsg = LogSanitizer.sanitize(fetched.error.message)
                    return Result.Error(
                        AppError.Network(sanitizedMsg.ifEmpty { "Failed to fetch schema for $resourceOrKind" })
                    )
                }
            }
        }

        if (explain == null) {
            return Result.Error(
                AppError.Unknown("This cluster publishes no documentation for $resourceOrKind."),
            )
        }

        explainedResourceDao.insertExplainedResource(
            explain.toEntity(clusterId, normalizedResourceOrKind),
        )
        return Result.Success(explain)
    }

    private suspend fun fetchFreshSchema(
        clusterId: String,
    ): Result<String> = withContext(dispatcherProvider.io) {
        val decryptedKubeconfig =
            clusterDao.getClusterById(clusterId)?.let { encryptor.decryptOrEmpty(it.rawKubeconfig) }
                ?: ""

        when (val nativeResult = nativeBridge.openAPISchemaJSON(decryptedKubeconfig)) {
            is Result.Success -> {
                schemaFetchedAt[clusterId] = System.currentTimeMillis()
                val compressed = gzip(nativeResult.data)
                if (compressed.size <= MAX_STORED_SCHEMA_BYTES) {
                    openApiSchemaDao.upsert(
                        OpenApiSchemaEntity(
                            clusterId = clusterId,
                            schemaGzip = compressed,
                            fetchedAt = System.currentTimeMillis(),
                        )
                    )
                } else {
                    // Too big for a CursorWindow even compressed (CRD-heavy clusters): a stored
                    // row could be written but never read back. Keep it for this session only.
                    openApiSchemaDao.deleteForCluster(clusterId)
                    oversizedSchema = clusterId to nativeResult.data
                }
                Result.Success(nativeResult.data)
            }

            is Result.Error -> {
                val sanitizedMsg = LogSanitizer.sanitize(nativeResult.error.message)
                Result.Error(AppError.Network(sanitizedMsg.ifEmpty { "Failed to fetch OpenAPI schema" }))
            }
        }
    }

    /**
     * The cached schema for [clusterId], or null. A row that cannot be read back (larger than
     * the 2 MB CursorWindow, or corrupt) is deleted, so the schema is fetched again instead of
     * failing on every explain.
     */
    private suspend fun storedSchema(clusterId: String): String? {
        oversizedSchema?.let { (id, json) -> if (id == clusterId) return json }
        return try {
            openApiSchemaDao.getForCluster(clusterId)?.let { gunzip(it.schemaGzip) }
        } catch (e: SQLiteException) {
            Log.w(
                TAG,
                "Dropping an unreadable cached OpenAPI schema: ${LogSanitizer.sanitize(e.message)}"
            )
            openApiSchemaDao.deleteForCluster(clusterId)
            null
        } catch (e: IOException) {
            openApiSchemaDao.deleteForCluster(clusterId)
            null
        }
    }

    private fun gzip(text: String): ByteArray = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }.toByteArray()

    private fun gunzip(bytes: ByteArray): String =
        GZIPInputStream(bytes.inputStream()).use { it.readBytes().toString(Charsets.UTF_8) }
}
