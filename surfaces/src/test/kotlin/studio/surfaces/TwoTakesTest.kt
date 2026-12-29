package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.RegionAt
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.surfaces.film.BothTakes
import studio.surfaces.film.FilmAnswer
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.FilmTake
import studio.surfaces.film.rememberFilmPage

/** The second film has twice the frames, so the same number would be another moment. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class TwoTakesTest {
    private val first = Yard.film.copy(things = listOf(box(240, 0.1)))
    private var second = Yard.second.copy(things = listOf(box(480, 0.6)))
    private lateinit var page: FilmPageState
    private lateinit var answer: FilmAnswer

    private fun box(
        frames: Int,
        left: Double,
    ) = FilmThing("box", "The box", listOf(0, frames - 1).map { ThingPlace(it, listOf(left, 0.4, 0.2, 0.3)) })

    private fun takes(
        places: FilmPlaces = FilmPlaces(),
        decoders: Int = 2,
        saved: SaveableStateRegistry = SaveableStateRegistry(null) { true },
        play: FilmPhone.() -> Unit,
    ) {
        val engine = FakeVideoEngine(SystemClock::uptimeMillis, decoders)
        filmPhone(content = {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                val both = remember { BothTakes(engine, first, second) }
                page = rememberFilmPage(both, first, places)
                answer = remember(page) { FilmAnswer(page, persistentSetOf(Ask.THING), 0) }
                FilmPage(page, answer = answer)
            }
        }, play = play)
    }

    private fun FilmTake.millis() = playback.frame() * 1_000L / film.size.fps

    private fun inStep() {
        val (one, other) = page.takes
        assertEquals(one.millis(), other.millis())
        assertEquals(one.playback.frame() * 2, other.playback.frame())
    }

    private fun FilmPhone.pictures(): List<Rect> = nodes().filter { it.clickable }.take(2).map { it.boundsInRoot }

    private fun FilmPhone.press(label: String) = tap(nodes().single { it.said == label }.boundsInRoot.center)

    @Test
    fun oneDragMovesBothToTheSameMillisecond() {
        for (decoders in 0..2) {
            takes(decoders = decoders) {
                page.go(40)
                inStep()
                touch(MotionEvent.ACTION_DOWN, 300f, STRIP)
                val seen =
                    (1..12).map {
                        touch(MotionEvent.ACTION_MOVE, 300f - it * 14, STRIP)
                        turn()
                        inStep()
                        page.frame
                    }
                assertTrue("$seen", seen.toSet().size > 6)
                touch(MotionEvent.ACTION_UP, 132f, STRIP)
                turn(60)
                inStep()
                assertNotEquals(40, page.frame)
                page.step(1)
                inStep()
                page.toggle()
                turn(50)
                page.toggle()
                turn(2)
                inStep()
            }
        }
    }

    /** Not only with the next picture that is drawn. */
    @Test
    fun bothPlayStandAndHurryAtOnce() {
        var now = 0L
        val both = BothTakes(FakeVideoEngine({ now }, 2), first, second)
        val films = both.takes.map { it.playback }
        both.speed(0.5f)
        both.play()
        now = 1_000
        assertEquals(listOf(12, 24), films.map { it.frame() })
        both.pause()
        now = 2_000
        assertEquals(listOf(12, 24), films.map { it.frame() })
        both.close()
    }

    @Test
    fun bothAreAsWideAsThePhoneAndStandAboveOneAnother() =
        takes {
            val (above, below) = pictures()
            assertEquals(360f to 360f, above.width to below.width)
            assertEquals(above.height, below.height)
            assertEquals(above.bottom + 2, below.top)
        }

    @Test
    fun aTouchOnEitherAnswers() =
        takes {
            page.go(50)
            turn()
            val (above, below) = pictures()
            tap(below.at(0.7f, 0.5f))
            assertEquals(RegionAt(second.id, 100, "box"), answer.pointed())
            assertNull("the ring is in one of them only", answer.ringed(page.takes.first()))
            tap(above.at(0.7f, 0.5f))
            assertNull("nothing is there in the first one", answer.pointed())
            tap(above.at(0.2f, 0.5f))
            assertEquals(RegionAt(first.id, 50, "box"), answer.pointed())
        }

    @Test
    fun aPictureThatIsHeldLiesOverTheOtherUntilItIsLetGo() =
        takes {
            val apart = pictures()
            for ((index, place) in apart.withIndex()) {
                val at = place.at(0.45f, 0.9f)
                touch(MotionEvent.ACTION_DOWN, at.x, at.y)
                turn(60)
                assertEquals(index, page.over)
                assertEquals("they cover each other", apart[1 - index], pictures()[index])
                touch(MotionEvent.ACTION_UP, at.x, at.y)
                turn(2)
                assertEquals(apart, pictures())
                assertFalse("holding is no tap", page.playing)
            }
        }

    @Test
    fun whatHasMovedIsSeenDouble() =
        takes {
            page.go(100)
            turn(2)
            val below = pictures()[1]
            val spots = { listOf(0.32f, 0.44f, 0.8f).map { below.at(it, 0.78f) } }
            val look = { draw().run { spots().map { getPixel(it.x.toInt(), it.y.toInt()) } } }
            val (_, box, wall) = look()
            page.over = 0
            turn(2)
            val (here, there, still) = look()
            assertEquals(wall, still)
            for (half in listOf(here, there)) assertTrue("$half", half != box && half != wall)
        }

    @Test
    fun aButtonLaysItOverForWhoCannotHold() =
        takes {
            val apart = pictures()
            press("Lay one over the other")
            assertEquals(listOf(apart[0], apart[0]), pictures())
            val at = apart[0].at(0.45f, 0.9f)
            touch(MotionEvent.ACTION_DOWN, at.x, at.y)
            turn(60)
            assertEquals(1, page.over)
            touch(MotionEvent.ACTION_UP, at.x, at.y)
            turn(2)
            assertEquals("a hand in between leaves it as it was", 1, page.over)
            press("Both together")
            assertEquals(apart, pictures())
        }

    @Test
    fun bothComeBackToWhereHeLeftThem() {
        val places = FilmPlaces()
        var saved = SaveableStateRegistry(null) { true }
        takes(places, saved = saved) {
            page.go(77)
            tap(pictures()[1].at(0.7f, 0.5f))
            turn()
            saved = SaveableStateRegistry(saved.performSave()) { true }
        }
        val back: FilmPhone.() -> Unit = {
            assertEquals(77, page.frame)
            inStep()
            assertEquals(RegionAt(second.id, 154, "box"), answer.pointed())
        }
        takes(places, play = back)
        takes(saved = saved, play = back)
    }

    @Test
    fun whenTheFirstIsOverTheLongerOneStandsToo() {
        second = second.copy(size = second.size.copy(frames = 960))
        takes {
            page.go(220)
            page.toggle()
            turn(100)
            assertFalse(page.playing)
            val (one, other) = page.takes
            assertEquals(239, one.playback.frame())
            assertEquals(478, other.playback.frame())
        }
    }

    @Test
    fun eachPictureSaysWhatIsInIt() =
        takes {
            page.go(70)
            turn(2)
            assertEquals(
                listOf("A van stands at the gate", "The yard once more"),
                nodes()
                    .filter {
                        it.clickable
                    }.take(2)
                    .map { it.said },
            )
        }

    private fun Rect.at(
        x: Float,
        y: Float,
    ) = Offset(left + width * x, top + height * y)

    private companion object {
        const val STRIP = 540f
    }
}
