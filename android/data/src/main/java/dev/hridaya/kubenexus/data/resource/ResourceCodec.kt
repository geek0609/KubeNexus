package dev.hridaya.kubenexus.data.resource

import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.domain.model.resource.KubeObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind

/**
 * Translates one resource kind between the API server's JSON and its domain models.
 *
 * A codec is the only per-kind code the data layer needs: listing, watching,
 * describing, creating and deleting are done once by
 * [dev.hridaya.kubenexus.data.repository.ResourceRepositoryImpl]. Extend
 * [JsonResourceCodec] rather than implementing this directly.
 */
interface ResourceCodec<Summary : KubeObjectSummary, Details : Any> {

    val kind: ResourceKind<Summary, Details>

    /** Whether the describe view shows events, so they are only fetched when used. */
    val showsEvents: Boolean

    /** Decodes a Kubernetes list response into summaries. */
    fun decodeSummaries(listJson: String): List<Summary>

    /** Decodes a Kubernetes list response, keeping the version a watch resumes from. */
    fun decodeList(listJson: String): LiveList<Summary>

    /** Decodes one object, as carried by a watch event. */
    fun decodeObject(objectJson: String): LiveObject<Summary>

    /** Builds the describe view from one object's verbatim JSON and its events. */
    fun toDetails(objectJson: String, events: List<EventDto>): Details
}

/** One object as a list or a watch event reports it, with what is needed to keep it up to date. */
class LiveObject<S>(
    val namespace: String,
    val name: String,
    val resourceVersion: String,
    val summary: S,
) {
    /** Unique within one kind on one cluster. */
    val key: String get() = "$namespace/$name"
}

/** A decoded list and the [resourceVersion] to watch from for changes after it. */
class LiveList<S>(
    val resourceVersion: String,
    val objects: List<LiveObject<S>>,
)
