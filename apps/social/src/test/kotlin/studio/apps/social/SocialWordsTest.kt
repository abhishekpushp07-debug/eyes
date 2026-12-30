package studio.apps.social

import studio.apps.social.feed.Change
import studio.apps.social.feed.NoteFace
import studio.apps.social.feed.Person
import studio.apps.social.feed.Picture
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.apps.social.feed.clip
import studio.apps.social.feed.counts
import studio.apps.social.feed.newer
import studio.apps.social.feed.spoken
import studio.apps.social.story.StoryCard
import studio.apps.social.story.StoryLife
import studio.apps.social.story.spoken
import studio.apps.social.story.under
import studio.kernel.AssetId
import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
internal class SocialWordsTest {
    private val words = SocialWords(Words.of(ENGLISH))

    @Test
    fun aStorySaysHowLongItStaysAndAnEmptyRingWhenItEnded() {
        assertEquals("Story by Ann. 3 hours left.", words.spoken(card(239)))
        assertEquals("Story by Ann, seen. 1 hour left.", words.spoken(card(60, seen = true)))
        assertEquals("Story by Ann. 59 min left.", words.spoken(card(59)))
        assertEquals("Story by Ann. 1 min left.", words.spoken(card(1)))
        assertEquals("Ann’s story ended at 08:10.", words.spoken(card(0, seen = true)))
        val down = StoryCard("a", "Ann", StoryLife(0, 1440, "08:10", gone = true))
        assertEquals("Ann’s story was taken down at 08:10.", words.spoken(down))
        assertEquals("Story by Ann, kept.", words.spoken(down.copy(life = down.life.copy(kept = true))))
    }

    @Test
    fun onlyAStoryThatWillBeLostHasALastHour() {
        assertTrue(StoryLife(40, 1_440, "08:10").last)
        assertFalse(StoryLife(40, 1_440, "08:10", kept = true).last)
        assertFalse(StoryLife(0, 1_440, "08:10").last)
    }

    @Test
    fun aKeptStoryIsKeptBeforeItsEndAndAfter() {
        assertEquals("Story by Ann, kept.", words.spoken(card(10, kept = true)))
        assertEquals("Story by Ann, kept.", words.spoken(card(0, kept = true)))
        assertEquals("Kept", words.under(card(0, kept = true).life))
        assertEquals("", words.under(card(0).life))
    }

    @Test
    fun smallPrintStatesOnlyWhatIsKnown() {
        assertEquals("", words.counts(SmallPrint()))
        assertEquals("0 likes", words.counts(SmallPrint(likes = 0)))
        assertEquals("1 like · 1 comment", words.counts(SmallPrint(likes = 1, comments = 1)))
        assertEquals("3 comments", words.counts(SmallPrint(comments = 3)))
    }

    @Test
    fun aPostIsReadInTheOrderOfTheEye() {
        val post = PostFace("a", Stamp("", "23:47"), Person("ann", "Ann"), Said("At home."))
        assertEquals("Ann, 23:47. At home.", words.spoken(post))
        val edited = post.copy(print = SmallPrint(12, 3, edited = Change("23:52")))
        assertEquals("Ann, 23:47. At home. 12 likes. 3 comments. Edited at 23:52", words.spoken(edited))
        val gone = post.copy(said = Said(""), print = SmallPrint(gone = Change("00:14", "Friday")))
        assertEquals("Ann, 23:47. Taken down at 00:14 · Friday", words.spoken(gone))
    }

    @Test
    fun whatNobodyKnowsIsNotSaid() {
        assertEquals("Clip · 0:14", words.clip("0:14"))
        assertEquals("Clip", words.clip(""))
        assertEquals("2 newer posts", words.newer(2))
        assertEquals("Something newer", words.newer(0))
        assertEquals("Picture", words.spoken(Picture(AssetId("a"), 1f, "")))
        val note = NoteFace("n", Stamp("", "09:00"), "Ann made her page private.")
        assertEquals("09:00. Ann made her page private.", words.spoken(note))
        assertEquals("Ann made her page private.", words.spoken(note.copy(stamp = Stamp("", ""))))
    }

    /** A sentence that brings its own end gets no second one. In Hindi that end is a danda. */
    @Test
    fun aSentenceThatHasEndedIsNotEndedAgain() {
        val hindi = SocialWords(Words.of(HINDI))
        assertEquals("दुकान बंद है। चाबी वहीं है", hindi.spoken("दुकान बंद है।", "चाबी वहीं है"))
        assertEquals("दुकान बंद है। चाबी वहीं है", hindi.spoken("दुकान बंद है", "चाबी वहीं है"))
        for (end in ".!?…") assertEquals("Shut$end Come at nine", words.spoken("Shut$end", "Come at nine"))
        assertEquals("Shut. Come at nine", words.spoken("Shut", "Come at nine"))
    }

    private fun card(
        left: Int,
        seen: Boolean = false,
        kept: Boolean = false,
    ) = StoryCard("a", "Ann", StoryLife(left, 1440, "08:10", seen, kept))
}
