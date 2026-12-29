package studio.media.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Frames and milliseconds of made-up films.
internal class StudioVideoTest {
    private var now = 0L
    private val decks = TestDecks { now }
    private val voice = TestVoice()
    private val log = mutableListOf<String>()
    private val engine = StudioVideo(1, VideoHost(decks, voice, { now }, log::add))

    private fun film(id: String) = ClipRef(AssetId(id), hasSmall = true, hasLarge = false, frameCount = 240, fps = 24)

    private fun open(
        id: String,
        role: ClipRole = ClipRole.MAIN,
    ) = engine.open(film(id), role).let { checkNotNull(engine.at(role)) }.apply { window(null) }

    @Test
    fun aDecoderIsGivenBackBeforeTheNextIsAskedFor() {
        decks.allowed = 1
        open("yard").play()
        now += 1_000
        open("gate")
        assertEquals(listOf("load yard 0", "release yard", "load gate 0"), decks.story)
    }

    @Test
    fun permitsAreTakenFromTheLeastImportantAndReturnToTheFrameOfNow() {
        engine.permit(3)
        val films = ClipRole.entries.map { open(it.name.lowercase(), it).apply { play() } }
        now += 1_000
        decks.story.clear()
        engine.permit(0)
        assertEquals(listOf("release next", "release second", "release main"), decks.story)
        assertTrue(films.none { it.live.value } && films.all { it.state.value == PlaybackState.Playing })
        now += 1_000
        decks.story.clear()
        engine.permit(1)
        assertEquals(listOf("load main 48"), decks.story)
        now += 1_000
        assertEquals(listOf(72, 72, 72), films.map { it.frame() })
        assertEquals(listOf(true, false, false), films.map { it.live.value })
    }

    @Test
    fun fromTheKitchenBackToTheFrameHeLeft() {
        val film = open("yard").apply { play() }
        now += 2_000
        engine.foreground(false)
        assertTrue(decks.live.isEmpty() && decks.trims == 1)
        assertNull(voice.pause)
        film.play()
        now += 600_000
        engine.foreground(true)
        now += 5_000
        assertEquals(PlaybackState.Paused(48), film.state.value)
        assertEquals("load yard 48", decks.story.last())
        assertTrue(film.live.value)
        film.play()
        now += 1_000
        assertEquals(72, film.frame())
    }

    @Test
    fun aPieceThatComesWhileHeIsAwayWaitsForHim() {
        engine.sequence(film("speaks")).play()
        val call = checkNotNull(engine.at(ClipRole.MAIN))
        now += 10_000
        engine.foreground(false)
        assertEquals(PlaybackState.Ended, call.state.value)
        call.next(film("goes"))
        now += 5_000
        engine.foreground(true)
        now += 5_000
        assertEquals(PlaybackState.Paused(0), call.state.value)
        assertEquals(AssetId("goes"), call.current.value)
    }

    @Test
    fun aDecoderThatFailsLeavesStillsAndIsTriedOnceForEachPressOfPlay() {
        val film = open("yard").apply { play() }
        repeat(2) { press ->
            now += 1_000
            checkNotNull(decks.of(film)).events.lost("CODEC")
            film.lost("CODEC")
            assertFalse(film.live.value)
            now += 1_000
            film.seekTo(film.frame())
            engine.share()
            assertTrue(decks.live.isEmpty())
            assertEquals(PlaybackState.Playing, film.state.value)
            assertEquals(48 * (press + 1), film.frame())
            assertEquals(press + 1, log.size)
            film.pause()
            film.play()
            assertTrue(film.live.value)
        }
    }

    @Test
    fun whenMemoryIsShortTheFilmGoesOnAsStillsUntilHePressesPlay() {
        val film = open("yard").apply { play() }
        now += 1_000
        engine.pressure()
        now += 1_000
        engine.permit(2)
        assertTrue(decks.live.isEmpty() && log.isEmpty())
        assertEquals(48, film.frame())
        film.play()
        assertTrue(film.live.value)
        assertEquals(48, film.frame())
    }

