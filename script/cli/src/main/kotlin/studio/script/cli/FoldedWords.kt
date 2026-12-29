package studio.script.cli

internal const val MIN_LENGTH = 24
private const val EMPTY_MATCH = 0
private const val RING_START = 0
private const val SPACE = ' '.code
internal const val NO_HIT = -1L

/**
 * Aho-Corasick matcher. A state records only transitions and the longest completed
 * pattern length. A cursor stores the original byte offsets of recent folded scalars.
 */
internal class FoldedWords(
    lines: Sequence<String>,
    private val shortest: Int = MIN_LENGTH,
) {
    private class Node {
        val edges = mutableMapOf<Int, Node>()
        var failure: Node? = null
        var length = EMPTY_MATCH
    }

    private val root = Node()
    private var longest = EMPTY_MATCH

    init {
        for (line in lines) add(line)
        require(longest >= shortest) { "Missing eligible private scan input" }
        connect()
    }

    private fun add(line: String) {
        val folded = mutableListOf<Int>()
        line.codePoints().forEachOrdered { point ->
            val symbol = fold(point)
            if (symbol != SPACE || (folded.isNotEmpty() && folded.last() != SPACE)) folded.add(symbol)
        }
        if (folded.lastOrNull() == SPACE) folded.removeLast()
        if (folded.size < shortest) return
        var node = root
        for (value in folded) node = node.edges.getOrPut(value) { Node() }
        node.length = folded.size
        longest = maxOf(longest, folded.size)
    }

    private fun connect() {
        val queue = ArrayDeque<Node>()
        for (node in root.edges.values) {
            node.failure = root
            queue.add(node)
        }
        while (queue.isNotEmpty()) {
            val parent = queue.removeFirst()
            for ((symbol, child) in parent.edges) {
                val failure = step(parent.failure ?: root, symbol)
                child.failure = failure
                child.length = maxOf(child.length, failure.length)
                queue.add(child)
            }
        }
    }

    private fun step(
        start: Node,
        symbol: Int,
    ): Node {
        var node: Node? = start
        while (node != null) {
            node.edges[symbol]?.let { return it }
            node = node.failure
        }
        return root
    }

    private fun fold(codePoint: Int): Int =
        if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
            SPACE
        } else {
            Character.toLowerCase(Character.toUpperCase(codePoint))
        }

    inner class Cursor {
        private val offsets = LongArray(longest)
        private var next = RING_START
        private var previousSpace = false
        private var node = root

        fun accept(
            point: Int,
            offset: Long,
        ): Long {
            val symbol = fold(point)
            if (symbol == SPACE && previousSpace) return NO_HIT
            previousSpace = symbol == SPACE
            node = step(node, symbol)
            offsets[next] = offset
            next = next.inc() % offsets.size
            if (node.length == EMPTY_MATCH) return NO_HIT
            return offsets[(next + offsets.size - node.length) % offsets.size]
        }
    }
}
