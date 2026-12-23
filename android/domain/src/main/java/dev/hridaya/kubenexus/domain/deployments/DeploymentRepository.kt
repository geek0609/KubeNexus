package dev.hridaya.kubenexus.domain.deployments

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceRepository

/**
 * Deployment rollout operations. Listing, describing, creating and deleting
 * Deployments go through [ResourceRepository].
 */
interface DeploymentRepository {

    /**
     * Scales the deployment's replica count.
     */
    suspend fun scaleDeployment(
        clusterId: String?,
        namespace: String,
        name: String,
        replicas: Int,
    ): Result<Unit>

    /**
     * Triggers a rolling restart of the deployment.
     */
    suspend fun restartDeployment(
        clusterId: String?,
        namespace: String,
        name: String,
    ): Result<Unit>
}
