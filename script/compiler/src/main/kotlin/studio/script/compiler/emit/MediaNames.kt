package studio.script.compiler.emit

import studio.kernel.SourceRef
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.Body
import studio.script.model.ir.Op

/**
 * What the files of the messages are called: by the block of their line, or by the place of the line itself. A line
 * with two tags counts on, or the second would show the picture of the first.
 */
internal class MediaNames(
    source: TitleSource,
    private val episode: LoweredEpisode,
    private val art: Map<SourceRef, ArtBinding>,
) {
    private val header = episode.pack.header

    /** Every season has a first evening with a first line. The files of the first season keep the short names. */
    private val evening =
        "e${header.episode}".let { number ->
            val seasons = source.manifest.seasons
            if (header.season == seasons.first().id) number else "${header.season}-$number"
        }

    /** The kind of the file that stands in the bubble. Null for a bubble without one, such as a place on the map. */
    fun kind(body: Body.Media): String? = kinds[body.kind]

    /** What the block of its line calls the file of this [index], counted within the message at [pc]. */
    fun bound(
        pc: Int,
        index: Int,
    ): String? = art[ref(pc)]?.assets?.getOrNull(before(pc).sumOf { it.count } + index)

    fun of(
        pc: Int,
        index: Int,
    ): String = bound(pc, index) ?: unbound(pc, index)

    /** Whether no other message of this line carries a file. */
    fun isAlone(pc: Int): Boolean = before(pc).isEmpty() && along(pc.inc()..episode.pack.ops.lastIndex, pc).isEmpty()

    private fun unbound(
        pc: Int,
        index: Int,
    ): String {
        val own = checkNotNull(media(pc)?.let(::kind)) { "No file at $pc" }
        val number = before(pc).filter { kind(it) == own }.sumOf { it.count } + index
        return "$own-$evening-l${ref(pc).line}-${number.inc()}"
    }

    private fun before(pc: Int) = along(pc.dec() downTo START, pc)

    /** The other messages of the same line stand beside it. */
    private fun along(
        places: IntProgression,
        pc: Int,
    ) = places.takeWhile { ref(it) == ref(pc) }.mapNotNull(::media).filter { kind(it) != null }

    private fun media(pc: Int) = (episode.pack.ops[pc] as? Op.Say)?.body as? Body.Media

    private fun ref(pc: Int) = episode.sources.refs[pc]

    private companion object {
        const val START = 0
        val kinds =
            listOf("photo", "screenshot", "scan", "video.loop").associateWith { "image" } +
                mapOf("voice" to "voice", "video" to "clip")
    }
}
