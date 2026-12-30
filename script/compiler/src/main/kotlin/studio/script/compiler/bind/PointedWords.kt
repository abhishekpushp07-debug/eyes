package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.film.easy
import studio.script.compiler.film.seconds
import studio.script.model.ir.FileContent
import studio.script.model.ir.Moment
import studio.script.model.ir.Phrase
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.math.abs

private const val START = 0

/** How many frames a thumb may be off, before and after. */
private const val NEAR = 4

/** What a hand takes along with the words it means. Every other sign belongs to them: ₹500 is not $500, and पिता is not पत. */
private const val AROUND = " \t\n,.;:!?…\"'“”‘’()[]–—·।॥،۔؟"

/** The lines of a paper. It may belong to another episode, and the file at hand is newer than the season. */
internal fun TargetScope.lines(link: FileLink): List<String> {
    val bound = anchors.tree.episodes.flatMap { it.bindings.overrides.documents }
    val blocks = file.blocks(link.key) + bound.filter { it.kind == link.key }.map { it.block }
    val block = blocks.find { it["id"] == link.value } ?: return emptyList()
    if (link.key == "doc") return block.strings("pages").flatMap { it.lines() }
    val rows =
        FileContent.Log.Table
            .read(block.data)
            ?.rows
            .orEmpty()
    return rows.map { (listOf(it.text) + it.cells).joinToString(" ") }
}

/** The words for an answer, as a person types them into `targets`. Null for a place that has no region yet. */
internal class PointedWords(
    private val scope: TargetScope,
    private val short: ShortWords,
    private val ref: SourceRef,
) {
    /** [others] are the answers beside this one in the same question. They must stay apart from it. */
    fun of(
        pointed: Pointed,
        others: List<Target>,
    ): Outcome<String> =
        when (pointed) {
            is Pointed.Place -> place(pointed)
            is Pointed.Paper -> paper(pointed)
            is Pointed.Film -> film(pointed, others)
            is Pointed.Line -> line(pointed)
        }

    private fun place(pointed: Pointed.Place): Outcome<String> {
        val region = DrawnPlace.region(scope.file, pointed) ?: return refused(ref, "This place has no region")
        return Outcome.Ok("hotspot(${pointed.picture.value}, $region)")
    }

    private fun line(pointed: Pointed.Line): Outcome<String> {
        val item = scope.anchors.items.find { it.ref == pointed.ref }
        if (item !is Item.Message && item !is Item.Pin) return refused(ref, "Only a message or a clue can be an answer")
        val marked = pointed.words?.trim(AROUND::contains)
        val found =
            short.all(item).firstNotNullOfOrNull { line ->
                val words = if (marked == null) line else "phrase($line, \"$marked\")"
                val target = scope.target(words, ref)
                val whole = if (marked == null) target else (target as? Phrase)?.of
                words.takeIf { whole != null && whole == scope.target(line, ref) }
            }
        return found?.let { Outcome.Ok(it) }
            ?: refused(ref, "No words lead to this line and to no other, or it does not hold them")
    }

    private fun paper(pointed: Pointed.Paper): Outcome<String> {
        val file = pointed.file.value
        val link =
            scope.anchors.directory
                ?.byId
                ?.get(pointed.file)
                ?.link
        val head = mapOf("doc" to "line", "log" to "row")[link?.key]
        if (link == null || head == null) return refused(ref, "files.toml has no paper '$file'")
        val lines = scope.lines(link)
        val line = lines.getOrNull(pointed.line.dec()) ?: return refused(ref, "This paper has ${lines.size} lines")
        val words = "$head($file, ${pointed.line})"
        val marked = pointed.words?.trim(AROUND::contains) ?: return Outcome.Ok(words)
        if (!line.holds(marked)) return refused(ref, "These words do not stand in line ${pointed.line}")
        return Outcome.Ok("phrase($words, \"$marked\")")
    }

    private fun film(
        pointed: Pointed.Film,
        others: List<Target>,
    ): Outcome<String> {
        val from = minOf(pointed.from, pointed.to)
        val to = maxOf(pointed.from, pointed.to)
        if (from < START) return refused(ref, "A clip begins with frame $START")
        // In a film half a second beside it always counts, or a finger could hardly meet it. In a bare clip less will do.
        val easy = scope.file.easy(pointed.clip)
        val near =
            (if (easy == null) NEAR downTo START else easy..easy)
                .find { near -> others.none { it.meets(pointed.clip, from, to, near) } }
                ?: return refused(ref, "Another answer already takes this moment")
        val frames = listOf(from, to).distinct()
        val numbers = scope.file.seconds(pointed.clip, frames) ?: (frames + listOf(near).filter { it > START })
        val head = if (from == to) "moment" else "stretch"
        return Outcome.Ok("$head(${pointed.clip.value}, ${numbers.joinToString()})")
    }

    /** Whether one touch could mean both. */
    private fun Target.meets(
        clip: AssetId,
        from: Int,
        to: Int,
        near: Int,
    ): Boolean =
        when (this) {
            is Moment -> {
                from == to && this.clip == clip && abs(frame - from) <= within + near
            }

            is Stretch -> {
                from < to && this.clip == clip &&
                    maxOf(abs(this.from - from), abs(this.to - to)) <= within + near
            }

            else -> {
                false
            }
        }
}
