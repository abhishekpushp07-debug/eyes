package studio.ui.kit.type

fun fontScale(system: Float, player: Float): Float {
    require(system.isFinite() && player.isFinite() && system > 0 && player > 0)
    return (system * player).coerceAtMost(2f).also { require(it > 0) }
}

data class Line(
    val text: String, val width: Int, val ascent: Int, val descent: Int,
    val x: Int = 0, val baseline: Int = 0, val drawScale: Float = 1f
)

data class Block(val width: Int, val height: Int, val lines: List<Line>, val stacked: Boolean = false)

private val cluster = Regex("\\X")

// Wrap first. Only a single unbreakable glyph cluster may exceed width. Include leading in descent.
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
                    require(line.width >= 0 && line.ascent > 0 && line.descent >= 0)
                    require(line.width <= width || cluster.matches(line.text)) { "Wrap before fitting a cluster" }
                    val fit = if (line.width > width) width.toFloat() / line.width else 1f
                    y += line.ascent
                    lines += line.copy(width = minOf(width, line.width), x = 0, baseline = y, drawScale = fit)
                    y += line.descent
                }
            }
            Block(width, y, lines)
        }
    }

    fun row(label: String, value: String, width: Int, scale: Float, bold: Boolean = false): Block {
        val left = text(label, width, scale, bold)
        val right = text(value, width, scale, bold)
        val offset = width - right.lines.first().width
        val stack = left.lines.size > 1 || right.lines.size > 1 || left.lines.first().width > offset - 12
        val top = if (stack) left.height + 4 else 0
        val placed = right.lines.map { it.copy(x = if (stack) 0 else offset, baseline = it.baseline + top) }
        return Block(width, maxOf(48, left.height, top + right.height), left.lines + placed, stack)
    }

    fun bubble(label: String, preferred: Int, available: Int, scale: Float, bold: Boolean = false): Block {
        require(preferred > 0)
        val full = text(label, available, scale, bold)
        if (full.lines.size > 1 || full.lines.single().width > preferred) return full
        return full.copy(width = minOf(preferred, available))
    }

    fun status(label: String, width: Int, scale: Float, bold: Boolean = false) =
        text(label, width, 1f, bold) to text(label, width, scale, bold)
}
