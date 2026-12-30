package studio.panel

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.SeasonId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.StructureHash

/** Which line of the script a player is looking at. Nothing when that cannot be said for sure. */
public fun interface PlayedLine {
    public fun of(state: SessionState): PanelLine?

    /** The first line of the episode that lies open, for whoever says something before he has seen any. */
    public fun opening(state: SessionState): PanelLine? = null

    /** How he answered the question [asked], judged by the first row after [since]. Nothing when that is not certain. */
    public fun answer(
        state: SessionState,
        asked: Int,
        since: Int,
        gone: Boolean,
    ): GivenAnswer? = null
}

/** The place of one operation. Everybody who writes or reads a [PanelLine] makes it here. */
public fun EpisodePack.lineAt(operation: Int): PanelLine =
    PanelLine(header.season.number(), header.episode, operation, edition())

/** Seven hexadecimal signs of the shape of the episode: enough to tell two builds apart, and short enough to read. */
internal fun EpisodePack.edition(): Int =
    header.structureHash
        .ifEmpty { StructureHash.of(this) }
        .filter { it.isDigit() || it in 'a'..'f' }
        .take(EDITION_SIGNS)
        .toInt(HEXADECIMAL)

private fun SeasonId.number(): Int = value.filter(Char::isDigit).toIntOrNull() ?: UNNUMBERED

/**
 * What the public session tells today. An open question is its own operation. Otherwise it is the newest line on the
 * screen whose words stand only once in the episode: a second "ok" could be either of the two, so the line before it is
 * named instead. That is at most a few lines early and never a wrong place.
 *
 * shortcut: goes away when the engine tells the operation of a revealed line itself.
 */
public class ShownLine(
    private val pack: (EpisodeKey) -> EpisodePack?,
) : PlayedLine {
    private var script: Script? = null

    override fun of(state: SessionState): PanelLine? {
        val current = script(state) ?: return null
        return current.operation(state)?.let(current.pack::lineAt)
    }

    override fun opening(state: SessionState): PanelLine? =
        if (state.status == SessionStatus.BOOTING) null else script(state)?.pack?.lineAt(FIRST_LINE)

    override fun answer(
        state: SessionState,
        asked: Int,
        since: Int,
        gone: Boolean,
    ): GivenAnswer? {
        val current = script(state) ?: return null
        return current.pack.given(asked, current.first(state, since), gone)
    }

    private fun script(state: SessionState): Script? {
        val key = state.episode
        return (script?.takeIf { it.key == key } ?: pack(key)?.let { Script(key, it) }).also { script = it }
    }

    private class Script(
        val key: EpisodeKey,
        val pack: EpisodePack,
    ) {
        private val chats =
            pack.ops
                .filterIsInstance<Op.Enter>()
                .map { it.context }
                .distinct() + OpContext.InScene

        /** The words of an answer belong to its question. Words that stand in two places belong to none. */
        private val places: Map<List<Any>, Int> =
            pack.ops
                .withIndex()
                .flatMap { (index, op) -> (listOf(op) + replies(op)).mapNotNull { it.words() }.map { it to index } }
                .groupBy({ it.first }, { it.second })
                .filterValues { it.size == ONCE }
                .mapValues { it.value.first() }

        fun operation(state: SessionState): Int? {
            val question = state.interaction?.index
            if (question != null) return pack.ops.indexOfFirst { it is Op.Ask && it.interaction == question }
            return chats
                // What was said on an earlier evening lies in the same chats, and may be said again later tonight.
                .mapNotNull { chat -> state.view.items(chat).lastOrNull { it.seq >= TONIGHT && it.words() in places } }
                .maxByOrNull(Item::seq)
                ?.let { places[it.words()] }
        }

        /** What came first after a row, in any chat. */
        fun first(
            state: SessionState,
            since: Int,
        ): Item? =
            chats
                .mapNotNull { chat -> state.view.items(chat).firstOrNull { it.seq > since } }
                .minByOrNull(Item::seq)

        private fun replies(op: Op): List<Op> =
            if (op is Op.Ask) pack.interactions[op.interaction].options.flatMap { it.outcome } else emptyList()
    }
}

internal fun Op.words(): List<Any>? =
    when (this) {
        is Op.Say -> listOf(from, body)
        is Op.Sys -> listOf(event)
        is Op.Narrate -> beats
        else -> null
    }

internal fun Item.words(): List<Any>? =
    when (this) {
        is Item.Bubble -> listOf(from, body)
        is Item.Pill -> listOf(event)
        is Item.Narration -> beats
        else -> null
    }

private const val ONCE = 1
private const val FIRST_LINE = 0

/** The rows of this episode are counted from one. What was there before it comes lower. */
private const val TONIGHT = 1
private const val UNNUMBERED = 0
private const val EDITION_SIGNS = 7
private const val HEXADECIMAL = 16
