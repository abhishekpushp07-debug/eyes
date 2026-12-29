package studio.engine.social

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.StreamState
import studio.engine.session.broadcast
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.AppId
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.StreamWords
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine

/** The broadcast on [app] and what people write into it, from its opening to its end. */
internal fun SessionState.room(app: AppId): Social.RoomView {
    val pack = view.pack ?: return Social.RoomView()
    val streams =
        StreamTable.TABLE
            .of(pack)
            ?.stream
            .orEmpty()
            .filter { it.app == app }
    val on =
        broadcast(streams, StreamWords()) { seq -> view.line(seq) ?: arriving(pack, streams) }
            ?: return Social.RoomView()
    val source = feedSource(app, Social.Past.None)
    val from = on.open.seq
    val until = on.end?.seq ?: view.revealed
    val said = source.lines.filter { it.item is Item.Bubble && it.place.seq in from..until }
    val name =
        said
            .lastOrNull()
            ?.let { line ->
                view.raw.cast.threads
                    .find { it.id == line.place.thread }
            }?.title
    return Social.RoomView(
        state = on.state,
        name = name.orEmpty(),
        endedAt = on.end?.storyTime.takeIf { on.state is StreamState.Ended },
        said = said.map { source.shown(it, it.item as Item.Bubble) }.toPersistentList(),
    )
}

private fun RevealedWorld.line(seq: Int): StoryLine? =
    pcOf(seq)?.let { StoryLine(raw.episode.season, raw.episode.episode, it) }

/** Which caption has begun is seen from the beats that stand on the screen already. No line that is still to come is looked up. */
private fun SessionState.arriving(
    pack: EpisodePack,
    streams: List<StreamDef>,
): StoryLine? {
    val shown = director.threadBeats?.released ?: director.scene?.partialBeats
    if (shown.isNullOrEmpty()) return null
    return streams.flatMap { it.captions }.firstOrNull { line ->
        val beats = (pack.ops.getOrNull(line.pc) as? Op.Narrate)?.beats.orEmpty()
        view.playedAt(line.pc) == null && beats.take(shown.size) == shown.toList()
    }
}
