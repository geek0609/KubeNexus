package dev.hridaya.kubenexus.domain.resources

/** Published into every namespace and mounted by every pod, so it would join them all together. */
private val SHARED_BY_EVERY_POD = setOf("kube-root-ca.crt", "openshift-service-ca.crt")

/** The kinds a group is named after, most telling first. */
private val MAIN_KINDS = listOf(
    ResourceKinds.Deployments,
    ResourceKinds.StatefulSets,
    ResourceKinds.DaemonSets,
    ResourceKinds.CronJobs,
    ResourceKinds.Jobs,
    ResourceKinds.ReplicaSets,
    ResourceKinds.Pods,
    ResourceKinds.Services,
    ResourceKinds.Ingresses,
).map { it.type }

data class ResourceNode(val type: ResourceType, val summary: KubeObjectSummary) {
    /** Unique among every kind on one cluster. */
    val id: String = "${type.key}/${summary.namespace}/${summary.name}"
}

/**
 * A connection between two [ResourceNode.id]s, pointing towards the pods: from an owner to what
 * it owns, from an Ingress to its Service, and from a Service or a ConfigMap to the pod.
 */
data class ResourceEdge(val from: String, val to: String)

/** Objects connected to each other, directly or through others; one alone has no [edges]. */
data class ConnectedGroup(
    /** The workload the group is named after. */
    val main: ResourceNode,
    val nodes: List<ResourceNode>,
    val edges: List<ResourceEdge>,
)

/**
 * Connects [objects] and splits them into groups, the largest first. A reference to an object
 * that is not among them, because it is gone or may not be listed, is left out.
 */
fun groupConnected(objects: Map<ResourceType, List<KubeObjectSummary>>): List<ConnectedGroup> {
    val nodes = objects.flatMap { (type, summaries) -> summaries.map { ResourceNode(type, it) } }
        .associateBy { it.id }
    val edges = edgesBetween(nodes)
    val neighbours = HashMap<String, MutableList<String>>()
    edges.forEach { (from, to) ->
        neighbours.getOrPut(from) { mutableListOf() } += to
        neighbours.getOrPut(to) { mutableListOf() } += from
    }

    val groupOf = HashMap<String, Int>()
    var groups = 0
    nodes.keys.forEach { start ->
        if (start in groupOf) return@forEach
        val group = groups++
        val pending = ArrayDeque(listOf(start))
        while (pending.isNotEmpty()) {
            val id = pending.removeLast()
            if (groupOf.putIfAbsent(id, group) == null) pending += neighbours[id].orEmpty()
        }
    }

    val edgesByGroup = edges.groupBy { groupOf.getValue(it.from) }
    return nodes.values.groupBy { groupOf.getValue(it.id) }
        .map { (group, members) ->
            ConnectedGroup(
                main = members.minWith(compareBy({ it.mainRank }, { it.summary.name }, { it.id })),
                nodes = members,
                edges = edgesByGroup[group].orEmpty(),
            )
        }
        .sortedWith(
            compareBy(
                { -it.nodes.size },
                { it.main.mainRank },
                { it.main.summary.name },
                { it.main.id },
            ),
        )
}

private val ResourceNode.mainRank: Int
    get() = MAIN_KINDS.indexOf(type).let { if (it < 0) MAIN_KINDS.size else it }

private fun edgesBetween(nodes: Map<String, ResourceNode>): List<ResourceEdge> {
    val byUid = nodes.values.filter { it.summary.links.uid != null }
        .associateBy { it.summary.links.uid }
    val pods = nodes.values.filter { it.type == ResourceKinds.Pods.type }

    fun ResourceNode.named(type: ResourceType, name: String): ResourceNode? =
        nodes["${type.key}/${summary.namespace}/$name"]

    return nodes.values.flatMap { node ->
        val links = node.summary.links
        val owners = links.ownerUids.mapNotNull { byUid[it] }
        val used = links.uses.filterNot { it.name in SHARED_BY_EVERY_POD }
            .mapNotNull { node.named(it.type, it.name) }
        val backends = links.backends.mapNotNull { node.named(ResourceKinds.Services.type, it) }
        val selected = if (links.selector.isEmpty()) emptyList() else pods.filter { pod ->
            pod.summary.namespace == node.summary.namespace &&
                    pod.summary.links.labels.entries.containsAll(links.selector.entries)
        }
        (owners + used).map { ResourceEdge(it.id, node.id) } +
                (backends + selected).map { ResourceEdge(node.id, it.id) }
    }.filter { it.from != it.to }.distinct()
}
