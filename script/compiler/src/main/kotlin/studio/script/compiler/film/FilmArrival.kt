package studio.script.compiler.film

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.check.Moment
import studio.script.compiler.check.Reach
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.Speech
import studio.script.compiler.check.WatchBooks
import studio.script.compiler.check.lack
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine

private const val FIRST = 0

/** The films that a typed line brings, with its operation. */
internal fun LoweredEpisode.brought(): Map<AssetId, Int> =
    tables
        .of(FilmRows.TABLE)
        ?.value
        ?.film
        .orEmpty()
        .mapNotNull { row -> row.at?.let { row.id to it.pc } }
        .toMap()

/**
 * Whether the player has what a question opens, whichever road he took. A film comes with a message, of an earlier
 * episode too, or with the wall it is on. A wall without a line of its own is an old one.
 */
internal class FilmArrival(
    private val input: SeasonInput,
) {
    private val readable by lazy { WatchBooks.readable(input) }

    /** By every film the operations that send it, counted through the season. */
    private val sent: Map<AssetId, List<Int>> by lazy {
        input.episodes
            .flatMap { episode ->
                val messages =
                    episode.pack.ops.flatMapIndexed { pc, op ->
                        ((op as? Op.Say)?.body as? Body.Media)?.assets.orEmpty().map { it to episode.at(pc) }
                    }
                messages + episode.brought().map { (film, pc) -> film to episode.at(pc) }
            }.groupBy({ it.first }, { it.second })
    }

    /** Why the question at operation [pc] would open nothing. Null when all of [artifact] has surely come. */
    fun fault(
        artifact: FilmArtifact,
        episode: LoweredEpisode,
        pc: Int,
    ): String? {
        val send = if (artifact.kind == WALL) "hand it over" else "send it"
        return artifact.ids.firstNotNullOfOrNull { id ->
            val reach = reach(artifact.kind, id, episode, pc)
            val (up, down) = if (reach == Reach.No) "further up" to "below it" else "above the branch" to "into it"
            reach.lack()?.let {
                "BIND_ASKED_TOO_SOON: '$id' has not come$it when this is asked, so $send $up or move the question $down"
            }
        }
    }

    private fun reach(
        kind: String,
        id: String,
        episode: LoweredEpisode,
        pc: Int,
    ): Reach {
        val (walls, messages) =
            if (kind == WALL) {
                episode.walls().filter { it.id == id } to emptyList()
            } else {
                episode.walls().filter { wall -> wall.files().any { it.value == id } } to sent[AssetId(id)].orEmpty()
            }
        if (walls.any { it.at == null }) return Reach.Yes
        val ops = messages + walls.mapNotNull { it.at?.pc }.map { episode.at(it) }
        return played(ops, episode.sources.refs[pc], episode.at(pc))
    }

    /** Whether [line] was played on every road that leads to [pc] of [episode]. Below zero is before the episode. */
    fun surely(
        line: StoryLine,
        episode: LoweredEpisode,
        pc: Int,
    ): Boolean {
        val by = maxOf(pc, FIRST)
        return played(listOf(at(line.episode, line.pc)), episode.sources.refs[by], episode.at(by)) == Reach.Yes
    }

    /** The player has whatever was played, so each operation stands for words he hears himself. */
    private fun played(
        ops: List<Int>,
        ref: SourceRef,
        by: Int,
    ): Reach {
        val player = readable.talk.player ?: return Reach.Yes
        val lines = ops.map { Speech(ref, Moment(it), null, null, setOf(player), emptyList()) }
        return readable.reaches(lines, player, Moment(by))
    }

    private fun LoweredEpisode.at(pc: Int): Int = at(pack.header.episode, pc)

    private fun at(
        episode: Int,
        pc: Int,
    ): Int =
        readable.talk.chapters
            .first { it.number == episode }
            .ops.first + pc
}
