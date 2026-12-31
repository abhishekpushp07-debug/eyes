package studio.script.compiler.bind

import studio.kernel.Fold
import studio.script.compiler.check.Transcription
import studio.script.model.ir.Document
import studio.script.model.ir.Para

/** Input after syntax parsing. Photo facts come from the asset inspector, not the binding. */
internal object ScanBinding {
    private val hardBreak = Regex("""\R""")

    data class Rect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
        fun valid() = left >= 0 && left < right && right <= 1 && top >= 0 && top < bottom && bottom <= 1
        private fun area() = (right.toBigDecimal() - left.toBigDecimal()) *
            (bottom.toBigDecimal() - top.toBigDecimal())

        fun overlaps(other: Rect): Boolean {
            val common = Rect(
                maxOf(left, other.left), maxOf(top, other.top),
                minOf(right, other.right), minOf(bottom, other.bottom),
            )
            return common.valid() && common.area() * 5.toBigDecimal() > minOf(area(), other.area())
        }
    }

    data class Line(val words: String, val region: Rect?)
    data class Photo(val width: Int, val height: Int, val bytes: Long, val webP: Boolean)
    data class Brief(val image: String, val description: String, val handNote: String?)
    sealed interface Result
    data class Error(val code: String, val line: Int? = null, val row: Transcription.Row? = null) : Result
    data class Bound(
        val fallback: Document,
        val regions: List<Rect>,
        val brief: Brief,
        val report: Transcription.Row,
        val warnings: List<String>,
    ) : Result

    fun bind(
        id: String,
        image: String,
        photos: Map<String, Photo>,
        fallback: String,
        templates: Map<String, DocBindingV2.Template>,
        lines: List<Line>,
        episode: Transcription.Episode,
        pinId: String,
        release: Boolean,
        handNote: String? = null,
    ): Result {
        val pin = episode.pins.singleOrNull { it.id == pinId && it.file == id } ?: return Error("BIND_SCAN_PIN")
        if (image.isBlank()) return Error("BIND_SCAN_IMAGE")
        val photo = photos[image]
        if (photo != null && (!photo.webP || photo.width !in 1..2048 || photo.height !in 1..2048 ||
                photo.bytes !in 1L..450_000L)
        ) return Error("BIND_SCAN_PHOTO")
        if (lines.isEmpty()) return Error("BIND_SCAN_WORDS")
        val regions = lines.mapNotNull { it.region }
        if (regions.isNotEmpty() && regions.size != lines.size) return Error("BIND_REGION_PARTIAL")
        val order = compareBy<Rect>(
            { it.top.toBigDecimal() + it.bottom.toBigDecimal() },
            { it.left.toBigDecimal() + it.right.toBigDecimal() },
        )
        for ((index, line) in lines.withIndex()) {
            if (hardBreak.containsMatchIn(line.words) || Fold.tokens(line.words).isEmpty()) {
                return Error("BIND_SCAN_WORDS", index + 1)
            }
            val box = line.region ?: continue
            if (!box.valid()) return Error("BIND_REGION_BOUNDS", index + 1)
            if (index > 0 && order.compare(regions[index - 1], box) >= 0) return Error("BIND_REGION_ORDER", index + 1)
            for (earlier in 0 until index) {
                if (box.overlaps(regions[earlier])) return Error("BIND_REGION_OVERLAP", index + 1)
            }
        }
        val warnings = buildList {
            if (regions.isEmpty()) add("regions owed")
            if (photo == null) add("picture owed")
        }
        if (release && warnings.isNotEmpty()) return Error("BIND_SCAN_INCOMPLETE")
        val typed = DocBindingV2.bind(id, fallback, templates, listOf(listOf(Para(lines.map { it.words }))))
        val doc = when (typed) {
            is DocBindingV2.Error -> return Error(typed.code)
            is DocBindingV2.Bound -> typed.document
        }
        val table = Transcription.check(episode, mapOf(id to doc), release)
        val row = table.rows.single { it.pin == pin.id && it.file == id }
        if (row.level == Transcription.Level.ERROR) return Error("BIND_SCAN_TRANSCRIPTION", row = row)
        return Bound(doc, regions, Brief(image, pin.description, handNote), row, warnings)
    }
}
