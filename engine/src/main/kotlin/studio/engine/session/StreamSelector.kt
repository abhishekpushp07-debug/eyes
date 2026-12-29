package studio.engine.session

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.AppId
import studio.script.model.StreamDef
import studio.script.model.StreamWords
import studio.script.model.ir.OpContext
import studio.script.model.ir.StreamCueKind
import studio.script.model.ir.StreamEffect

/** What a broadcast shows at this moment. It says only what revealed lines say, so a replay gives the same. */
public sealed interface StreamState {
    public data object None : StreamState

    /** [viewers] is the last number a line stated. [caption] holds the beats on screen, [reactions] belong to it. */
    @Suppress("LongParameterList")
    public data class Live(
        val id: String,
        val app: AppId,
        val viewers: Long?,
        val caption: ImmutableList<String>,
        val reactions: String?,
        val effect: StreamEffect?,
    ) : StreamState

    /** The player is told that it is over. After a while there is nothing, and it does not come back. */
    public data class Ended(
        val id: String,
    ) : StreamState
}

/**
 * The broadcast that was opened last. [line] names the operation behind a sequence. It is asked for one sequence
 * that is not revealed yet, the line whose first beats are on screen, and nothing but these beats is used.
 */
internal fun SessionState.stream(
    streams: List<StreamDef>,
    words: StreamWords,
    line: (seq: Int) -> Int?,
): StreamState {
    if (streams.isEmpty()) return StreamState.None
    val rows = view.arrivals()
    val lines = rows.mapNotNull { row -> line(row.seq)?.let { it to row } }.toMap()
    val (stream, open) =
        streams
            .mapNotNull { stream -> lines[stream.opening()]?.let { stream to it } }
            .maxByOrNull { (_, open) -> open.seq } ?: return StreamState.None
    val end = stream.endAfter(open, rows, lines)
    return when {
        end != null && rows.any { it.clears(end) } -> StreamState.None
        end != null || status == SessionStatus.EPISODE_ENDED -> StreamState.Ended(stream.id)
        else -> stream.live(lines, arriving(line), words)
    }
}

/** Every revealed line of the episode, wherever it stands. What stood there before the episode is left out. */
private fun RevealedWorld.arrivals(): List<Item> {
    val contexts = raw.threads.keys.map { OpContext.InThread(it) } + raw.timelines.keys
    return contexts.flatMap { items(it) }.filter { it.seq >= FIRST_LIVE }
}

private fun StreamDef.opening(): Int? = cues.find { it.kind == StreamCueKind.Open }?.item

/** Its own last line, or the first scene in another place on a road that does not have that line. */
private fun StreamDef.endAfter(
    open: Item,
    rows: List<Item>,
    lines: Map<Int, Item>,
): Item? {
    val scenes = rows.filterIsInstance<Item.SceneHeader>()
    val place = scenes.lastOrNull { it.seq < open.seq }?.place
    val left = scenes.firstOrNull { it.seq > open.seq && it.place != place }
    val said = cues.filter { it.kind == StreamCueKind.End }.mapNotNull { lines[it.item] }
    return (said + listOfNotNull(left)).minByOrNull { it.seq }
}

/** Compared line by line and not with the clock of now: a clock that is set back must not bring the end back. */
private fun Item.clears(end: Item): Boolean {
    if (seq <= end.seq) return false
    val from = end.at
    val now = storyTime
    return this is Item.SceneHeader || (from != null && now != null && now - from >= HOLD_MINUTES)
}

/**
 * The line whose beats are being shown, with the beats shown so far. The director keeps them apart until the last
 * one, which reveals the whole line, so they always belong to the sequence after the revealed ones.
 */
private fun SessionState.arriving(line: (Int) -> Int?): Pair<Int, Item>? {
    val beats = director.threadBeats?.released ?: director.scene?.partialBeats
    if (beats.isNullOrEmpty() || director.revealed != view.revealed) return null
    val seq = view.revealed.inc()
    return line(seq)?.let { it to Item.Narration(seq, null, beats) }
}

private fun StreamDef.live(
    lines: Map<Int, Item>,
    arriving: Pair<Int, Item>?,
    words: StreamWords,
): StreamState.Live {
    val spoken = if (arriving == null) lines else lines + arriving
    val caption = cues.lastOrNull { it.kind == StreamCueKind.Caption && it.item in spoken }?.item
    val beats = (spoken[caption] as? Item.Narration)?.beats ?: persistentListOf()
    val counts = cues.filter { it.kind == StreamCueKind.Count }.flatMap { spoken[it.item]?.words().orEmpty() }
    val reacts = cues.any { it.kind == StreamCueKind.Reaction && it.item == caption }
    return StreamState.Live(
        id,
        app,
        viewers = counts.mapNotNull(words::countIn).lastOrNull(),
        caption = beats,
        reactions = if (reacts) beats.mapNotNull(words::symbolsIn).lastOrNull() else null,
        effect = cues.lastOrNull { it.effect != null && it.item in lines }?.effect,
    )
}

private fun Item.words(): List<String> =
    when (this) {
        is Item.Narration -> beats
        is Item.Pill -> event.fields.values.toList()
        else -> emptyList()
    }

private const val FIRST_LIVE = 1
private const val HOLD_MINUTES = 10L
