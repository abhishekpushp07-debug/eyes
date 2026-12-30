package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.story.FilmWords
import studio.script.model.story.MomentMark
import studio.surfaces.film.BothTakes
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.rememberFilmPage

/** A film as a list, for whoever opens it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class SpokenListTest : AnswerHands() {
    private fun FilmPhone.row(words: String) = nodes().single { it.clickable && words in it.said }

    private fun FilmPhone.read(words: String) {
        row(words).activate()
        turn(2)
    }

    private fun FilmPhone.stands(words: String) = row(words).config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun everybodyCanOpenItInPlaceOfTheStripAndCloseItAgain() =
        asks(Ask.MOMENT) {
            val head = { nodes().any { it.said.startsWith("A film of 10 seconds, Tap a line") } }
            val before = draw()
            assertFalse(head())
            press(LIST)
            turn(20)
            assertTrue(head())
            assertTrue(row(LIST).config[SemanticsProperties.Selected])
            assertTrue("the picture stays", nodes().first { it.clickable }.boundsInRoot.height > 150)
            press(LIST)
            turn(20)
            assertFalse(head())
            assertTrue(before.sameAs(draw()))
        }

    @Test
    fun aTouchGoesToTheStartOfALineAndFromThereToItsEndAndAnswersNothing() =
        asks(Ask.MOMENT) {
            press(LIST)
            page.toggle()
            turn(70)
            assertTrue(row(GUARD).config[SemanticsProperties.Selected])
            assertNull("nobody wants to hear every frame", stands(GUARD))
            tap(row(GUARD).boundsInRoot.center)
            assertEquals(12 to false, page.frame to page.playing)
            assertEquals("0:00.12", stands(GUARD))
            assertEquals("0:01.06", row(GUARD).config[SemanticsActions.OnClick].label)
            read(GUARD)
            assertEquals(30 to "0:01.06", page.frame to stands(GUARD))
            read(GUARD)
            assertEquals(12, page.frame)
            read("Two people")
            assertEquals(150, page.frame)
            assertFalse(row(GUARD).config[SemanticsProperties.Selected])
            assertEquals(0, given.size)
        }

    /** With large letters only a few lines have room. The one that is heard now is among them. */
    @Test
    fun theLineWhereTheFilmStandsIsAlwaysInSight() =
        asks(Ask.MOMENT, font = 2f) {
            press(LIST)
            val seen = { row("Guard: Go.").run { boundsInRoot.height to size.height.toFloat() } }
            assertEquals(0f, seen().first)
            page.go(190)
            turn(30)
            assertEquals("all of it", seen().second, seen().first)
        }

    @Test
    fun atTheBeginningItIsReadFromTheTopUntilTheFilmRuns() {
        val long =
            "The yard lies still, and nobody has shut the gate behind the last car that drove out of it this evening."
        val seen = MomentMark(0, 200, long)
        film = film.copy(words = FilmWords(listOf(seen)))
        asks(Ask.MOMENT, font = 2f) {
            press(LIST)
            turn(30)
            val whole = { said: String -> nodes().last { said in it.said }.run { boundsInRoot.height >= size.height } }
            assertEquals(true to false, whole("A film of 10 seconds") to whole("lies still"))
            page.toggle()
            turn(30)
            assertEquals(false to true, whole("A film of 10 seconds") to whole("lies still"))
        }
    }

    @Test
    fun whoIsAskedForAThingIsToldHowUntilHeTouchesALine() {
        val how = "Tap a line, then choose what you see there"
        asks(Ask.THING) {
            press(LIST)
            assertTrue(checkNotNull(find(how)).bottom <= row(GUARD).boundsInRoot.top)
            val told = draw()
            val stood = row(GUARD).boundsInRoot
            tap(stood.center)
            assertNull(find(how))
            assertEquals("the second touch finds the same line", stood, row(GUARD).boundsInRoot)
            page.go(0)
            turn(2)
            assertFalse("it is gone from the picture too", told.sameAs(draw()))
            page.go(12)
            tap(stood.center)
            assertEquals(30, page.frame)
        }
        asks(Ask.MOMENT, Ask.STRETCH) {
            press(LIST)
            assertNull(find(how))
        }
    }

    @Test
    fun aThingIsChosenInTheLastLineInWhichItIsSeen() {
        val seen = listOf(MomentMark(10, 60, "The yard lies still"), MomentMark(40, 60, "A cat runs"))
        film = film.copy(words = FilmWords(seen, film.words.heard))
        asks(Ask.THING) {
            press(LIST)
            assertNull("nothing is seen yet", find("The cart"))
            read("lies still")
            read("The cart")
            assertEquals("he need not look for the frame", 24 to "cart", page.frame to answer.marks.thing)
            assertTrue(row("The cart").config[SemanticsProperties.Selected])
            assertTrue(find(GIVE) != null)
            read("The cart")
            assertNull(answer.marks.thing)
            read("A cat runs")
            read("The lamp")
            assertEquals(40 to "lamp", page.frame to answer.marks.thing)
            page.toggle()
            read("The cart")
            assertFalse(page.playing)
        }
        asks(Ask.MOMENT) {
            press(LIST)
            read("A cat runs")
            assertNull("nobody asks for a thing", find("The cart"))
        }
    }

    @Test
    fun anEndThatWasSetIsTold() =
        asks(Ask.STRETCH) {
            press(LIST)
            assertNull(stands(HERE))
            mark(20, 60)
            assertEquals("0:00.20" to "0:02.12", stands(HERE) to stands(THERE))
        }

    /** The second film has twice the frames. Its line begins and ends between two of the first. */
    @Test
    fun ofTwoTakesEveryLineSaysWhichAndIsFoundInItsOwnFrames() {
        val other = Yard.second.copy(words = FilmWords(listOf(MomentMark(301, 333, "The gate swings"))))
        val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
        lateinit var both: FilmPageState
        filmPhone(content = {
            val takes = remember { BothTakes(engine, Yard.film, other) }
            both = rememberFilmPage(takes, Yard.film, FilmPlaces())
            FilmPage(both)
        }) {
            read(LIST)
            row("1: $GUARD")
            val stood =
                List(2) {
                    read("2: The gate swings")
                    both.at(both.takes.last())
                }
            assertEquals(listOf(302, 332), stood)
        }
    }

    private companion object {
        const val LIST = "See it as a list"
        const val GUARD = "Guard: The gate is open."
    }
}
