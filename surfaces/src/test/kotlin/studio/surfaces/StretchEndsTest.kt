package studio.surfaces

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
import studio.surfaces.film.FilmMarks

/** A part of a film with its two ends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class StretchEndsTest : AnswerHands() {
    @Test
    fun aMarkedPartRunsOnceByItselfAndStandsOnItsLastFrame() =
        asks(Ask.STRETCH) {
            page.go(20)
            press(HERE)
            assertFalse(page.playing)
            assertNull(find(GIVE))
            page.go(60)
            press(THERE)
            assertTrue(page.playing)
            assertTrue(page.frame in 20..22)
            turn(60)
            assertTrue(page.playing)
            turn(60)
            assertFalse(page.playing)
            assertEquals(60, page.frame)
            press(REPLAY)
            assertTrue(page.frame in 20..22)
            page.toggle()
            page.toggle()
            turn(150)
            assertTrue("whoever goes on himself is not stopped", page.playing && page.frame > 60)
        }

    @Test
    fun bothEndsAreMovedByAFingerAndByTwoTouches() =
        asks(Ask.STRETCH) {
            mark(60, 120)
            turn(200)
            val line = checkNotNull(find(REPLAY))
            val x = { frame: Int -> Offset(line.right + 9 + (336 - line.width - 18) * frame / 239f, line.center.y) }
            drag(x(120), x(180))
            assertTrue("${answer.marks}", answer.marks.to in 178..182 && answer.marks.from == 60)
            assertTrue(page.playing)
            drag(x(60), x(20))
            assertTrue("${answer.marks}", answer.marks.from in 18..22)
            drag(x(20), x(230))
            assertEquals("an end stops at the other", answer.marks.to, answer.marks.from)
            mark(60, 120)
            turn(200)
            tap(x(60) + Offset(5f, 3f))
            turn(20)
            assertEquals(60, page.frame)
            assertFalse(page.playing)
            press(ON)
            press(HERE)
            assertEquals(FilmMarks(0, 61, 120), answer.marks)
            tap(x(200))
            assertTrue(page.frame in 199..201)
            press(HERE)
            assertEquals("an end behind the other begins anew", FilmMarks(0, page.frame, null), answer.marks)
        }

    /** What lies under his thumb must not move away because a button came. */
    @Test
    fun nothingMovesWhenAnAnswerIsReady() =
        asks(Ask.STRETCH) {
            val before = listOf(HERE, THERE, ON).map { find(it) }
            mark(20, 60)
            turn(200)
            assertTrue(find(GIVE) != null)
            assertEquals(before, listOf(HERE, THERE, ON).map { find(it) })
        }
}
