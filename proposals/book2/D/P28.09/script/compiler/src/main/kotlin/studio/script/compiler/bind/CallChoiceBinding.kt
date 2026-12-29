package studio.script.compiler.bind

import studio.script.compiler.resolve.CallResolver.Context
import studio.script.compiler.resolve.CallResolver.End
import studio.script.compiler.resolve.CallResolver.Step

/** Option order and effective say text come from the resolved script. */
internal object CallChoiceBinding {
    /** A null step represents only a transparent jump or branch. */
    data class Node(val step: Step?, val successors: List<Int> = emptyList())
    data class Option(
        val label: String,
        val roles: List<String>,
        val say: String? = null,
        val target: Int? = null,
        val onTimeout: Boolean = false,
    )

    sealed interface Result
    data object Unbound : Result
    data class Invalid(val code: String, val option: Int? = null) : Result

    /** Presentation metadata only. Indices refer to the original choice, including the timeout target. */
    data class Ring(
        val from: String,
        val deadlineSec: Int?,
        val answer: Int?,
        val decline: Int?,
        val message: Int?,
        val onTimeout: Int?,
    ) : Result {
        val presentation: String get() = "call.incoming"
        val durationMs: Long? get() = deadlineSec?.times(1000L)
    }

    fun bind(
        present: String?,
        from: String?,
        options: List<Option>,
        deadlineSec: Int? = null,
        graph: List<Node> = emptyList(),
    ): Result {
        if (present != "call") return Unbound
        if (from.isNullOrBlank()) return Invalid("BIND_CALL_FROM")
        if (options.isEmpty()) return Invalid("BIND_CALL_ROLE")
        // The waiting profile supports two through six whole three-second cycles.
        if (deadlineSec != null && (deadlineSec !in 6..18 || deadlineSec % 3 != 0)) return Invalid("BIND_CALL_TIME")
        val indices = mutableMapOf<String, Int>()
        for ((index, option) in options.withIndex()) {
            val role = option.roles.singleOrNull() ?: return Invalid("BIND_CALL_ROLE", index)
            if (indices.put(role, index) != null) return Invalid("BIND_CALL_ROLE_TWICE", index)
            when (role) {
                "message" -> if (option.label.isBlank() || option.say != option.label) {
                    return Invalid("BIND_CALL_ROLE_MESSAGE", index)
                }
                "answer" -> if (!answers(graph, option.target, from)) {
                    return Invalid("BIND_CALL_ROLE_ANSWER", index)
                }
                "ringout" -> if (deadlineSec == null) return Invalid("BIND_CALL_TIME", index)
                "decline" -> Unit
                else -> return Invalid("BIND_CALL_ROLE", index)
            }
            if (option.onTimeout && role != "ringout") return Invalid("BIND_CALL_TIMEOUT", index)
        }
        if (deadlineSec != null && "ringout" !in indices) return Invalid("BIND_CALL_TIMEOUT")
        return Ring(from, deadlineSec, indices["answer"], indices["decline"], indices["message"], indices["ringout"])
    }

    /** Accept only if every first visible step matches. A cycle admits a path with no answer. */
    private fun answers(graph: List<Node>, target: Int?, from: String): Boolean {
        if (target == null) return false
        val visiting = mutableSetOf<Int>()
        val complete = mutableSetOf<Int>()
        val work = ArrayDeque<Pair<Int, Boolean>>()
        work.addLast(target to false)
        while (work.isNotEmpty()) {
            val (index, leaving) = work.removeLast()
            if (leaving) {
                visiting.remove(index)
                complete.add(index)
                continue
            }
            if (index in complete) continue
            val node = graph.getOrNull(index) ?: return false
            when (val step = node.step) {
                is Context -> if (!step.oneToOne || step.contact != from) return false
                is End -> if (step.seconds < 0 || step.contact != from) return false
                null -> {
                    if (node.successors.isEmpty() || !visiting.add(index)) return false
                    work.addLast(index to true)
                    for (next in node.successors) work.addLast(next to false)
                }
                else -> return false
            }
        }
        return true
    }
}
