package studio.ui.kit.type

fun fontScale(system: Float, player: Float): Float {
    require(system.isFinite() && player.isFinite() && system > 0 && player > 0)
    return (system * player).coerceAtMost(2f).also { require(it > 0) }
}

data class Line(
    val text: String, val width: Int, val ascent: Int, val descent: Int,
    val x: Int = 0, val baseline: Int = 0
)

data class Block(val width: Int, val height: Int, val lines: List<Line>, val stacked: Boolean = false)

// The host wraps each paragraph at glyph boundaries and returns measured lines, including leading in descent.
class ScaledType(private val measure: (String, Int, Float, Boolean) -> List<Line>) {
    private data class Key(val text: String, val width: Int, val scale: Float, val bold: Boolean)
    private val cache = object : LinkedHashMap<Key, Block>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Block>) = size > 64
    }

    fun text(label: String, width: Int, scale: Float, bold: Boolean = false): Block {
        require(width > 0 && scale > 0 && scale <= 2 && label.isNotEmpty())
        return cache.getOrPut(Key(label, width, scale, bold)) {
            var y = 0
            val lines = mutableListOf<Line>()
            for (paragraph in label.split('\n')) {
                val pieces = measure(paragraph, width, scale, bold)
                require(pieces.isNotEmpty() && pieces.joinToString("") { it.text } == paragraph)
                for (line in pieces) {
                    require(line.width in 0..width && line.ascent > 0 && line.descent >= 0)
                    y += line.ascent
                    lines += line.copy(x = 0, baseline = y)
                    y += line.descent
                }
            }
            Block(width, y, lines)
        }
    }

    fun row(label: String, value: String, width: Int, scale: Float): Block {
        val left = text(label, width, scale)
        val right = text(value, width, scale)
        val offset = width - right.lines.first().width
        val stack = left.lines.size > 1 || right.lines.size > 1 || left.lines.first().width + 12 > offset
        val top = if (stack) left.height + 4 else 0
        val placed = right.lines.map { it.copy(x = if (stack) 0 else offset, baseline = it.baseline + top) }
        return Block(width, maxOf(48, left.height, top + right.height), left.lines + placed, stack)
    }

    fun bubble(label: String, preferred: Int, available: Int, scale: Float): Block {
        require(preferred > 0)
        val full = text(label, available, scale)
        if (full.lines.size > 1 || full.lines.single().width > preferred) return full
        return full.copy(width = minOf(preferred, available))
    }

    fun status(label: String, width: Int, scale: Float) = text(label, width, 1f) to text(label, width, scale)
}
