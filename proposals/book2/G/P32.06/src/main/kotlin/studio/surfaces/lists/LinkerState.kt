package studio.surfaces.lists

/** Zero-based positions within one immutable set of columns. */
internal class LinkerState(val columns: Int, val maxTies: Int = 1) {
    data class Target(val column: Int, val row: Int)

    init {
        require(columns in 2..4 && maxTies in 1..2)
    }

    var ties: List<Map<Int, Int>> = emptyList()
        private set
    var active: Int? = null
        private set

    fun targets(): List<Target> = active?.let { ties[it].map { (c, r) -> Target(c, r) } }.orEmpty()

    private fun put(index: Int, rows: Map<Int, Int>) {
        val ordered = buildMap {
            for (column in 0 until columns) rows[column]?.let { put(column, it) }
        }
        ties = buildList {
            addAll(ties)
            if (index == size) add(ordered) else this[index] = ordered
        }
        active = index
    }

    fun tap(column: Int, row: Int) {
        if (column !in 0 until columns || row < 0) return
        val held = ties.indexOfFirst { it[column] == row }
        if (held >= 0) {
            if (ties[held].size == 1) untie(held) else put(held, ties[held] - column)
            return
        }
        val index = active ?: ties.size
        if (index < maxTies) put(index, ties.getOrNull(index).orEmpty() + (column to row))
    }

    fun untie(tie: Int) {
        if (tie !in ties.indices) return
        ties = buildList {
            addAll(ties)
            removeAt(tie)
        }
        active = active?.let { if (it > tie) it - 1 else it.takeUnless { it == tie } }
    }

    fun activate(tie: Int) {
        if (tie in ties.indices) active = tie
    }

    fun beginTie() {
        if (ties.size < maxTies && ties.all { it.size >= 2 }) active = null
    }

    fun tieSelected(rows: Map<Int, Int>) {
        if (rows.size !in 2..columns || ties.size >= maxTies || ties.any { it.size < 2 }) return
        for ((column, row) in rows) {
            if (column !in 0 until columns || row < 0 || ties.any { it[column] == row }) return
        }
        put(ties.size, rows)
    }
}
