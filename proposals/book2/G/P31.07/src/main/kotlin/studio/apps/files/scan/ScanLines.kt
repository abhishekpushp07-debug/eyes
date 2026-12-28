package studio.apps.files.scan

import studio.script.model.ir.Document
import studio.script.model.ir.FileId

internal data class Region(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    fun valid(): Boolean = left >= 0 && left < right && right <= 1 && top >= 0 && top < bottom && bottom <= 1

    fun contains(x: Double, y: Double): Boolean =
        left <= x && (x < right || x == 1.0 && right == 1.0) &&
            top <= y && (y < bottom || y == 1.0 && bottom == 1.0)
}

internal data class LineTarget(val file: FileId, val line: Int)
internal data class ScanLine(val target: LineTarget, val words: String, val region: Region?)

/** The fallback owns the transcript and its addresses. A partial region table cannot safely identify a line. */
internal class ScanLines(val fallback: Document, val page: Int, regions: List<Region>) {
    init { require(page in 1..fallback.pages.size) }

    private val source = fallback.indexedLines().filter { it.page == page }
    private val order = compareBy<Region>(
        { it.top.toBigDecimal() + it.bottom.toBigDecimal() },
        { it.left.toBigDecimal() + it.right.toBigDecimal() },
    )
    val mapped = regions.isNotEmpty() && regions.size == source.size && regions.all { it.valid() } &&
        (1 until regions.size).all { order.compare(regions[it - 1], regions[it]) < 0 }
    val lines = buildList {
        source.forEachIndexed { i, line ->
            add(ScanLine(LineTarget(fallback.id, line.index), line.text, if (mapped) regions[i] else null))
        }
    }

    fun lookup(target: LineTarget): ScanLine? = lines.firstOrNull { it.target == target }

    fun hit(x: Double, y: Double): ScanLine? = lines.firstOrNull { it.region?.contains(x, y) == true }
}
