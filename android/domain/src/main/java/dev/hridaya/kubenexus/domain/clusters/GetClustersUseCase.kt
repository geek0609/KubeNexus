package dev.hridaya.kubenexus.domain.clusters

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetClustersUseCase @Inject constructor(private val repository: ClusterRepository) {
    operator fun invoke(): Flow<List<Cluster>> = repository.getClustersStream()
}
