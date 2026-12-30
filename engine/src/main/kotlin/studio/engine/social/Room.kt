package studio.engine.social

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.StreamState
import studio.engine.session.broadcast
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.AppId
import studio.script.model.StreamTable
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
        broadcast(streams) { seq -> (if (seq > view.revealed) view.arriving else view.pcOf(seq))?.let(view::line) }
            ?: return Social.RoomView()
    val source = view.feedSource(app, Social.Past.None)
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
        clip = on.stream.clip.takeIf { on.state is StreamState.Live },
    )
}

private fun RevealedWorld.line(pc: Int) = StoryLine(raw.episode.season, raw.episode.episode, pc)
