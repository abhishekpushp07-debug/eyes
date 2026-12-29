package studio.script.compiler.bind

/** Resolved case form. T is an immutable file or pin key. M identifies an authored message. */
internal object CaseBinding {
    data class Path<T>(val visibleOrHeld: Set<T>, val gatherable: Set<T>)
    data class Option<T>(val items: List<T>, val openTail: Boolean = false)
    data class Decision<T>(val items: List<T>, val option: Int?)
    sealed interface Result<out T>
    data class Invalid(val code: String) : Result<Nothing>

    class Bound<T : Any> internal constructor(
        private val exhibits: List<T>,
        private val options: List<Option<T>>,
        private val common: Set<T>,
        private val perPath: List<Set<T>>,
    ) : Result<T> {
        fun resolve(items: List<T>, pathIndex: Int? = null): Int? {
            val reachable = if (pathIndex == null) common else perPath.getOrNull(pathIndex) ?: return null
            if (items.isEmpty() || items.distinct().size != items.size || !reachable.containsAll(items)) return null
            val exact = options.indexOfFirst { !it.openTail && it.items == items }
            if (exact >= 0) return exact
            return options.indexOfFirst { it.openTail && items.startsWith(it.items) }.takeIf { it >= 0 }
        }

        /** Stream permutations. The consumer can print rows without holding a factorial table. */
        fun report(): Sequence<Decision<T>> = sequence {
            val limit = options.maxOf { it.items.size }.coerceAtMost(exhibits.size)
            val prefix = mutableListOf<T>()
            val remaining = BooleanArray(exhibits.size) { true }
            val cursor = IntArray(limit + 1)
            while (true) {
                val depth = prefix.size
                if (depth == limit || cursor[depth] == exhibits.size) {
                    if (depth == 0) break
                    cursor[depth] = 0
                    prefix.removeAt(depth - 1)
                    remaining[cursor[depth - 1] - 1] = true
                    continue
                }
                val i = cursor[depth]++
                if (!remaining[i]) continue
                remaining[i] = false
                prefix.add(exhibits[i])
                yield(Decision(prefix.toList(), resolve(prefix)))
            }
        }
    }

    private fun <T> List<T>.startsWith(prefix: List<T>) =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    fun <T : Any, M : Any> bind(
        demand: M,
        messages: Set<M>,
        exhibits: List<T>,
        paths: List<Path<T>>,
        options: List<Option<T>>,
    ): Result<T> {
        if (demand !in messages) return Invalid("BIND_CLAIM_NOT_IN_SCRIPT")
        if (paths.isEmpty() || exhibits.isEmpty() || exhibits.distinct().size != exhibits.size ||
            paths.any { !it.visibleOrHeld.containsAll(exhibits) }) return Invalid("BIND_CASE_EXHIBITS")
        if (options.isEmpty()) return Invalid("BIND_CASE_OPTIONS")
        val reachable = paths.map { it.gatherable }.reduce { a, b -> a intersect b } + exhibits
        val rules = options.map { it.copy(items = it.items.toList()) }
        if (rules.any { !reachable.containsAll(it.items) || it.items.distinct().size != it.items.size }) {
            return Invalid("BIND_CASE_UNREACHABLE")
        }
        val cross = rules.map { CrossOption<Unit, T>(null, it.items, it.openTail) }
        validateCross(emptyMap(), emptyList(), cross) { a, b -> a == b }?.let { return Invalid(it.name) }
        val exact = rules.filterNot { it.openTail }.map { it.items }
        if (exact.distinct().size != exact.size ||
            rules.any { rule -> rule.openTail && exact.any { it.startsWith(rule.items) } }
        ) return Invalid("BIND_SEQUENCE_SHADOWED")
        return Bound(exhibits.toList(), rules, reachable, paths.map { it.gatherable + exhibits })
    }
}
