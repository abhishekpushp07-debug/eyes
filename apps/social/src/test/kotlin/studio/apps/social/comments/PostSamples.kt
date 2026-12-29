package studio.apps.social.comments

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.feed.Change
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.Person
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.Signed
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp

/** Invented comments, one for each state. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object PostSamples {
    const val WORDS = "And the light in the stairs?"
    const val BEFORE = "And the light?"
    private val edited = Change("23:52", before = BEFORE)
    private val gone = Change("00:14", "Today")
    private val ben = Signed(Person("ben", "Ben"), "23:49")

    val plain = CommentFace("plain", ben, WORDS, take = Take.KEEP)
    val states: PersistentList<CommentFace> =
        persistentListOf(
            plain,
            plain.copy(id = "edited", print = SmallPrint(edited = edited)),
            plain.copy(id = "gone", print = SmallPrint(gone = gone), take = null),
            plain.copy(id = "kept", print = SmallPrint(kept = true), take = Take.GIVE_BACK),
            plain.copy(id = "edited, kept", print = SmallPrint(edited = edited, kept = true)),
            plain.copy(id = "gone, kept", print = SmallPrint(gone = gone, kept = true), take = Take.GIVE_BACK),
        )
    val post: PostFace =
        PostFace(
            "tea",
            Stamp("Yesterday", "23:47"),
            FeedSamples.ann,
            Said("Home the whole evening. Tea, a book, nobody.", FeedSamples.table),
            SmallPrint(12, 5, edited = Change("23:52", before = "Home the whole evening.")),
        )

    fun talk(today: String): PersistentList<CommentFace> =
        persistentListOf(
            plain,
            CommentFace(
                "ask",
                Signed(Person("kabir", "Kabir"), "23:51"),
                "Who took the picture?",
                states[1].print,
                Take.KEEP,
            ),
            states[2].copy(by = Signed(FeedSamples.mira, "23:55"), print = SmallPrint(gone = Change("00:14", today))),
            states[3].copy(by = Signed(FeedSamples.ann, "23:58")),
        )
}
