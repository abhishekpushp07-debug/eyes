package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockLanes.*
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.*
import studio.surfaces.tool.PictureRows
import studio.surfaces.tool.PictureRows.Entry
import studio.surfaces.tool.PictureRows.Span

internal class ClockLanesTest {
    private val photo = PictureRows(listOf(
        Entry(2, "r7", "A", Span(10)),
        Entry(4, "r9", "B", Span(11, 30)),
        Entry(5, "r10", "C", Span(16)),
        Entry(6, "r12", "D"),
    ))
    private val register = ClockModel.photograph("R", photo)
    private val single = Lane("M", listOf(Mark<String>("E", Span(10))))
    private val table = Lane("S", listOf(Mark("F", Span(24), "s3")))
    private val model = ClockModel(listOf(register, single, table))
    private val clock = ClockLanes(model, true, true)

    @Test fun groupsDotsAndBarShareOneTransform() {
        assertEquals(listOf("R", "M", "S"), model.lanes.map { it.label })
        assertEquals(listOf("A", "B", "C"), register.statements.map { it.words })
        assertEquals(listOf(2, 1, 1), model.lanes.map { lane -> lane.statements.count { it.dot } })
        for (scale in listOf(1.0, 2.5)) {
            val dots = mutableListOf<Double>()
            val bars = mutableListOf<Pair<Double, Double>>()
            clock.draw(Axis(10.0, scale),
                { _, _, x, _ -> dots.add(x) },
                { _, _, x, y, _ -> bars.add(x to y) })
            assertEquals(listOf(0.0, 6 * scale, 0.0, 14 * scale), dots)
            assertEquals(listOf(scale to 20 * scale), bars)
        }
    }

    @Test fun crossLaneDotsSubmitOnceInEitherOrder() {
        val a = Hit(0, 0)
        val b = Hit(2, 0)
        for ((start, end) in listOf(a to b, b to a)) {
            val attempt = ClockLanes(model, false, true)
            val sent = mutableListOf<Answer<String>>()
            assertTrue(attempt.tapDot(start))
            assertNull(attempt.answer)
            assertFalse(attempt.tapDot(Hit(0, 1)))
            assertTrue(attempt.tapDot(end))
            val shown = requireNotNull(attempt.answer)
            assertTrue(attempt.submit(shown) {
                assertFalse(attempt.submit(shown, sent::add))
                sent.add(it)
            })
            assertFalse(attempt.submit(shown, sent::add))
            assertEquals(listOf(Time(10, 24)), sent)
        }
    }

    @Test fun onlyRowsCanSupplyARowAndBarsAreNeverEndpoints() {
        val rows = ClockLanes(model, true, false)
        assertFalse(rows.tapDot(Hit(0, 0)))
        assertFalse(rows.pickRow(Hit(1, 0)))
        assertTrue(rows.pickRow(Hit(0, 1)))
        assertEquals(Row("r9"), rows.answer)
        assertFalse(clock.tapDot(Hit(0, 1)))
        assertFalse(clock.tapDot(Hit(-1, 2)))
        assertFalse(clock.pickRow(Hit(0, 3)))
        assertFalse(ClockLanes(model, false, true).pickRow(Hit(0, 1)))
    }

    @Test fun changedSelectionInvalidatesOldPreviewAndRefusalAllowsEditing() {
        assertTrue(clock.pickRow(Hit(0, 1)))
        val old = requireNotNull(clock.answer)
        assertFalse(clock.submit(old) { false })
        assertTrue(clock.tapDot(Hit(0, 0)))
        assertNull(clock.answer)
        assertTrue(clock.tapDot(Hit(1, 0)))
        assertEquals(Time(10, 10), clock.answer)
        assertFalse(clock.submit(old) { error("stale") })
        assertTrue(clock.pickRow(Hit(2, 0)))
        assertNull(clock.second)
        assertTrue(clock.submit(requireNotNull(clock.answer)) { it == Row("s3") })
    }

    @Test fun sourcesAreBoundedAndSnapshotted() {
        val input = mutableListOf(single)
        val one = ClockModel(input)
        input.clear()
        assertEquals(1, one.lanes.size)
        assertEquals(4, ClockModel(List(4) { single }).lanes.size)
        assertThrows(IllegalArgumentException::class.java) { ClockModel(input) }
        assertThrows(IllegalArgumentException::class.java) { ClockModel(List(5) { single }) }
        assertThrows(IllegalArgumentException::class.java) { Lane("x", listOf(Mark<String>("x", Span(1, 2)))) }
        assertThrows(IllegalArgumentException::class.java) { Lane("x", single.statements + table.statements) }
        assertThrows(IllegalArgumentException::class.java) { Lane("x", table.statements + table.statements) }
    }
}
