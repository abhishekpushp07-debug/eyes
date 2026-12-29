package studio.script.compiler.bind

/** Input from decoded choices. A null option has no tool binding and remains selectable by index. */
internal object ListsBinding {
    enum class Kind { LOG, DOC }
    data class Source(val kind: Kind, val id: String)
    data class Row(val source: Source, val number: Int)
    sealed interface Answer
    data object Nothing : Answer
    data class Rows(val members: List<Row>) : Answer

    sealed interface Result<out T>
    data class Invalid(val code: String, val option: Int? = null) : Result<kotlin.Nothing>
    class Bound<T : Any>(
        val columns: List<Source>,
        val ties: Int,
        /** Null is list-only, an empty set denotes explicit nothing(). */
        val options: List<Set<T>?>,
    ) : Result<T> {
        fun optionFor(targets: Set<T>): Int? = options.indexOf(targets).takeIf { it >= 0 }
    }

    /** Resolve each column once using the catalogue visible at this choice. T is a stable row target. */
    fun <T : Any> bind(
        columns: List<Source>,
        options: List<Answer?>,
        ties: Int = 1,
        resolve: (Source) -> Map<Int, T>?,
    ): Result<T> {
        if (columns.size !in 2..4 || columns.distinct().size != columns.size) return Invalid("BIND_LISTS_COLUMNS")
        if (ties !in 1..2) return Invalid("BIND_LISTS_TIES")
        val order = buildList { addAll(columns) }
        val catalogue = mutableMapOf<Row, T>()
        val identities = mutableSetOf<T>()
        for (source in order) {
            if (source.id.isBlank()) return Invalid("BIND_LISTS_SOURCE")
            val rows = resolve(source) ?: return Invalid("BIND_LISTS_SOURCE")
            if (rows.isEmpty()) return Invalid("BIND_LISTS_SOURCE")
            for ((number, target) in rows) {
                if (number < 1 || !identities.add(target)) return Invalid("BIND_LISTS_ROW")
                catalogue[Row(source, number)] = target
            }
        }
        val seen = mutableSetOf<Set<T>>()
        val resolved = buildList<Set<T>?> {
            for ((index, answer) in options.withIndex()) {
                val targets: Set<T> = when (answer) {
                    null -> {
                        add(null)
                        continue
                    }
                    Nothing -> emptySet()
                    is Rows -> {
                        val bySource = mutableMapOf<Source, T>()
                        for (row in answer.members) {
                            val target = catalogue[row] ?: return Invalid("BIND_LISTS_ROW", index)
                            if (bySource.put(row.source, target) != null) {
                                return Invalid("BIND_LISTS_SAME_COLUMN", index)
                            }
                        }
                        if (bySource.size < 2) return Invalid("BIND_LISTS_SIZE", index)
                        buildSet { order.mapNotNullTo(this) { bySource[it] } }
                    }
                }
                if (!seen.add(targets)) {
                    val code = if (targets.isEmpty()) "BIND_NOTHING_TWICE" else "BIND_TARGET_SHARED"
                    return Invalid(code, index)
                }
                add(targets)
            }
        }
        return Bound(order, ties, resolved)
    }
}
