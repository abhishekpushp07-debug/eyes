package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockLanes.*
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.*
import studio.surfaces.tool.PictureRows.Span

/** Synthetic draw-command fixture only. The screenshot gate needs the real renderer. */
internal class ClockLanesShotsTest {
    @Test fun selectedIntervalLeavesCoincidentMessageAndContainingBarUnmarked() {
        val model = ClockModel(listOf(
            Lane("R", listOf(Mark("A", Span(12), 1), Mark("B", Span(8, 30), 2))),
            Lane("M", listOf(Mark<Int>("C", Span(12)))),
            Lane("S", listOf(Mark("D", Span(28), 3))),
        ))
        val clock = ClockLanes(model, false, true)
        assertTrue(clock.tapDot(Hit(0, 0)))
        assertTrue(clock.tapDot(Hit(2, 0)))
        val selected = mutableListOf<Hit>()
        clock.draw(Axis(8.0, 4.0),
            { lane, index, _, active -> if (active) selected.add(Hit(lane, index)) },
            { _, _, _, _, active -> assertFalse(active) })
        assertEquals(listOf(Hit(0, 0), Hit(2, 0)), selected)
        assertEquals(Time(12, 28), clock.answer)
    }
}
