package studio.apps.social.feed

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.story.StoryLife
import studio.engine.social.Social
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.SysEvent
import studio.script.model.story.Reel
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class FacesTest {
    private val ann = ContactId("ann")
    private val cast = Cast(listOf(Contact(ann, "Ann Verghese", avatar = AssetId("ann-face"))))
    private val art =
        mapOf("tea" to AssetRef("tea", "photo", false, "16:9", picture = PictureMetadata("A cup of tea", emptyList())))
    private val faces = Faces(cast, Words.of("en"), { art[it.value] }) { it == "s1" }

    private fun at(
        day: Int,
        minute: Int,
    ) = StoryInstant(StoryDate(2030, 3, day), StoryClock(minute))

    private fun line(
        seq: Int,
        body: Body?,
        minute: StoryInstant? = at(14, 1_427),
        change: Social.Change? = null,
        kept: Boolean = false,
    ) = Social.Line(PlayerPin(ThreadId("ann"), seq, 1), ann, minute, body, kept, change)

    private fun post(
        line: Social.Line,
        vararg comments: Social.Line,
        reel: Reel? = null,
    ) = Social.PostView(
        "home",
        line,
        12,
        reel,
        comments.map { Social.CommentView("c", it) }.fold(persistentListOf()) { all, one -> all.adding(one) },
    )

    private fun face(
        post: Social.PostView,
        today: Int = 14,
    ) = faces.post(post, StoryDate(2030, 3, today))

    @Test
    fun aPostHasItsDayItsMinuteItsPictureAndWhatStandsUnderIt() {
        val gone = Social.Change(at(14, 1_430), gone = true)
        val photo = Body.Media("photo", caption = "Home all evening", assets = listOf(AssetId("tea")))
        val face = face(post(line(2, photo), line(3, Body.Text("Sure")), line(4, null, change = gone)))
        assertEquals(Stamp("Today", "23:47"), face.stamp)
        assertEquals(Person("ann", "Ann Verghese", AssetId("ann-face")), face.from)
        assertEquals(Said("Home all evening", Picture(AssetId("tea"), 16f / 9, "A cup of tea")), face.said)
        assertEquals(SmallPrint(likes = 12, comments = 1), face.print)
    }

    /** The chats show four dots for this contact, so the feed may not tell his number. */
    @Test
    fun aMaskedNumberStaysMaskedAndHasNoFace() {
        val hidden = Contact(ann, "+91 90000 00000", avatar = AssetId("ann-face"), kind = ContactKind.UNKNOWN_NUMBER)
        for (cast in listOf(Cast(listOf(hidden)), Cast(emptyList()))) {
            val faces = Faces(cast, Words.of("en"), { art[it.value] }) { false }
            assertEquals(Person("ann", "••••"), faces.post(post(line(2, Body.Text("Who am I"))), null).from)
        }
    }

    @Test
    fun theDayIsSpokenAsInAChat() {
        val post = post(line(2, Body.Text("Home")))
        assertEquals(listOf("Today", "Yesterday", "14 Mar 2030"), listOf(14, 15, 16).map { face(post, it).stamp.day })
        assertEquals(Stamp("", ""), face(post(line(2, Body.Text("Home"), minute = null))).stamp)
    }

    @Test
    fun aChangeNamesItsDayOnlyWhenItIsAnother() {
        fun print(change: Social.Change) = face(post(line(2, Body.Text("Home"), change = change)), 15).print
        assertEquals(Change("23:52"), print(Social.Change(at(14, 1_432), gone = false)).edited)
        val gone = print(Social.Change(at(15, 8), gone = true))
        assertEquals(Change("00:08", "Today"), gone.gone)
        assertNull(gone.edited)
    }

    @Test
    fun aReelShowsItsPosterAndItsWordsUntilItIsTakenDown() {
        val at = StoryLine(SeasonId("winter"), 1, 4)
        val reel = Reel("cart", at, AssetId("cart-clip"), AssetId("cart-poster"), "The cart rolls past")
        val clip = Body.Media("video", seconds = 65)
        val said = face(post(line(5, clip), reel = reel)).said
        assertEquals(Said("", Picture(AssetId("cart-poster"), 1f, "The cart rolls past"), "1:05"), said)
        assertEquals(Said(""), face(post(line(5, null), reel = reel)).said)
    }

    @Test
    fun aLineThatNobodyPostedKeepsItsPlaceAndASilentOneHasNone() {
        val told = Item.Narration(3, at(14, 1_427), listOf("Two hours.", "Nobody answers."))
        val pills = listOf("page.private", "silent").mapIndexed { n, kind -> Item.Pill(4 + n, null, SysEvent(kind)) }
        val notes = (listOf(told) + pills).map { Social.Note(PlayerPin(ThreadId("ann"), it.seq, 1), it) }
        val feed = Social.Feed(at(14, 1_430), notes.toPersistentList(), persistentListOf(), persistentListOf())
        val words = { item: Item -> (item as Item.Pill).event.kind.takeIf { it != "silent" } }
        val rows = Faces(cast, Words.of("en"), { null }, words) { false }.feed("Square", feed).entries
        val expected =
            listOf(
                NoteFace("1/ann/3", Stamp("Today", "23:47"), "Two hours. Nobody answers."),
                NoteFace("1/ann/4", Stamp("", ""), "page.private"),
            )
        assertEquals(expected, rows.toList())
    }

    @Test
    fun aStoryKnowsWhetherItWasOpened() {
        fun card(
            seq: Int,
            left: Int,
            body: Body?,
        ) = faces
            .feed(
                "Square",
                Social.Feed(
                    at(15, 480),
                    persistentListOf(),
                    persistentListOf(
                        Social.StoryView(
                            "s$seq",
                            line(seq, body),
                            at(15, 490),
                            left,
                            600,
                            persistentListOf(),
                            persistentListOf(),
                        ),
                    ),
                    persistentListOf(),
                ),
            ).stories
            .single()
        val open = card(1, 10, Body.Text("Never sleeping again"))
        assertEquals("Never sleeping again", open.words)
        assertEquals(StoryLife(10, 600, "this morning, 08:10", seen = true), open.life)
        assertEquals(StoryLife(0, 600, "this morning, 08:10"), card(2, 0, null).life)
        assertEquals("", card(2, 0, null).words)
    }
}
