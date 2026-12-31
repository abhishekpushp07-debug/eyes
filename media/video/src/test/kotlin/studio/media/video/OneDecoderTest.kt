package studio.media.video

import android.graphics.SurfaceTexture
import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.host.rules.FilmPlayback
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two films, or three, on a phone with one decoder. It is never with one that he does not see or that cannot run. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames and milliseconds of made-up films.
internal class OneDecoderTest : VideoBench() {
    @BeforeTest
    fun one() {
        decks.allowed = 1
    }

    private fun holds(
        vararg names: String,
        why: String = "",
    ) = assertEquals(names.toList(), decks.live.map { it.name }, why)

    private fun FilmPlayback.deck() = checkNotNull(decks.of(this))

    /** The picture of that frame does not come. */
    private fun FilmPlayback.seeks() {
        deck().lazy = true
        seekTo(48)
    }

    @Test
    fun theOtherFilmMovesAsSoonAsTheFirstHasLostItsWindow() {
        val doing =
            mapOf<String, FilmPlayback.() -> Unit>(
                "stands" to {},
                "runs" to { play() },
                "was stopped" to {
                    play()
                    now += 1_000
                    pause()
                },
                "is on its way" to { seeks() },
                "is over" to {
                    play()
                    now += 20_000
                },
            )
        for (slow in listOf(false, true)) {
            for ((what, act) in doing) {
                val why = "$what, slow $slow"
                decks.slow = slow
                val film = open("yard").apply(act)
                decks.slow = false
                val other = open("gate", ClipRole.SECOND)
                holds("yard", why = why)
                film.detach()
                holds("gate", why = why)
                assertTrue(other.live.value && !film.live.value, why)
                film.window(null)
                holds("yard", why = why)
                assertTrue(film.live.value && !other.live.value, why)
            }
        }
    }

    @Test
    fun whateverHeDoesToAFilmWithoutAWindowItAsksForNone() {
        val film = open("yard").apply { detach() }
        decks.story.clear()
        val doing =
            mapOf(
                "play" to { film.play() },
                "seek" to { film.seekTo(48) },
                "pause" to { film.pause() },
                "step" to { film.step(1) },
                "next" to { film.next(film("street")) },
                "permit" to { engine.permit(0).also { engine.permit(1) } },
                "background" to { engine.foreground(false).also { engine.foreground(true) } },
                "pressure" to { engine.pressure() },
                "play again" to { film.play() },
            )
        for ((what, act) in doing) {
            act()
            assertEquals(emptyList(), decks.story, what)
        }
        film.window(null)
        holds("yard")
    }

    /** From page to page the new window comes before the old one goes, and the old one may say so twice. */
    @Test
    fun ofSeveralWindowsInARowOnlyTheLastTakesTheDecoderWithIt() {
        val (first, second, third) = List(3) { Surface(SurfaceTexture(it)) }
        val film = open("yard")
        val other = open("gate", ClipRole.SECOND)
        film.attach(first)
        film.attach(second)
        repeat(2) { film.detach(first) }
        film.attach(third)
        film.detach(second)
        holds("yard")
        assertTrue(film.live.value)
        repeat(2) { film.detach(third) }
        holds("gate")
        film.attach(first)
        holds("yard")
        film.detach(third)
        holds("yard")
        film.detach()
        assertTrue(other.live.value)
    }

    @Test
    fun whenTheDecoderFailsTheOtherFilmHasItUntilHePressesPlay() {
        val ways =
            listOf<FilmPlayback.() -> Unit>({ deck().events.lost("CODEC") }, {
                seeks()
                now += 2_100
                frame()
            })
        for (fails in ways) {
            val film = open("yard").apply { play() }
            val other = open("gate", ClipRole.SECOND)
            film.fails()
            holds("gate")
            assertEquals(PlaybackState.Playing, film.state.value)
            other.deck().events.lost("CODEC")
            holds()
            film.play()
            holds("yard")
            assertFalse(other.live.value)
        }
    }

    @Test
    fun aFilmThatCannotRunLeavesItToTheOther() {
        val other = open("gate", ClipRole.SECOND)
        open("yard").deck().events.gone()
        holds("gate")
        open("yard").next(film("street").copy(fps = 0))
        holds("gate")
        engine.open(film("yard").copy(frameCount = 0))
        holds("gate")
        assertTrue(other.live.value)
    }

    @Test
    fun whoeverIsTiredOrLeavesPassesItToNobodyOnTheWay() {
        for (all in listOf(engine::pressure, engine::close)) {
            ClipRole.entries.forEach { open(it.name.lowercase(), it) }
            decks.story.clear()
            all()
            assertEquals(listOf("release main"), decks.story)
        }
    }

    /** The next film closes it, then its page, and its window goes last of all. */
    @Test
    fun aFilmThatIsClosedTwiceTakesNothingFromTheOneAfterIt() {
        val window = Surface(SurfaceTexture(0))
        val film = open("yard").apply { attach(window) }
        val after = open("street").apply { play() }
        decks.story.clear()
        repeat(2) { film.close() }
        film.detach(window)
        film.attach(window)
        film.play()
        film.fail("late")
        assertEquals(emptyList(), decks.story)
        holds("street")
        assertEquals(PlaybackState.Playing, after.state.value)
    }

    /** It is over, but nobody has looked. Whoever takes the decoder finds out, and the listener opens the next film. */
    @Test
    fun whoeverHearsOfTheEndWhileTheDecoderIsTakenOpensTheNextWithinTheLimit() {
        val ways =
            listOf<Pair<Int, FilmPlayback.() -> Unit>>(
                1 to { detach() },
                1 to { close() },
                1 to { deck().events.lost("CODEC") },
                0 to { engine.permit(0) },
                0 to { engine.foreground(false) },
            )
        ways.forEachIndexed { number, (left, takes) ->
            val scope = CoroutineScope(Dispatchers.Unconfined)
            val film = open("yard").apply { play() }
            open("gate", ClipRole.SECOND)
            scope.launch { film.state.collect { if (it == PlaybackState.Ended) open("street") } }
            now += 20_000
            film.takes()
            assertTrue(film.closed, "$number")
            assertEquals(List(left) { "street" }, decks.live.map { it.name }, "$number")
            scope.cancel()
            engine.foreground(true)
            engine.permit(1)
        }
    }

    @Test
    fun aFilmThatIsOpenedWhileOneIsTakenAwayDoesNotGetIt() {
        decks.allowed = 2
        engine.permit(2)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        open("yard").play()
        val other = open("gate", ClipRole.SECOND).apply { play() }
        scope.launch { other.state.collect { if (it == PlaybackState.Ended) open("street", ClipRole.SECOND) } }
        now += 20_000
        engine.permit(1)
        assertTrue(other.closed)
        holds("yard")
        scope.cancel()
    }
}
