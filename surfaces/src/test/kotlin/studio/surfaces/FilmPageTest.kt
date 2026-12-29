package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.rules.WindowPicture
import studio.script.model.story.FilmDef
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.FilmZoom
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.film.mostZoom
import studio.surfaces.film.rememberFilmPage
import studio.ui.kit.tokens.ColorTokens

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmPageTest {
    private fun open(decoders: Int = 1): FakePlayback {
        val engine = FakeVideoEngine(SystemClock::uptimeMillis, decoders)
        engine.open(Yard.clip, ClipRole.MAIN)
        return checkNotNull(engine.at(ClipRole.MAIN))
    }

    /** A decoder whose pictures come when the test says so. */
    private class Late(
        film: FakePlayback,
    ) : ClipPlayback by film,
        WindowPicture {
        override var pictured: Int? = 0

        override fun detach(surface: Surface) = Unit
    }

    private lateinit var state: FilmPageState

    private fun page(
        playback: ClipPlayback = open(),
        font: Float = 1f,
        film: FilmDef = Yard.film,
        play: FilmPhone.() -> Unit,
    ) = filmPhone(font, content = {
        FilmPage(rememberFilmPage(playback, film, FilmPlaces()).also { state = it })
    }, play = play)

    /** The middle of the picture, away from its number. */
    private fun Bitmap.stage() = getPixel(FilmPhone.WIDE / 2, 90)

    @Test
    fun aTapStopsTheFilmAndLetsItGoOn() =
        page {
            tap(PICTURE)
            assertTrue(state.playing)
            turn(30)
            val stopped = state.frame
            assertTrue(stopped in 10..13)
            tap(PICTURE)
            assertFalse(state.playing)
            val stands = state.frame
            turn(30)
            assertEquals(stands, state.frame)
            assertEquals(PlaybackState.Paused(stands), state.playback.state.value)
        }

    @Test
    fun theFirstMoveAnywhereOnTheStripIsSeenInTheSameTurnOfTheScreen() {
        for (x in listOf(100f, 180f, 356f)) {
            val film = Late(open().apply { attach() })
            page(film) {
                turn(5)
                touch(MotionEvent.ACTION_DOWN, x, STRIP)
                touch(MotionEvent.ACTION_MOVE, x - 90f, STRIP)
                turn()
                assertEquals(13, film.frame())
                assertEquals(Yard.color(1), draw().stage())
            }
        }
    }

    @Test
    fun betweenTwoPicturesThereIsNeverABlackOrAnOldOne() {
        val film = Late(open().apply { attach() })
        page(film) {
            turn(5)
            val window = draw().stage()
            touch(MotionEvent.ACTION_DOWN, 350f, STRIP)
            var x = 350f
            while (x > 10f) {
                x -= 40f
                touch(MotionEvent.ACTION_MOVE, x, STRIP)
                turn()
                if (state.frame < 12) continue
                assertEquals(Yard.color(state.frame / 12), draw().stage())
            }
            turn(100)
            assertEquals(Yard.color(state.frame / 12), draw().stage())
            film.pictured = state.frame
            turn(2)
            assertEquals(Yard.color(state.frame / 12), draw().stage())
            turn(2)
            assertEquals(window, draw().stage())
            assertNotEquals(window, Yard.color(state.frame / 12))
        }
    }

    /** Between two lines that are heard, because words are composed when others come. */
    @Test
    fun aStripThatIsDraggedOverTenThousandPlacesComposesThePageOnce() =
        page {
            touch(MotionEvent.ACTION_DOWN, 350f, STRIP)
            touch(MotionEvent.ACTION_MOVE, 250f, STRIP)
            turn(120)
            val before = composed
            val seen = mutableSetOf<Int>()
            repeat(10_000) { at ->
                val swing = (at % 340).let { if (it < 170) it else 340 - it }
                touch(MotionEvent.ACTION_MOVE, 250f - swing, STRIP)
                turn()
                seen += state.frame
            }
            assertEquals((15..41).toSet(), seen)
            assertEquals(before, composed)
        }

    /** The first [visit] is over when the second begins, as when he looks something up in the conversation. */
    private fun comesBack(
        again: () -> SaveableStateRegistry,
        places: () -> FilmPlaces,
    ) {
        val zoom = FilmZoom(1.5f, Offset(0.4f, 0.6f))
        var left = 0

        fun visit(play: FilmPhone.() -> Unit) {
            val playback = open()
            val (registry, kept) = again() to places()
            filmPhone(content = {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    FilmPage(rememberFilmPage(playback, Yard.film, kept).also { state = it })
                }
            }) {
                play()
                saved = registry.performSave()
            }
            assertEquals(PlaybackState.Paused(state.frame), playback.state.value)
        }
        visit {
            state.go(100)
            state.zoom = zoom
            tap(PICTURE)
            turn(40)
            assertTrue(state.playing)
            left = state.frame
            assertTrue(left in 112..118)
        }
        visit {
            assertEquals(Yard.color(left / 12), draw().stage())
            assertEquals(left, state.frame)
            assertEquals(left, state.playback.frame())
            assertEquals(zoom, state.zoom)
            assertFalse(state.playing)
            turn(20)
            assertEquals(left, state.frame)
        }
    }

    private var saved: Map<String, List<Any?>>? = null

    @Test
    fun aVisitToTheConversationLeavesThePlaceTheZoomAndAFilmThatStands() {
        val places = FilmPlaces()
        comesBack({ SaveableStateRegistry(null) { true } }) { places }
    }

    @Test
    fun soDoesAWindowThatAndroidTookAway() = comesBack({ SaveableStateRegistry(saved) { true } }) { FilmPlaces() }

    @Test
    fun theNewestLineIsThereInLargeLettersAndTheStripStaysOnTheScreen() =
        page(font = 1.5f) {
            for (line in Yard.film.words.heard) {
                state.go(line.from)
                turn(3)
                val shown = nodes()
                val text = shown.single { line.text in it.label }.boundsInRoot
                val strip = shown.single { SemanticsProperties.ProgressBarRangeInfo in it.config }.boundsInRoot
                val film = shown.first { it.clickable }.boundsInRoot
                assertTrue("$text over $strip", text.bottom <= strip.top && text.height >= 24)
                assertTrue("$strip", strip.height >= 48 && strip.bottom <= FilmPhone.HIGH - 56)
                assertEquals(202f, film.height, 1f)
                assertTrue("$film over $text", film.bottom < text.top)
            }
        }

    @Test
    fun aFlatFilmIsAsWideAsThePhone() =
        page {
            assertEquals(FilmPhone.WIDE.toFloat(), nodes().first { it.clickable }.boundsInRoot.width)
        }

    @Test
    fun aHighFilmLeavesRoomForTheNewestLine() {
        val high = Yard.film.copy(size = Yard.film.size.copy(width = 1_080, height = 1_920))
        page(font = 1.5f, film = high) {
            state.go(90)
            turn(3)
            val shown = nodes()
            val film = shown.first { it.clickable }.boundsInRoot
            val text = shown.single { "at the corner" in it.label }
            assertEquals(9f / 16, film.width / film.height, 0.01f)
            assertTrue("$film", film.height > 300)
            assertEquals(text.size.height.toFloat(), text.boundsInRoot.height)
        }
    }

    @Test
    fun withoutPicturesTheStageHasAColorOfThePage() =
        filmPhone(content = {
            CompositionLocalProvider(LocalFilmPictures provides FilmPictures { null }) {
                FilmPage(rememberFilmPage(open(0), Yard.film, FilmPlaces()))
            }
        }) {
            assertEquals(ColorTokens.Dark.surface2.toArgb(), draw().stage())
        }

    @Test
    fun whoHasTheScreenReadToHimKeepsTheControls() =
        page {
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
                .setTouchExplorationEnabled(true)
            val button = { draw().getPixel(FilmPhone.WIDE / 2 - 20, 608) }
            val there = button()
            state.toggle()
            turn(200)
            assertTrue(state.playing)
            assertEquals(there, button())
        }

    @Test
    fun theControlsLeaveAfterTwoSecondsAndComeBackWhenTheFilmStands() =
        page {
            val button = { draw().getPixel(FilmPhone.WIDE / 2 - 20, 608) }
            val there = button()
            tap(PICTURE)
            turn(100)
            assertEquals(there, button())
            turn(40)
            val gone = button()
            assertNotEquals(there, gone)
            tap(PICTURE)
            turn(20)
            assertEquals(there, button())
            turn(300)
            assertEquals(there, button())
        }

    @Test
    fun aTapOnTheStripBringsWhatWasTouchedUnderTheLine() =
        page {
            tap(Offset(180f + 78 * 2, STRIP))
            turn(20)
            assertEquals(23, state.frame)
            tap(Offset(180f - 78, STRIP))
            turn(20)
            assertEquals(11, state.frame)
        }

    @Test
    fun aHandOnTheStripStopsTheFilmWhereItIs() =
        page {
            tap(PICTURE)
            turn(60)
            assertTrue(state.playing)
            val seen = state.frame
            touch(MotionEvent.ACTION_DOWN, 90f, STRIP)
            turn(60)
            assertFalse(state.playing)
            assertTrue("$seen, then ${state.frame}", state.frame - seen <= 1)
            touch(MotionEvent.ACTION_CANCEL, 90f, STRIP)
        }

    @Test
    fun aStripThatRollsGivesWayToTheFilm() =
        page {
            fun swing() {
                touch(MotionEvent.ACTION_DOWN, 300f, STRIP)
                for (x in listOf(260f, 200f, 140f)) {
                    turn()
                    touch(MotionEvent.ACTION_MOVE, x, STRIP)
                }
                touch(MotionEvent.ACTION_UP, 140f, STRIP)
            }
            swing()
            val let = state.frame
            turn(200)
            assertTrue("$let to ${state.frame}", state.frame > let + 20)
            state.go(0)
            swing()
            turn(3)
            tap(PICTURE)
            assertTrue(state.playing)
            turn(60)
            assertTrue(state.playing)
        }

    @Test
    fun whatIsUnderTwoFingersStaysThereUntilThePixelsEnd() {
        val most = Yard.film.mostZoom(1_080f)
        assertEquals(1_920f / 1_080, most)
        assertEquals(3f, Yard.film.mostZoom(360f))
        assertEquals(1f, Yard.film.mostZoom(3_000f))
        val finger = Offset(0.7f, 0.4f)

        fun FilmZoom.under() = middle + (finger - Offset(0.5f, 0.5f)) / scale
        val near = FilmZoom().by(1.4f, finger, Offset.Zero, most)
        assertEquals(1.4f, near.scale)
        assertTrue((near.under() - finger).getDistance() < 0.001f)
        assertEquals(most, near.by(9f, finger, Offset.Zero, most).scale)
        val pushed = near.by(1f, finger, Offset(9f, 9f), most)
        assertEquals(0.5f / 1.4f, pushed.middle.x)
        assertEquals(FilmZoom(), pushed.by(0.1f, finger, Offset.Zero, most))
    }

    private companion object {
        val PICTURE = Offset(250f, 150f)
        const val STRIP = 540f
    }
}
