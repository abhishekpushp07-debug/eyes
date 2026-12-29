package studio.surfaces

import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.surfaces.film.FilmMarks
import studio.surfaces.film.FilmPlaces

/** How an answer goes in, whatever it is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmAnswerTest : AnswerHands() {
    private fun FilmPhone.read(label: String) {
        checkNotNull(nodes().first { it.said == label }.config[SemanticsActions.OnClick].action)()
        turn()
    }

    private fun FilmPhone.onlyHeldOrConfirmed(
        label: String,
        target: Target,
    ) {
        hold(label, 25)
        assertNull(find(label))
        turn(200)
        assertEquals(emptyList<Target>(), given)
        press(BACK)
        press(ON)
        assertNull(find(SURE))
        press(label)
        assertEquals(emptyList<Target>(), given)
        press(SURE)
        assertEquals(listOf(target), given)
        turn(60)
        hold(label, 60)
        assertEquals(listOf(target, target), given)
        turn(100)
        assertEquals(2, given.size)
    }

    @Test
    fun aMomentIsHeldOrPressedAndConfirmedAndNothingElseGivesIt() =
        asks(Ask.MOMENT) {
            page.go(50)
            turn()
            onlyHeldOrConfirmed(MOMENT, Moment(film.id, 50))
        }

    @Test
    fun soIsAStretch() =
        asks(Ask.STRETCH) {
            mark(20, 60)
            turn(150)
            onlyHeldOrConfirmed(GIVE, Stretch(film.id, 20, 60))
        }

    @Test
    fun soIsAThing() =
        asks(Ask.THING) {
            page.go(72)
            tap(point(0.4f, 0.5f))
            onlyHeldOrConfirmed(GIVE, RegionAt(film.id, 72, "cart"))
        }

    /** A screen reader presses without a finger on the glass, so no touch beside the button takes the question back. */
    @Test
    fun whoWasAskedAboutOnePartHasNotSaidYesToAnother() =
        asks(Ask.STRETCH) {
            mark(20, 60)
            turn(150)
            read(GIVE)
            assertTrue(find(SURE) != null)
            page.go(30)
            read(HERE)
            turn(150)
            assertNull(find(SURE))
            read(GIVE)
            assertEquals(emptyList<Target>(), given)
            read(SURE)
            assertEquals(listOf<Target>(Stretch(film.id, 30, 60)), given)
        }

    @Test
    fun theFirstTouchStopsTheFilmAndThatIsTheMoment() =
        asks(Ask.MOMENT) {
            page.toggle()
            turn(60)
            val seen = page.frame
            assertTrue(seen in 20..26)
            hold(MOMENT, 60)
            assertFalse(page.playing)
            assertEquals(listOf(Moment(film.id, page.frame)), given)
            assertTrue("$seen, then ${page.frame}", page.frame - seen <= 1)
            page.step(3)
            hold(MOMENT, 60)
            assertEquals(Moment(film.id, page.frame), given.last())
        }

    @Test
    fun askedWithoutAFingerTheFilmStandsToo() =
        asks(Ask.MOMENT) {
            page.toggle()
            turn(60)
            read(MOMENT)
            turn(2)
            assertFalse(page.playing)
            val stood = page.frame
            read(SURE)
            assertEquals(listOf<Target>(Moment(film.id, stood)), given)
        }

    @Test
    fun halfAStretchIsStillThereWhenHeComesBack() {
        val places = FilmPlaces()
        var saved = SaveableStateRegistry(null) { true }
        asks(Ask.STRETCH, places = places, saved = saved) {
            page.go(77)
            press(HERE)
            page.go(90)
            turn()
            saved = SaveableStateRegistry(saved.performSave()) { true }
        }
        val half = FilmMarks(0, 77, null)
        val later = SaveableStateRegistry(null) { true }
        asks(Ask.STRETCH, places = places, saved = later) {
            assertEquals(half to 90, answer.marks to page.frame)
            press(THERE)
            assertEquals(Stretch(film.id, 77, 90), answer.pointed())
        }
        asks(Ask.STRETCH, saved = saved) { assertEquals(half to 90, answer.marks to page.frame) }
        asks(Ask.STRETCH, places = places, question = 1) {
            assertEquals("another question begins with nothing", FilmMarks(1), answer.marks)
        }
    }

    @Test
    fun aMovingFilmComposesNoAnswer() =
        asks(Ask.STRETCH, Ask.MOMENT, Ask.THING) {
            page.go(30)
            tap(point(0.2f, 0.5f))
            turn(120)
            val before = composed
            for (turn in 0 until 2_000) {
                page.go(26 + turn % 15)
                turn()
            }
            assertEquals(before, composed)
        }
}
