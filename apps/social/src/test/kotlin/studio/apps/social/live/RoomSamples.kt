package studio.apps.social.live

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.comments.CommentFace
import studio.apps.social.comments.Take
import studio.apps.social.feed.Person
import studio.apps.social.feed.Signed

/** Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object RoomSamples {
    private val written =
        listOf(
            Triple("Ben", "23:31", "louder"),
            Triple("Kabir", "23:31", "who is behind you"),
            Triple("Mira", "23:32", "turn the lamp a little, there is a second key on that ring"),
            Triple("Ben", "23:33", "I know that ring"),
        )
    val said: PersistentList<CommentFace> =
        written
            .mapIndexed { n, (who, minute, words) ->
                CommentFace("$n", Signed(Person(who, who), minute), words, take = Take.KEEP)
            }.toPersistentList()
    val beats = persistentListOf("Ann holds up a key.", "“I never said that he was here.”")
    val live = RoomFace("Beam", RoomState.Live(214, beats, cheers("👏👏🔑👏👏👏")), "Ann", said)
    val ended = live.copy(state = RoomState.Ended("23:40"))
    val idle = RoomFace("Beam")
}
