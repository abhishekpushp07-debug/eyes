package studio.sim

import org.junit.Test
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.model.ir.Op
import java.util.BitSet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class CoverageTest {
    @Test
    fun developmentSourcesDefineEveryBranchAndOptionEvenBeforeARun() {
        for (episode in LocalPacks.mini + LocalPacks.season) {
            val coverage = Coverage(episode, emptySet())
            val report = coverage.report()
            val pack = episode.pack
            assertEquals(pack.ops.size, report.total)
            assertEquals(pack.ops.count { it is Op.JumpUnless }, report.branches.size)
            assertEquals(pack.interactions.sumOf { it.options.size }, report.options.size)
            assertTrue(report.options.values.all { it == ZERO })
            assertTrue(report.branches.values.all { it.isEmpty() })
            assertFalse(report.full)
            assertTrue(
                episode.sources.refs.all { ref ->
                    report.unreachable.any { span -> span.file == ref.file && ref.line in span.lines }
                },
            )
        }
    }

    @Test
    fun missingLinesExcludeSharedReachedLinesAndCannotSpanFiles() {
        val sources =
            (FIRST_LINE..LAST_LINE).map { SourceRef("first", it) } + SourceRef("first", FIRST_LINE) +
                SourceRef("next", LAST_LINE)
        val ending = FlagId("END")
        val option = OptionKey(ONE, ZERO)
        val coverage = Coverage(sources, setOf(ZERO), setOf(option), setOf(ending))
        coverage.record(
            BitSet().apply {
                set(ZERO)
                set(LAST_INDEX)
            },
            emptyMap(),
            setOf(ending),
        )
        coverage.branch(ZERO, true)
        coverage.shown(ONE, PinId("p"))
        val early = coverage.report()
        assertFalse(early.full)
        assertEquals(
            listOf(LineSpan("first", UNREACHED_START..UNREACHED_END), LineSpan("next", LAST_LINE..LAST_LINE)),
            early.unreachable,
        )
        assertEquals(ZERO, early.options[option])
        coverage.record(BitSet().apply { set(ZERO, sources.size) }, mapOf(option to TWO), setOf(ending))
        coverage.branch(ZERO, false)
        val full = coverage.report()
        assertTrue(full.full)
        assertEquals(UNIT, full.fraction)
        assertEquals(TWO, full.flags[ending])
        assertEquals(setOf(ending), full.endings)
        assertEquals(setOf(PinId("p")), full.shown[ONE])
        assertEquals(setOf(true), early.branches[ZERO])
    }
}

private const val FIRST_LINE = 60
private const val LAST_INDEX = 7
private const val LAST_LINE = 67
private const val ONE = 1
private const val TWO = 2
private const val UNIT = 1.0
private const val UNREACHED_END = 66
private const val UNREACHED_START = 61
private const val ZERO = 0
