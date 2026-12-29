package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.clock.ClockLanes.*
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.*
import studio.surfaces.clock.LaneAnswer
import studio.surfaces.clock.RangeBars
import studio.surfaces.tool.PictureRows.Span

internal fun records() = ClockModel(listOf(
    Lane("A", listOf(Mark("A1", Span(120, 140), "a1"), Mark("A3", Span(170), "a3"))),
    Lane("B", listOf(135, 123, 135, 118, 155, 142).mapIndexed { i, t ->
        Mark("B$i", Span(t.toLong()), "b$i")
    }),
))

internal class RangeBarsTest {
    private val model = records()

    @Test fun twentyMinutesAndADotKeepTheirPositionsAtThreeZooms() {
        for (zoom in listOf(0.125, 1.0, 7.5)) {
            val view = RangeBars(model, Axis(100.0, zoom), 48.0)
            val bar = view.glyphs.single { !it.dot }
            val dot = view.glyphs.single { it.at == Hit(1, 0) }
            assertEquals(20 * zoom, bar.from, 0.0)
            assertEquals(20 * zoom, bar.to - bar.from, 0.0)
            assertEquals(15 * zoom, dot.from - bar.from, 0.0)
            assertTrue(dot.from in bar.from..bar.to)
            assertEquals(bar.at, view.hit(bar.to, bar.y))
        }
    }

    @Test fun sixNearbyDotsRetainSixSeparateTargetsEvenAtCoincidentTimes() {
        val view = RangeBars(model, Axis(100.0, 0.125), 48.0)
        val dots = view.glyphs.filter { it.at.lane == 1 }
        assertEquals(6, dots.map { it.y }.distinct().size)
        assertEquals((0..5).toSet(), dots.map { it.at.index }.toSet())
        for (dot in dots) {
            assertEquals(dot.at, view.hit(dot.from - 23, dot.y - 23))
            assertEquals(dot.at, view.hit(dot.from + 23, dot.y + 23))
        }
        assertNull(view.hit(0.0, view.height))
        assertNull(view.hit(Double.NaN, dots.first().y))
    }

    @Test fun listAndAxisReadBothLanesButOnlyOfferTheNamedLane() {
        val question = LaneAnswer(model, answerOn = 0, allowTime = true)
        val view = RangeBars(model, Axis(100.0, 2.0), 48.0)
        val other = view.glyphs.first { it.at.lane == 1 }
        val hit = requireNotNull(view.hit(other.from, other.y))
        assertEquals("B3", question.read(hit)?.words)
        assertFalse(question.canPick(hit))
        assertFalse(question.pickRow(hit))
        assertFalse(question.tapDot(hit))
        assertNull(question.answer)
        val row = Hit(0, 0)
        assertTrue(question.canPick(row))
        assertTrue(question.pickRow(row))
        assertEquals(row, question.first)
        assertEquals(Row("a1"), question.answer)
        assertFalse(question.canTapDot(row))
        assertNull(question.read(Hit(0, 2)))
        assertFalse(question.canPick(Hit(-1, 0)))
        assertThrows(IllegalArgumentException::class.java) { LaneAnswer(model, 2) }
    }

    @Test fun oldAndReentrantSendsCannotReplaceTheDisplayedRow() {
        val question = LaneAnswer(model, 0)
        val a = Hit(0, 0)
        val b = Hit(0, 1)
        assertTrue(question.pickRow(a))
        val old = requireNotNull(question.answer)
        assertTrue(question.pickRow(b))
        assertFalse(question.submit(old) { error("stale") })
        val shown = requireNotNull(question.answer)
        assertFalse(question.submit(shown) { false })
        assertTrue(question.canPick(a))
        assertTrue(question.submit(shown) {
            assertFalse(question.canPick(a))
            assertFalse(question.submit(shown) { error("duplicate") })
            it == Row("a3")
        })
        assertFalse(question.canPick(b))
        assertFalse(question.submit(shown) { error("duplicate") })
        assertEquals("A3", question.read(b)?.words)
    }

    @Test fun unrestrictedIntervalsStillCrossLanesAndSingleDotsHaveNoRow() {
        val source = Lane("C", listOf(Mark<String>("C", Span(110))))
        val question = LaneAnswer(ClockModel(model.lanes + source), allowTime = true)
        assertFalse(question.canPick(Hit(2, 0)))
        assertTrue(question.tapDot(Hit(0, 1)))
        assertTrue(question.tapDot(Hit(2, 0)))
        assertEquals(Time(110, 170), question.answer)
    }

    @Test fun leavingThePageDropsOnlyAnUnfinishedInterval() {
        val question = LaneAnswer(model, answerOn = 1, allowRow = false, allowTime = true)
        val start = Hit(1, 0)
        val next = Hit(1, 1)
        assertTrue(question.tapDot(start))
        question.clearStart()
        assertNull(question.first)
        assertFalse(question.pickRow(start))
        assertFalse(question.tapDot(Hit(0, 1)))
        assertTrue(question.tapDot(next))
        assertNull(question.answer)
        assertTrue(question.tapDot(start))
        val shown = requireNotNull(question.answer)
        question.clearStart()
        assertEquals(next, question.first)
        assertEquals(start, question.second)
        assertSame(shown, question.answer)
        assertTrue(question.submit(shown) {
            question.clearStart()
            !question.tapDot(next)
        })
        question.clearStart()
        assertFalse(question.submit(shown) { error("duplicate") })
        assertFalse(question.canTapDot(next))
    }

    @Test fun clearingAStartCannotReopenAnUncertainRowWrite() {
        val question = LaneAnswer(model, answerOn = 0, allowTime = true)
        val row = Hit(0, 0)
        assertTrue(question.pickRow(row))
        val shown = requireNotNull(question.answer)
        question.clearStart()
        assertThrows(IllegalStateException::class.java) { question.submit(shown) { error("unknown") } }
        question.clearStart()
        assertSame(shown, question.answer)
        assertEquals(row, question.first)
        assertFalse(question.canPick(row))
        assertFalse(question.canTapDot(Hit(0, 1)))
        assertFalse(question.submit(shown) { error("duplicate") })
    }

    @Test fun touchingHitBoxesShareATrackAndOverlappingBarsDoNot() {
        val lane = Lane("D", listOf(Mark("D1", Span(0, 48), 1), Mark("D2", Span(96), 2), Mark("D3", Span(0, 34), 3)))
        val view = RangeBars(ClockModel(listOf(lane)), Axis(0.0, 1.0), 48.0)
        assertEquals(96.0, view.height, 0.0)
        assertEquals(Hit(0, 1), view.hit(72.0, 24.0))
        assertEquals(Hit(0, 2), view.hit(12.0, 48.0))
        for (bad in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { RangeBars(model, Axis(0.0, 1.0), bad) }
        }
    }
}
