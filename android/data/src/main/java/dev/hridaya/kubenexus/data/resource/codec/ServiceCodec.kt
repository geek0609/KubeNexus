package dev.hridaya.kubenexus.data.resource.codec

import dev.hridaya.kubenexus.data.mapper.toServiceDetails
import dev.hridaya.kubenexus.data.mapper.toServiceSummary
import dev.hridaya.kubenexus.data.resource.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.ServiceDto
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServiceSummary

object ServiceCodec : JsonResourceCodec<ServiceDto, ServiceSummary, ServiceDetails>(
    ResourceKinds.Services,
    ServiceDto.serializer(),
) {

    override val showsEvents: Boolean = false

    override fun toSummary(dto: ServiceDto): ServiceSummary = dto.toServiceSummary()

    override fun toDetails(objectJson: String, events: List<EventDto>): ServiceDetails =
        K8sJson.decodeFromString(ServiceDto.serializer(), objectJson).toServiceDetails()
}
