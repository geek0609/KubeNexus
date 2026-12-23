package dev.hridaya.kubenexus.domain.create

/**
 * What the user typed into the guided form for one kind of object. Numbers are kept as text, so
 * nothing they typed is lost while it is not valid yet.
 */
sealed interface CreateDraft {
    /** The kind as Kubernetes spells it, such as "Pod". */
    val kind: String
    val name: String
    val namespace: String

    fun inNamespace(namespace: String): CreateDraft

    /**
     * One message per invalid field, by the field's name. With [requireAll] false, fields that
     * are still empty are not reported.
     */
    fun validate(requireAll: Boolean = true): Map<String, String>

    /** The YAML to review and apply. Only for a draft without errors. */
    fun manifest(): String
}

/** Names the object and gives it the `app` label that a Service selects Pods by. */
internal fun CreateDraft.metadata(): Map<String, Any> = mapOf(
    "name" to name,
    "namespace" to namespace,
    "labels" to mapOf("app" to name),
)

/** A Pod's `spec` with one container, which only gets a `ports` block when it has a [port]. */
internal fun podSpec(name: String, image: String, port: String): Map<String, Any> = mapOf(
    "containers" to listOf(
        buildMap {
            put("name", name)
            put("image", image)
            if (port.isNotBlank()) put("ports", listOf(mapOf("containerPort" to number(port))))
        },
    ),
)

internal fun number(text: String): Int = text.trim().toInt()
