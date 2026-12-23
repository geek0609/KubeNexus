package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.model.ContainerRef
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.usecase.ListResourcesUseCase
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogSource

/** The logs of every container a Deployment runs, in one view. */
@HiltViewModel(assistedFactory = DeploymentLogsViewModel.Factory::class)
class DeploymentLogsViewModel @AssistedInject constructor(
    @Assisted("deploymentName") val deploymentName: String,
    @Assisted("namespace") val namespace: String,
    activeCluster: ActiveCluster,
    logReaders: LogReader.Factory,
    private val resourceRepository: ResourceRepository,
    private val listResources: ListResourcesUseCase,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("deploymentName") deploymentName: String,
            @Assisted("namespace") namespace: String,
        ): DeploymentLogsViewModel
    }

    val logs = logReaders.create(viewModelScope) { clusterId ->
        listPods(clusterId).map(::sourcesOf)
    }

    init {
        activeCluster.recheck()
        logs.open()
    }

    private suspend fun listPods(clusterId: String?): Result<List<Pod>> =
        resourceRepository
            .describe(clusterId, ResourceKinds.Deployments, namespace, deploymentName)
            .flatMap { details ->
                // An empty selector would list every pod in the namespace.
                if (details.selectorMatchLabels.isEmpty()) return Result.Success(emptyList())
                listResources(
                    clusterId = clusterId,
                    kind = ResourceKinds.Pods,
                    scope = NamespaceScope.Only(namespace),
                    matchLabels = details.selectorMatchLabels,
                )
            }

    private fun sourcesOf(pods: List<Pod>): List<LogSource> {
        val sources = pods.flatMap { pod ->
            val shortName = pod.name.substringAfterLast('-')
            if (pod.containerNames.size > 1) {
                pod.containerNames.map { LogSource(pod.container(it), "[$shortName/$it] ") }
            } else {
                listOf(LogSource(pod.container(pod.containerNames.firstOrNull()), "[$shortName] "))
            }
        }
        return sources.singleOrNull()?.let { listOf(it.copy(tag = "")) } ?: sources
    }

    private fun Pod.container(containerName: String?) =
        ContainerRef(this@DeploymentLogsViewModel.namespace, name, containerName)
}