    @Test
    fun onlyTheMainFilmIsHeardAndANoteStopsIt() {
        engine.permit(2)
        val main = open("yard").apply { play() }
        val second = open("gate", ClipRole.SECOND).apply { play() }
        assertTrue(checkNotNull(decks.of(main)).audible)
        assertFalse(checkNotNull(decks.of(second)).audible)
        voice.volume(0.5f)
        assertEquals(0.5f, decks.of(main)?.gain)
        now += 1_000
        voice.note()
        assertEquals(PlaybackState.Paused(24), main.state.value)
        assertEquals(PlaybackState.Playing, second.state.value)
        main.play()
        now += 9_000
        main.frame()
        assertEquals(PlaybackState.Ended, main.state.value)
        assertNull(voice.pause)
        voice.free = false
        main.play()
        assertEquals(0f, decks.of(main)?.gain)
        assertEquals(PlaybackState.Playing, main.state.value)
    }

    @Test
    fun theFilmThatWaitsIsHeardOnceItIsTheMainOne() {
        engine.permit(2)
        open("yard").play()
        val waiting = open("gate", ClipRole.NEXT)
        val deck = checkNotNull(decks.of(waiting))
        assertFalse(deck.audible)
        engine.open(film("gate")).play()
        assertTrue(deck.audible && decks.of(waiting) === deck)
        assertEquals(1, decks.live.size)
    }

    @Test
    fun aSlowFirstPictureDoesNotCostTheBeginning() {
        decks.slow = true
        val film = open("yard").apply { play() }
        now += 700
        assertEquals(PlaybackState.Playing, film.state.value)
        assertFalse(film.live.value)
        assertEquals(16, film.frame())
        checkNotNull(decks.of(film)).sim.picture(0)
        assertTrue(film.live.value)
        assertEquals(0, film.frame())
        now += 500
        assertEquals(12, film.frame())
    }

    @Test
    fun whatHeSawWhenHeLiftedHisFingerIsWhatStands() {
        val film = open("yard").apply { play() }
        now += 1_000
        checkNotNull(decks.of(film)).early = 1
        film.pause()
        assertEquals(PlaybackState.Paused(25), film.state.value)
        assertEquals(listOf("load yard 0"), decks.story)
        // One more frame slipped out behind the pause: the picture goes back to the number, not the other way round.
        film.shown(26)
        assertEquals("seek yard 25", decks.story.last())
        assertEquals(25, film.frame())
    }

    @Test
    fun ofFiftySeeksInOneDragTheLastStandsOnItsFrame() {
        val film = open("yard")
        val deck = checkNotNull(decks.of(film)).apply { lazy = true }
        for (move in 1..50) {
            now += 8
            film.seekTo(move * 4)
            assertEquals(move * 4, film.frame())
            if (move % 7 == 0) deck.answer()
        }
        deck.answer()
        deck.answer()
        assertEquals("seek yard 200", decks.story.last())
        assertEquals(200, deck.shown)
        assertEquals(PlaybackState.Paused(200), film.state.value)
        val asked = decks.story.size
        assertTrue(asked in 8..11, "$asked")
        // The picture is right already: nothing more is asked for, and the film plays on from there.
        film.seekTo(200)
        assertEquals(asked, decks.story.size)
        film.play()
        now += 1_000
        assertEquals(224, film.frame())
    }

    @Test
    fun playInTheMiddleOfADragStartsWhereTheFingerWas() {
        val film = open("yard")
        val deck = checkNotNull(decks.of(film)).apply { lazy = true }
        film.seekTo(10)
        film.seekTo(120)
        film.play()
        now += 50
        deck.answer()
        now += 50
        assertEquals(122, film.frame())
        deck.answer()
        now += 1_000
        assertEquals(deck.shown, film.frame())
        assertTrue(film.frame() in 144..147, "${film.frame()}")
    }

    @Test
    fun aDecoderThatNeverAnswersIsGivenUpForStills() {
        val film = open("yard").apply { play() }
        checkNotNull(decks.of(film)).lazy = true
        film.seekTo(48)
        now += 1_500
        assertEquals(84, film.frame())
        assertTrue(film.live.value)
        now += 1_000
        assertEquals(108, film.frame())
        assertFalse(film.live.value)
        assertEquals(PlaybackState.Playing, film.state.value)
        assertEquals(listOf("yard: NO_ANSWER"), log)
    }

    @Test
    fun afterAFailureTheLighterSizeIsTried() {
        val film = open("yard").apply { play() }
        checkNotNull(decks.of(film)).events.lost("CODEC")
        assertFalse("small" in decks.story)
        film.play()
        assertEquals(listOf("small", "load yard 0"), decks.story.takeLast(2))
    }

