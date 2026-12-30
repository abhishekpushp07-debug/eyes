package studio.apps.social.reel

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmWords
import studio.script.model.story.MomentMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class ReelPagerTest {
    private var now = 0L
    private val mark = MomentMark(10, 20, "A watch on the wrist", AssetId("watch"))
    private val films = List(31) { film("clip$it") }

    private fun film(id: String) =
        FilmDef(
            AssetId(id),
            FilmSize(100, 25, 720, 1280),
            FilmStills(AssetId("poster"), FilmStrip(AssetId("sheet"), 5, 4)),
            FilmWords(listOf(mark)),
        )

    @Test
    fun thirtySwipesNeverHoldMorePicturesThanThePhoneAllows() {
        for (allowed in 0..2) {
            val video = FakeVideoEngine({ now }, allowed)
            val deck = ReelDeck(video, films)
            for (page in 0..29) {
                deck.rest(page, starts = true)
                val open = ClipRole.entries.mapNotNull(video::at)
                open.forEach { it.attach() }
                assertTrue(open.size <= maxOf(1, allowed), "$allowed allowed, ${open.size} open on page $page")
                assertEquals(minOf(open.size, allowed), open.count { it.live.value }, "$allowed allowed, page $page")
                assertEquals(PlaybackState.Playing, assertNotNull(deck.at(page)).state.value)
                now += 40
            }
            deck.leave()
            assertTrue(ClipRole.entries.all { video.at(it) == null }, "$allowed allowed: something is still open")
        }
    }

    @Test
    fun whereTwoMayMoveTheNextOneWaitsReadyAndIsTheOneThatPlaysThen() {
        val deck = ReelDeck(FakeVideoEngine({ now }, 2), films)
        deck.rest(0, starts = true)
        val waiting = assertNotNull(deck.at(1))
        assertEquals(PlaybackState.Ready, waiting.state.value)
        now += 400
        assertEquals(0, waiting.frame(), "it waits on its first frame")
        deck.rest(1, starts = true)
        assertSame(waiting, deck.at(1), "no second opening, so no gap")
        assertEquals(PlaybackState.Playing, waiting.state.value)
        assertNull(deck.at(0))
    }

    @Test
    fun withOneDecoderTheNextOneIsItsPoster() {
        val deck = ReelDeck(FakeVideoEngine({ now }, 1), films)
        deck.rest(0, starts = true)
        assertNull(deck.at(1))
    }

    @Test
    fun aReelWithoutAClipClosesTheOneBeforeAndTheLastPageHasNoNext() {
        val video = FakeVideoEngine({ now }, 2)
        val deck = ReelDeck(video, listOf(films[0], null, films[2]))
        deck.rest(0, starts = true)
        deck.rest(1, starts = true)
        assertNull(video.at(ClipRole.MAIN), "nothing is heard from a page that is gone")
        deck.rest(2, starts = false)
        assertNull(video.at(ClipRole.NEXT))
        assertEquals(PlaybackState.Ready, assertNotNull(deck.at(2)).state.value, "it does not start by itself")
    }

    @Test
    fun theHandFindsTheSameFrameWithAPlayerAndWithout() {
        val playing = FakeVideoEngine({ now }).open(refOf(films[0]))
        val broken = FakeVideoEngine({ now }).open(refOf(films[0])).also { it.fail("no file") }
        for (clip in listOf(playing, broken, null)) {
            val hand = ReelHand(films[0], clip)
            assertNull(hand.sharp())
            hand.to(9)
            hand.step(1)
            assertEquals(listOf<Any?>(10, mark.still, mark.text), listOf(hand.at, hand.sharp(), hand.seen()))
            hand.step(-50)
            assertEquals(0, hand.at)
            hand.to(5_000)
            assertEquals(99, hand.at)
        }
    }

    @Test
    fun itPlaysOnceStandsOnItsLastPictureAndBeginsAgainWhenAsked() {
        val clip = FakeVideoEngine({ now }).open(refOf(films[0]))
        val hand = ReelHand(films[0], clip)
        hand.go()
        now += 1_000
        hand.read()
        assertEquals(25, hand.at)
        now += 1_000
        hand.hold()
        assertEquals(50, hand.at, "where the clip stood, not where it was last looked at")
        now += 1_000
        hand.read()
        assertEquals(50, hand.at, "held is held")
        hand.go()
        now += 60_000
        hand.read()
        assertEquals(99, hand.at)
        assertEquals(PlaybackState.Ended, clip.state.value)
        hand.go()
        hand.read()
        assertEquals(0, hand.at)
    }

    private fun refOf(film: FilmDef) =
        ClipRef(film.id, hasSmall = true, hasLarge = false, film.size.frames, film.size.fps)
}
