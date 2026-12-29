package studio.stress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import studio.stress.StressWorkload.Paper

class StressWorkloadTest {
    private val sample = StressWorkload(listOf(7, 3, 5))

    @Test fun deterministicForEquivalentFormInventories() {
        val again = StressWorkload(listOf(3, 5, 7))
        assertEquals(sample.threads, again.threads)
        assertEquals(sample.pictureSlots, again.pictureSlots)
        assertEquals(sample.pins, again.pins)
        assertEquals(sample.papers, again.papers)
        assertEquals(sample.recordingLines, again.recordingLines)
        assertEquals(sample.calls, again.calls)
        assertEquals(sample.scenes, again.scenes)
        assertEquals(sample.questions, again.questions)
    }

    @Test fun oneHeavyThreadAllPictureSlotsAndEveryPinResolve() {
        assertEquals(List(40) { if (it == 0) 3050 else 50 }, sample.threads.map { it.size })
        val rows = sample.threads.flatten()
        assertEquals(5000, rows.size)
        for (row in rows) assertSame(row, sample.threads[row.thread][row.row])
        assertEquals((0..199).toList(), rows.mapNotNull { it.picture })
        assertEquals((0..199).toList(), sample.pictureSlots.toList())
        assertEquals(300, sample.pins.distinct().size)
        sample.pins.forEachIndexed { index, pin -> assertSame(rows[index], pin) }
    }

    @Test fun mixedPapersAndRemainingCounts() {
        assertEquals(mapOf(Paper.TYPED to 20, Paper.SCAN to 20, Paper.CAPTURE to 20),
            sample.papers.groupingBy { it }.eachCount())
        assertEquals(800, sample.recordingLines.count())
        assertEquals(50, sample.calls.count())
        assertEquals(30, sample.scenes.count())
    }

    @Test fun oneQuestionPerDeclaredFormWithNoAliasing() {
        val forms = mutableListOf(5, 7, 3)
        val workload = StressWorkload(forms)
        forms.clear()
        assertEquals(listOf(3, 5, 7), workload.questions)
        for (invalid in listOf(emptyList(), listOf(-1), listOf(7, 5, 7))) {
            assertFailsWith<IllegalArgumentException> { StressWorkload(invalid) }
        }
    }

    @Test fun searchReturnsEachWholeTokenHitOnce() {
        assertEquals(sample.threads.first(), sample.search("t0").toList())
        assertEquals(sample.threads.map { it[9] }, sample.search("r9").toList())
        assertSame(sample.threads.last().last(), sample.search("extra39n49").single())
        assertEquals(0, sample.search("extra").count())
    }
}
