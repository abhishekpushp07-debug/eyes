package studio.engine.session

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.phone.rowsInHand
import studio.engine.social.isDue
import studio.engine.social.isOfThisPhone
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.AppId
import studio.script.model.StreamDef
import studio.script.model.StreamEffect
import studio.script.model.ir.OpContext
import studio.script.model.story.StoryLine

/** What a broadcast shows at this moment. It says only what revealed lines say, so a replay gives the same. */
public sealed interface StreamState {
    public data object None : StreamState

    /** [viewers] is the last number that was told. [caption] holds the beats on screen, [reactions] belong to it. */
    @Suppress("LongParameterList")
    public data class Live(
        val open: StoryLine,
        val app: AppId,
        val viewers: Long?,
        val caption: ImmutableList<String>,
        val reactions: String?,
        val effect: StreamEffect?,
    ) : StreamState

    /** The player is told that it is over. After a while there is nothing, and at no later minute does it come back. */
    public data class Ended(
        val open: StoryLine,
    ) : StreamState
}

/**
 * The broadcast that was opened last on the phone in hand. [line] names the operation behind a sequence. It is asked for
 * one sequence that is not revealed yet, the line whose first beats are on screen, and nothing but these beats is used.
 */
internal fun SessionState.stream(
    streams: List<StreamDef>,
    line: (seq: Int) -> StoryLine?,
): StreamState = broadcast(streams, line)?.state ?: StreamState.None

/** The same with its first and its last line, for whoever shows what was said in between. */
internal class Broadcast(
    val stream: StreamDef,
    val state: StreamState,
    val open: Item,
    val end: Item?,
)

internal fun SessionState.broadcast(
    streams: List<StreamDef>,
    line: (seq: Int) -> StoryLine?,
): Broadcast? {
    if (streams.isEmpty()) return null
    val rows = arrivals()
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
            else -> stream.live(lines, arriving(line))
        }
    return Broadcast(stream, state, open, end)
}

/**
 * Every line that the phone in hand has at this minute, wherever it stands. A scene is of the phone he held in it. What it
 * got later that evening is not there yet.
 */
private fun SessionState.arrivals(): List<Item> {
    val said =
        view.raw.threads.keys
            .flatMap { view.rowsInHand(OpContext.InThread(it)) }
    val others =
        view.raw.timelines.keys
            .flatMap { view.items(it) }
            .filter(::isOfThisPhone)
    return (said + others).filter { view.isDue(it) }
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

/**
 * Compared line by line and not with the clock of now, so a clock that is set back on the phone in hand does not bring the
 * end back. Another phone in between does: the first one comes back at its own minute, [arrivals] has nothing on it that is
 * still to come, and a broadcast that had ended is on there again.
 */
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
): StreamState.Live {
    val spoken = if (arriving == null) lines else lines + arriving
    val caption = captions.filter(spoken::containsKey).maxByOrNull { spoken.getValue(it).seq }
    val told =
        counts
            .filter { count -> spoken[count.at]?.shows(count.beat) == true }
            .sortedWith(compareBy({ spoken.getValue(it.at).seq }, { it.beat }))
    return StreamState.Live(
        open,
        app,
        viewers = told.mapNotNull { it.viewers }.lastOrNull(),
        caption = (caption?.let(spoken::get) as? Item.Narration)?.beats ?: persistentListOf(),
        reactions = told.filter { it.at == (caption ?: open) }.mapNotNull { it.reactions }.lastOrNull(),
        effect = effects.filter { it.at in lines }.maxByOrNull { lines.getValue(it.at).seq }?.show,
    )
}

/** Whether its beat number [beat] is on the screen. What is still to come must not betray its number. */
private fun Item.shows(beat: Int): Boolean = this !is Item.Narration || beat <= beats.size

private const val HOLD_MINUTES = 10L
