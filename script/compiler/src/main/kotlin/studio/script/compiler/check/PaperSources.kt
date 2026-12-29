package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.FileGate
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Grounds
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** One way in which a paper reaches him. */
internal class Source(
    val fact: Fact,
    val place: Fact.Passed,
    val guard: FlagExpr?,
    val lies: Boolean = false,
)

/** Where the papers of a case come from. */
internal class PaperSources(
    private val season: SeasonTree,
    private val episodes: List<LoweredEpisode>,
    private val files: FileDeclarations?,
) {
    private val packs = episodes.map { it.pack }

    /** Null when the [question] finds the paper there from the start, empty when it never comes. */
    fun of(
        paper: Target,
        question: Fact.Passed,
    ): List<Source>? =
        when (paper) {
            is Target.Pin -> grants(paper.id).map { it.offeredStill(question) }
            is Target.Message -> lines(paper, episodes.first { it.pack.header.episode == question.episode })
            is Target.File -> file(paper)
            else -> null
        }

    /** A pin that still lies there while the question waits can be picked up for it. */
    private fun Source.offeredStill(question: Fact.Passed): Source {
        val end = if (lies && place.episode == question.episode) open(place) else null
        return if (end != null && question.op < end) Source(place, place, guard) else this
    }

    private fun open(place: Fact.Passed): Int? = packs.first { it.header.episode == place.episode }.openUntil(place.op)

    private fun grants(pin: PinId): List<Source> =
        packs.flatMap { pack ->
            pack.ops.mapIndexedNotNull { pc, op ->
                if (op !is Op.Grant || op.pin != pin) return@mapIndexedNotNull null
                Source(
                    Fact.Held(pin),
                    Fact.Passed(pack.header.episode, pc),
                    pack.guard(pc),
                    op.mode == GrantMode.MANUAL,
                )
            }
        }

    private fun lines(
        message: Target.Message,
        episode: LoweredEpisode,
    ): List<Source> {
        var context: OpContext? = null
        return episode.pack.ops.mapIndexedNotNull { pc, op ->
            if (op is Op.Enter) context = op.context
            val said = ((op as? Op.Say)?.body ?: return@mapIndexedNotNull null).words()
            val there = context == OpContext.InThread(message.thread) && message.fragment in Fold.normalize(said)
            if (there) passed(episode, pc) else null
        }
    }

    private fun passed(
        episode: LoweredEpisode,
        pc: Int,
    ): Source = Fact.Passed(episode.pack.header.episode, pc).let { Source(it, it, episode.pack.guard(pc)) }

    private fun file(paper: Target.File): List<Source>? =
        when (val gate = files?.byId?.get(paper.id)?.gate) {
            null, FileGate.Always -> {
                null
            }

            is FileGate.Pin -> {
                grants(gate.id)
            }

            is FileGate.Point -> {
                val from = episodes.firstOrNull { it.pack.header.episode == gate.episode }
                val tree = season.episodes.firstOrNull { it.number == gate.episode }
                val ref = SourceRef(paper.id.value, FIRST_LINE)
                val item = tree?.let { Anchors(season, it).at(gate.anchor, ref).getOrNull() }
                listOfNotNull(item?.let { from?.place(it.ref) }?.let { passed(checkNotNull(from), it.op) })
            }
        }

    private companion object {
        const val FIRST_LINE = 1
    }
}

/** What the engine does with a hand of papers, said again for the compiler, which cannot see the engine. */
internal fun Grounds.takes(hand: Collection<Target>): Boolean {
    if (legs.isEmpty()) return hand.isNotEmpty()
    val empty = legs.firstOrNull { leg -> hand.count(leg::isHeldBy) < leg.enough }
    if (lacking != null) return empty === legs[checkNotNull(lacking)]
    return empty == null && hand.all { paper -> legs.any { it.isHeldBy(paper) } }
}

private fun SetOf.isHeldBy(paper: Target): Boolean =
    items.any { own ->
        own == paper ||
            (
                own is Target.Message && paper is Target.Message && own.thread == paper.thread &&
                    own.fragment in paper.fragment
            )
    }

/** A paper as the writer names it in his binding. */
internal fun Target.written(): String =
    when (this) {
        is Target.Pin -> "pin($id)"
        is Target.File -> "file($id)"
        is Target.Message -> "message($thread, \"${fragment}\")"
        else -> toString()
    }

private fun Body.words(): String =
    when (this) {
        is Body.Text -> text
        is Body.Media -> listOfNotNull(caption, transcript).joinToString(" ")
        else -> ""
    }

/** Enough to find the message again. */
private const val WORDS = 7