    @Test
    fun beforeAndAfterEveryChangeNoMoreAreHeldThanIsSaid() {
        ClipRole.entries.forEach { open(it.name.lowercase(), it) }
        decks.said = { engine.decoders.value }
        for (count in listOf(2, 0, 3, 1, 2, 0, 1)) {
            engine.permit(count)
            assertEquals(count, decks.live.size)
            assertEquals(count, engine.decoders.value)
        }
    }

    @Test
    fun anotherFilmThanTheOneThatWaitsIsNotTakenForIt() {
        val waits = open("gate", ClipRole.NEXT)
        val main = open("yard")
        assertEquals("yard", main.clip.assetId.value)
        assertTrue(engine.at(ClipRole.NEXT) === waits && !waits.closed)
        assertEquals("load yard 0", decks.story.last())
        assertTrue(open("gate") === waits)
        assertTrue(main.closed)
        assertNull(engine.at(ClipRole.NEXT))
    }

    @Test
    fun aDeckTooFarAheadIsBroughtBackToTheClock() {
        for ((early, stands) in listOf(2 to 26, 3 to 24, 40 to 24)) {
            val film = open("yard").apply { play() }
            now += 1_000
            checkNotNull(decks.of(film)).early = early
            film.pause()
            assertEquals(PlaybackState.Paused(stands), film.state.value)
            assertEquals(stands, decks.of(film)?.shown)
        }
    }

    @Test
    fun aFilmThatLosesItsDecoderGoesOnFromWhatWasLastSeen() {
        val slow = DriftDecks({ now }, Fault(pace = 0.5))
        val engine = StudioVideo(1, VideoHost(slow, voice, { now }, log::add))
        val film = engine.open(film("yard"))
        slow.poll()
        film.play()
        now += 2_000
        engine.permit(0)
        assertEquals(24, film.frame())
        now += 1_000
        assertEquals(48, film.frame())
    }

    @Test
    fun aFilmDuringACallIsSilentUntilPlayIsPressedAgain() {
        voice.free = false
        val film = open("yard").apply { play() }
        val deck = checkNotNull(decks.of(film))
        assertEquals(PlaybackState.Playing, film.state.value)
        assertEquals(0f, deck.gain)
        voice.free = true
        now += 1_000
        film.seekTo(100)
        now += 1_000
        assertEquals(124, film.frame())
        assertEquals(0f, deck.gain)
        film.pause()
        film.play()
        assertEquals(1f, deck.gain)
    }

    @Test
    fun whoeverAsksForThePieceBeforeTheFrameHearsTheSame() {
        for (permits in 0..1) {
            engine.permit(permits)
            val film = engine.sequence(film("yard"))
            film.next(film("street"))
            film.play()
            now += 1_000_000
            assertEquals("street", film.current.value.value, "$permits")
        }
    }

    @Test
    fun onlyBadNumbersOrNoFileAreAFailure() {
        for (bad in listOf(film("a").copy(fps = 0), film("a").copy(hasSmall = false))) {
            assertIs<PlaybackState.Failed>(engine.open(bad).state.value)
        }
        assertTrue(decks.story.isEmpty())
        val film = open("yard").apply { play() }
        checkNotNull(decks.of(film)).events.gone()
        assertEquals(PlaybackState.Failed("NO_FILE"), film.state.value)
        assertTrue(decks.live.isEmpty() && voice.pause == null)
        film.play()
        assertEquals(PlaybackState.Failed("NO_FILE"), film.state.value)
    }

    @Test
    fun whoeverHearsOfTheEndMayOpenTheNextFilmAtOnce() =
        runBlocking {
            decks.allowed = 1
            val film = open("yard").apply { play() }
            val listener =
                launch(Dispatchers.Unconfined) {
                    film.state.collect { if (it == PlaybackState.Ended) open("gate").play() }
                }
            now += 20_000
            film.play()
            assertEquals(PlaybackState.Ended, film.state.value)
            assertTrue(film.closed && !film.live.value)
            assertEquals(PlaybackState.Playing, engine.at(ClipRole.MAIN)?.state?.value)
            assertEquals(listOf("gate"), decks.live.map { it.name })
            listener.cancel()
        }

    @Test
    fun withoutADecoderAFilmIsReadyAtOnce() {
        engine.permit(0)
        assertEquals(PlaybackState.Ready, open("yard").state.value)
    }
}
