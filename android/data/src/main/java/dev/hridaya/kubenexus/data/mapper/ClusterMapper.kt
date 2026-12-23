package dev.hridaya.kubenexus.data.mapper

import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.kubeconfig.KubeconfigParser
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterStatus

fun ClusterEntity.toDomain(encryptor: KubeconfigEncryptor): Cluster {
    val clusterStatus =
        ClusterStatus.entries.find { it.name == status } ?: ClusterStatus.DISCONNECTED

    val kubeconfig = encryptor.decryptOrEmpty(rawKubeconfig)

    return Cluster(
        id = id,
        name = name,
        serverUrl = serverUrl,
        credentialsUnavailable = rawKubeconfig.isNotBlank() && kubeconfig.isBlank(),
        skipsTlsVerify = skipsTlsVerify(kubeconfig),
        contextName = contextName,
        userName = userName,
        namespace = namespace,
        isActive = isActive,
        createdAt = createdAt,
        lastConnectedAt = lastConnectedAt,
        status = clusterStatus,
    )
}

/** Looks for the setting before parsing, as this runs for every cluster on every database change. */
private fun skipsTlsVerify(kubeconfig: String): Boolean =
    "insecure-skip-tls-verify" in kubeconfig &&
            runCatching { KubeconfigParser.parse(kubeconfig).insecureSkipTlsVerify }
                .getOrDefault(false)

/** The kubeconfig is not part of the domain model, so it is passed in to be stored encrypted. */
fun Cluster.toEntity(
    rawKubeconfig: String,
    encryptor: KubeconfigEncryptor
): ClusterEntity {
    return ClusterEntity(
        id = id,
        name = name,
        serverUrl = serverUrl,
        rawKubeconfig = encryptor.encrypt(rawKubeconfig),
        contextName = contextName,
        userName = userName,
        namespace = namespace,
        isActive = isActive,
        createdAt = createdAt,
        lastConnectedAt = lastConnectedAt,
        status = status.name,
    )
}
