package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoApplicationDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

internal object ArgoApplicationCodec :
    JsonResourceCodec<ArgoApplicationDto, ArgoApplicationSummary, ArgoApplicationDetails>(
        ResourceKinds.ArgoApplications,
        ArgoApplicationDto.serializer(),
    ) {

    private val genericCodec =
        GenericResourceCodec(ResourceKinds.generic(ResourceKinds.ArgoApplications.type))

    override val showsEvents: Boolean = false

    override fun toSummary(dto: ArgoApplicationDto): ArgoApplicationSummary =
        dto.toArgoApplicationSummary()

    override fun toDetails(objectJson: String, events: List<EventDto>): ArgoApplicationDetails =
        K8sJson.decodeFromString(ArgoApplicationDto.serializer(), objectJson)
            .toArgoApplicationDetails(genericCodec.toDetails(objectJson, events))
}
