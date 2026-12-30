package studio.apps.social.live

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.SocialWords
import studio.apps.social.comments.CommentFace
import studio.apps.social.comments.Take
import studio.apps.social.comments.spoken
import studio.apps.social.feed.Faces
import studio.apps.social.feed.Signed
import studio.engine.session.StreamState
import studio.engine.social.Social
import studio.kernel.Graphemes
import studio.kernel.StoryInstant
import studio.script.model.StreamEffect
import studio.script.model.words.P63Words

private const val ONE = 1

/** One sign the room threw in, and how often. */
@Immutable
internal data class Cheer(
    val sign: String,
    val times: Int,
)

@Immutable
internal sealed interface RoomState {
    data object Idle : RoomState

    /** [beats] is what the picture has shown so far, and no more. Nobody may have said how many watch. */
    @Immutable
    data class Live(
        val viewers: Long? = null,
        val beats: PersistentList<String> = persistentListOf(),
        val cheers: PersistentList<Cheer> = persistentListOf(),
        val effect: StreamEffect? = null,
    ) : RoomState

    @Immutable
    data class Ended(
        val minute: String,
    ) : RoomState
}

/** [title] is the name of the app, [name] whose room it is. [said] is what people wrote in it, the oldest first. */
@Immutable
internal data class RoomFace(
    val title: String,
    val state: RoomState = RoomState.Idle,
    val name: String = title,
    val said: PersistentList<CommentFace> = persistentListOf(),
)

/** While nobody has written, the room has the name of the app. One that ends with the evening ends at its last minute, [now]. */
internal class RoomFaces(
    private val faces: Faces,
    private val title: String,
    private val can: (Social.Line) -> Boolean,
) {
    fun of(
        room: Social.RoomView,
        now: StoryInstant?,
    ): RoomFace {
        val state =
            when (val state = room.state) {
                StreamState.None -> RoomState.Idle
                is StreamState.Live -> live(state)
                is StreamState.Ended -> RoomState.Ended(faces.clock(room.endedAt ?: now))
            }
        return RoomFace(title, state, room.name.ifEmpty { title }, room.said.map { said(it, now) }.toPersistentList())
    }

    private fun live(state: StreamState.Live) =
        RoomState.Live(
            state.viewers,
            state.caption.toPersistentList(),
            cheers(state.reactions.orEmpty()),
            state.effect,
        )

    private fun said(
        line: Social.Line,
        now: StoryInstant?,
    ): CommentFace {
        val by = Signed(faces.person(line.from), faces.clock(line.at))
        val take = if (line.kept) Take.GIVE_BACK else Take.KEEP
        val print = faces.print(line, now?.date)
        return CommentFace(line.id(), by, faces.said(line.body).words, print, take.takeIf { can(line) })
    }
}

/** The room has no other name for a line than its place. */
internal fun Social.Line.id(): String = with(place) { "${thread.value}/$seq" }

/** "👏👏🔑" is two of one sign and one of another, in the order in which they came. */
internal fun cheers(signs: String): PersistentList<Cheer> =
    generateSequence(signs) { rest -> rest.removePrefix(Graphemes.take(rest, ONE)) }
        .takeWhile(String::isNotEmpty)
        .map { Graphemes.take(it, ONE) }
        .filter(String::isNotBlank)
        .groupingBy { it }
        .eachCount()
        .map { (sign, times) -> Cheer(sign, times) }
        .toPersistentList()

internal fun SocialWords.live(state: RoomState.Live): String {
    val live = this[P63Words.STREAM_LIVE]
    val viewers = state.viewers ?: return live
    return joined(live, counted(viewers, P63Words.STREAM_WATCHING_ONE, P63Words.STREAM_WATCHING_COUNT))
}

/** What there is to see: the newest that the picture has shown, or that it is over. */
internal fun SocialWords.seen(room: RoomFace): String =
    when (val state = room.state) {
        RoomState.Idle -> ""
        is RoomState.Live -> state.beats.lastOrNull().orEmpty()
        is RoomState.Ended -> this[P63Words.STREAM_ENDED, "name" to room.name, "time" to state.minute]
    }

/** The heading over what people write says the newest of it. */
internal fun SocialWords.newest(said: List<CommentFace>): String {
    val room = this[P63Words.STREAM_ROOM]
    return said.lastOrNull()?.let { spoken(room, spoken(it)) } ?: room
}

internal fun SocialWords.spoken(cheer: Cheer): String =
    if (cheer.times == ONE) {
        this[P63Words.STREAM_A11Y_REACTION_ONE, "symbol" to cheer.sign]
    } else {
        this[P63Words.STREAM_A11Y_REACTION, "symbol" to cheer.sign, "count" to cheer.times.toString()]
    }
