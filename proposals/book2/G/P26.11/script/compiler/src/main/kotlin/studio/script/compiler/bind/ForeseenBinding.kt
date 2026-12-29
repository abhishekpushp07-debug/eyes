package studio.script.compiler.bind

import studio.script.model.ir.ForeseenIssue

/** Edges include all branch and retry paths. A skipped delivery must bypass its event node. */
internal class DeliveryOrder private constructor(
    private val entry: Int,
    private val edges: List<List<Int>>,
) {
    companion object {
        fun build(entry: Int, successors: List<List<Int>>): DeliveryOrder? {
            val edges = successors.map { it.toList() }
            if (entry !in edges.indices || edges.any { row -> row.any { it !in edges.indices } }) return null
            return DeliveryOrder(entry, edges)
        }
    }

    private val reached = walk(emptySet())

    fun reachable(pc: Int): Boolean = reached.getOrNull(pc) == true

    fun alwaysBefore(first: Int, later: Int): Boolean =
        first != later && reachable(first) && reachable(later) && !walk(setOf(first))[later]

    /** At least one grant must precede the first visit, even when separate branches grant it. */
    fun grantedBefore(grants: Set<Int>, later: Int): Boolean {
        if (!reachable(later) || grants.any { it !in edges.indices }) return false
        return !walk(grants - later)[later]
    }

    private fun walk(skip: Set<Int>): BooleanArray {
        val seen = BooleanArray(edges.size)
        val todo = ArrayDeque<Int>()
        if (entry !in skip) todo.addLast(entry)
        while (todo.isNotEmpty()) {
            val pc = todo.removeLast()
            if (seen[pc]) continue
            seen[pc] = true
            for (next in edges[pc]) if (next !in skip && !seen[next]) todo.addLast(next)
        }
        return seen
    }
}

/** Pass mandatory commit sites from the same lowering as the graph, in pack option order. */
internal object ForeseenBinding {
    data class Option(val id: String, val label: String, val wrong: Boolean = false)
    data class Site(val anchor: String, val pc: Int, val interaction: Int, val options: List<Option>)
    data class Request(val earlier: String, val labelStart: String, val later: String, val impliedOptionId: String)
    sealed interface Result
    class Bound(val issue: ForeseenIssue) : Result
    data class Invalid(val code: String) : Result

    fun bind(
        hash: String,
        order: DeliveryOrder,
        sites: List<Site>,
        requests: List<Request>,
        publication: String? = null,
    ): Result {
        if (publication != null && (publication.isBlank() || publication.length > 256 || hash.length > 256)) {
            return Invalid("BIND_FORESEEN_PUBLICATION")
        }
        val byName = sites.associate { it.anchor to it.copy(options = it.options.toList()) }
        if (hash.isBlank() || byName.size != sites.size ||
            sites.distinctBy { it.pc }.size != sites.size || sites.distinctBy { it.interaction }.size != sites.size ||
            byName.values.any { site ->
                site.anchor.isBlank() || site.interaction < 0 || site.options.isEmpty() ||
                    site.options.any { it.id.isBlank() } || site.options.distinctBy { it.id }.size != site.options.size
            }
        ) return Invalid("BIND_FORESEEN_MAP")

        val links = mutableListOf<ForeseenIssue.Link>()
        val used = mutableSetOf<Int>()
        for (rule in requests) {
            val first = byName[rule.earlier]
            val second = byName[rule.later]
            if (first == null || second == null || !order.alwaysBefore(first.pc, second.pc)) {
                return Invalid("BIND_FORESEEN_ORDER")
            }
            val cause = first.options.indices.singleOrNull { first.options[it].label.startsWith(rule.labelStart) }
            val implied = second.options.indexOfFirst { it.id == rule.impliedOptionId }
            if (rule.labelStart.isBlank() || cause == null || implied < 0) return Invalid("BIND_FORESEEN_OPTION")
            if (second.options[implied].wrong) return Invalid("BIND_FORESEEN_WRONG")
            if (!used.add(second.interaction)) return Invalid("BIND_FORESEEN_DUPLICATE")
            links.add(ForeseenIssue.Link(
                ForeseenIssue.Pick(first.interaction, cause),
                ForeseenIssue.Pick(second.interaction, implied),
            ))
        }
        return Bound(ForeseenIssue(hash, links, publication))
    }
}
