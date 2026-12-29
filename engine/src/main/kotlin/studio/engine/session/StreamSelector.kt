package studio.engine.session

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.RevealedWorld
import studio.engine.phone.rowsInHand
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.AppId
import studio.script.model.StreamDef
import studio.script.model.StreamEffect
import studio.script.model.StreamWords
import studio.script.model.ir.OpContext
import studio.script.model.story.StoryLine

/** What a broadcast shows at this moment. It says only what revealed lines say, so a replay gives the same. */
public sealed interface StreamState {
    public data object None : StreamState

    /** [viewers] is the last number a line stated. [caption] holds the beats on screen, [reactions] belong to it. */
    @Suppress("LongParameterList")
    public data class Live(
        val open: StoryLine,
        val app: AppId,
        val viewers: Long?,
        val caption: ImmutableList<String>,
        val reactions: String?,
        val effect: StreamEffect?,
    ) : StreamState

    /** The player is told that it is over. After a while there is nothing, and it does not come back. */
    public data class Ended(
        val open: StoryLine,
    ) : StreamState
}

/**
 * The broadcast that was opened last. [line] names the operation behind a sequence. It is asked for one sequence
 * that is not revealed yet, the line whose first beats are on screen, and nothing but these beats is used.
 */
internal fun SessionState.stream(
    streams: List<StreamDef>,
    words: StreamWords,
    line: (seq: Int) -> StoryLine?,
): StreamState = broadcast(streams, words, line)?.state ?: StreamState.None

/** The same with its first and its last line, for whoever shows what was said in between. */
internal class Broadcast(
    val state: StreamState,
    val open: Item,
    val end: Item?,
)

internal fun SessionState.broadcast(
    streams: List<StreamDef>,
    words: StreamWords,
    line: (seq: Int) -> StoryLine?,
): Broadcast? {
    if (streams.isEmpty()) return null
    val rows = view.arrivals()
    val lines = rows.mapNotNull { row -> line(row.seq)?.let { it to row } }.toMap()
    val (stream, open) =
        streams
            .mapNotNull { stream -> lines[stream.open]?.let { stream to it } }
            .maxByOrNull { (_, open) -> open.seq } ?: return null
    val end = stream.endAfter(open, rows, lines)
    val state =
        when {
            end != null && rows.any { it.clears(end) } -> return null
            end != null || status == SessionStatus.EPISODE_ENDED -> StreamState.Ended(stream.open)
            else -> stream.live(lines, arriving(line), words)
        }
    return Broadcast(state, open, end)
}

/** Every revealed line of the episode on the phone in hand. What stood there before the episode is left out. */
private fun RevealedWorld.arrivals(): List<Item> {
    val contexts = raw.threads.keys.map { OpContext.InThread(it) } + raw.timelines.keys
    return contexts.flatMap { rowsInHand(it) }.filter { it.seq >= FIRST_LIVE }
}

/** Its own last line, or the first scene in another place on a road that does not have that line. */
private fun StreamDef.endAfter(
    open: Item,
    rows: List<Item>,
    lines: Map<StoryLine, Item>,
): Item? {
    val scenes = rows.filterIsInstance<Item.SceneHeader>()
    val place = scenes.lastOrNull { it.seq < open.seq }?.place
    val left = scenes.firstOrNull { it.seq > open.seq && it.place != place }
    return listOfNotNull(end?.let(lines::get), left).minByOrNull { it.seq }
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
private fun SessionState.arriving(line: (Int) -> StoryLine?): Pair<StoryLine, Item>? {
    val beats = director.threadBeats?.released ?: director.scene?.partialBeats
    if (beats.isNullOrEmpty() || director.revealed != view.revealed) return null
    val seq = view.revealed.inc()
    return line(seq)?.let { it to Item.Narration(seq, null, beats) }
}

private fun StreamDef.live(
    lines: Map<StoryLine, Item>,
    arriving: Pair<StoryLine, Item>?,
    words: StreamWords,
): StreamState.Live {
    val spoken = if (arriving == null) lines else lines + arriving
    val caption = captions.mapNotNull(spoken::get).maxByOrNull { it.seq }
    val beats = (caption as? Item.Narration)?.beats ?: persistentListOf()
    return StreamState.Live(
        open,
        app,
        viewers =
            (captions + open)
                .mapNotNull(spoken::get)
                .sortedBy { it.seq }
                .flatMap(Item::words)
                .mapNotNull(words::countIn)
                .lastOrNull(),
        caption = beats,
        reactions = beats.mapNotNull(words::symbolsIn).lastOrNull(),
        effect = effects.filter { it.at in lines }.maxByOrNull { lines.getValue(it.at).seq }?.show,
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
