package studio.surfaces.lists

import studio.surfaces.cross.GatherBoard

/** Previous resolved rows form a read-only layer, separate from the single new answer. */
internal class LinkerCarry<T : Any> private constructor(
    val linker: ListLinker<T>,
    val locked: Map<Int, Int>,
) {
    companion object {
        /** Null previous means a resolved list-only option. An unresolved choice cannot open a continuation. */
        fun <T : Any> open(
            columns: List<ListLinker.Column<T>>,
            previous: Set<T>?,
            allowNone: Boolean,
        ): LinkerCarry<T>? {
            val prior = previous.orEmpty()
            if (columns.size !in 2..4 || prior.size == 1 || prior.size > columns.size) return null
            val seen = hashSetOf<T>()
            val locked = buildMap {
                for ((column, source) in columns.withIndex()) {
                    for ((row, entry) in source.rows.withIndex()) {
                        if (!seen.add(entry.target)) return null
                        if (entry.target in prior && put(column, row) != null) return null
                    }
                }
            }
            if (locked.size != prior.size) return null
            return LinkerCarry(ListLinker(columns, allowNone = allowNone), locked)
        }
    }

    fun tap(column: Int, row: Int) = locked[column] != row && linker.tap(column, row)

    fun submit(
        shown: GatherBoard.Answer<T>,
        revision: ListLinker.Revision,
        send: (GatherBoard.Answer<T>) -> Boolean,
    ): Boolean {
        if (linker.ties.any { tie -> tie.any { (c, r) -> locked[c] == r } }) return false
        return linker.submit(shown, revision, send)
    }
}
