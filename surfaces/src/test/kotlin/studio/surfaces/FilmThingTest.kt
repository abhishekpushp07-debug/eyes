package studio.surfaces

import android.view.MotionEvent
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Target
import studio.script.model.story.FilmThing
import studio.surfaces.film.FilmMarks
import studio.surfaces.film.FilmZoom

/** A touch on the picture itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmThingTest : AnswerHands() {
    @Test
    fun aTouchOnNothingGivesNothing() =
        asks(Ask.THING) {
            page.go(72)
            for (nothing in listOf(point(0.1f, 0.9f), point(0.75f, 0.5f), point(0.4f, 0.9f))) {
                tap(nothing)
                assertEquals(FilmMarks(0), answer.marks)
                assertNull(find(GIVE))
                assertFalse("he is looking for a thing, so the film stays where it is", page.playing)
            }
            tap(point(0.4f, 0.5f))
            assertEquals("cart", answer.marks.thing)
            tap(point(0.93f, 0.17f))
            assertEquals("another touch moves the ring", "lamp", answer.marks.thing)
            tap(point(0.1f, 0.9f))
            assertNull("and takes it off", answer.marks.thing)
            assertEquals(emptyList<Target>(), given)
        }

    /** With nothing to read the picture stands in the middle, and the empty place for words must not lie over it. */
    @Test
    fun aFilmIsTouchedWithWordsAndWithout() {
        val words = film.words
        for (heard in listOf(words.heard, emptyList())) {
            film = film.copy(words = words.copy(heard = heard))
            asks(Ask.THING) {
                page.go(72)
                tap(point(0.4f, 0.5f))
                assertEquals("${heard.size} words", "cart", answer.marks.thing)
            }
            asks(Ask.MOMENT) {
                tap(point(0.4f, 0.5f))
                assertTrue("${heard.size} words", page.playing)
                tap(point(0.4f, 0.9f))
                assertFalse("${heard.size} words", page.playing)
            }
        }
    }

    @Test
    fun aFingerThatMissesByALittleStillMeansIt() =
        asks(Ask.THING) {
            page.go(72)
            for (beside in listOf(point(0.27f, 0.5f), point(0.53f, 0.5f), point(0.4f, 0.25f), point(0.4f, 0.75f))) {
                tap(point(0.1f, 0.9f))
                assertNull(answer.marks.thing)
                tap(beside)
                assertEquals("cart", answer.marks.thing)
            }
        }

    @Test
    fun aTouchStopsAFilmThatRunsAndRingsWhatWasThere() =
        asks(Ask.THING) {
            page.go(72)
            page.toggle()
            turn(20)
            assertTrue(page.playing)
            tap(point(0.43f, 0.5f))
            assertFalse(page.playing)
            assertEquals("cart", answer.marks.thing)
        }

    @Test
    fun aThingThatHasLeftThePictureIsNotGiven() =
        asks(Ask.THING) {
            page.go(118)
            tap(point(0.6f, 0.5f))
            assertEquals(RegionAt(film.id, 118, "cart"), answer.pointed())
            page.go(121)
            turn(2)
            assertNull(find(GIVE))
            page.go(100)
            turn(2)
            hold(GIVE, 60)
            assertEquals(listOf<Target>(RegionAt(film.id, 100, "cart")), given)
        }

    @Test
    fun fromNearTheFingerTouchesWhatItSees() =
        asks(Ask.THING) {
            page.go(72)
            page.zoom = FilmZoom(2f, Offset(0.75f, 0.25f))
            turn()
            tap(point(0.84f, 0.3f))
            assertEquals("lamp", answer.marks.thing)
            tap(point(0.3f, 0.9f))
            assertNull(answer.marks.thing)
            tap(point(0.71f, 0.3f))
            assertNull("a finger covers half as much of it", answer.marks.thing)
        }

    @Test
    fun ofTwoThingsTheNearerIsMeantAndWhereBothLieTheSmaller() {
        val van = FilmThing("van", "The van", listOf(at(0, 0.2, 0.1, 0.65, 0.8), at(239, 0.2, 0.1, 0.65, 0.8)))
        film = film.copy(things = listOf(lamp, van, cart))
        asks(Ask.THING) {
            page.go(72)
            tap(point(0.4f, 0.5f))
            assertEquals("cart", answer.marks.thing)
            tap(point(0.7f, 0.5f))
            assertEquals("van", answer.marks.thing)
            tap(point(0.86f, 0.15f))
            assertEquals("the lamp is smaller, but further away", "van", answer.marks.thing)
        }
    }

    @Test
    fun pressedWithoutAFingerThePictureRunsAndTheRingStays() =
        asks(Ask.THING) {
            page.go(72)
            tap(point(0.4f, 0.5f))
            nodes().first { it.clickable }.activate()
            turn()
            assertTrue(page.playing)
            assertEquals("cart", answer.marks.thing)
        }

    @Test
    fun aFilmAloneCanBeHeldAndLiesOverNothing() =
        asks(Ask.MOMENT) {
            val at = point(0.4f, 0.5f)
            touch(MotionEvent.ACTION_DOWN, at.x, at.y)
            turn(2)
            val touched = draw()
            turn(60)
            assertNull(page.over)
            assertTrue("every touch dims the picture a little, and holding it does no more", touched.sameAs(draw()))
            touch(MotionEvent.ACTION_UP, at.x, at.y)
        }

    @Test
    fun whereNobodyAsksForAThingATouchLetsTheFilmRun() =
        asks(Ask.MOMENT) {
            page.go(72)
            tap(point(0.4f, 0.5f))
            assertTrue(page.playing)
            assertNull(answer.marks.thing)
        }

    @Test
    fun anOutlineIsTouchedAnywhereBetweenItsCorners() {
        val sail = listOf(0, 239).map { at(it, 0.1, 0.1, 0.8, 0.1, 0.45, 0.9) }
        film = film.copy(things = listOf(FilmThing("sail", "The sail", sail)))
        asks(Ask.THING) {
            for ((x, y) in listOf(0.12f to 0.85f, 0.78f to 0.85f, 0.78f to 0.12f)) {
                tap(point(0.95f, 0.95f))
                assertNull(answer.marks.thing)
                tap(point(x, y))
                assertEquals("$x, $y", "sail", answer.marks.thing)
            }
        }
    }

    @Test
    fun aRingIsStillThereWhenHeComesBack() {
        var saved = SaveableStateRegistry(null) { true }
        asks(Ask.THING, saved = saved) {
            page.go(72)
            tap(point(0.4f, 0.5f))
            turn()
            saved = SaveableStateRegistry(saved.performSave()) { true }
        }
        asks(Ask.THING, saved = saved) { assertEquals(RegionAt(film.id, 72, "cart"), answer.pointed()) }
    }
}
