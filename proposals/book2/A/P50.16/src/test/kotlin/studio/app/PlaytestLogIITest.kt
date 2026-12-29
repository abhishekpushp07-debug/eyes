package studio.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.playtest.PlaytestLogII
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.BetaFeedback.Event

class PlaytestLogIITest {
    @get:Rule val temporary = TemporaryFolder()
    private val log = checkNotNull(PlaytestLogII.open(true))

    private fun day() {
        assertTrue(log.opened(1_000, 1_150))
        assertTrue(log.waited(1_200, 1_900, false))
        assertTrue(log.hinted(0))
        assertTrue(log.hinted(1))
        assertTrue(log.timedOut(2))
        assertTrue(log.resumed(3, 2_000, 2_850))
        assertTrue(log.coached(4))
        assertTrue(log.waited(3_000, 3_125, true))
        assertTrue(log.opened(3_200, 3_200))
    }

    @Test fun nonBetaCannotStartRecordingAndEmptySessionCreatesNothing() {
        assertNull(PlaytestLogII.open(false))
        assertNull(log.export(temporary.root))
        assertEquals(0, temporary.root.listFiles()?.size)
    }

    @Test fun scriptedDayIsNumbersOnlyAndOneExplicitFile() {
        day()
        assertEquals(0, temporary.root.listFiles()?.size)
        val file = checkNotNull(log.export(temporary.root))
        assertEquals(listOf(file), temporary.root.listFiles()?.toList())
        val expected = "log\n1 150\n2 700 0\n3 0\n3 1\n4 2\n5 3 850\n6 4\n2 125 1\n1 0\n"
        assertTrue(expected.toByteArray().contentEquals(file.readBytes()))
        assertTrue(file.readText().removePrefix("log\n").all { it in "0123456789 \n" })
    }

    @Test fun separateSnapshotsNeverRewritePreviousExports() {
        assertTrue(log.hinted(1))
        val early = checkNotNull(log.snapshot())
        val original = checkNotNull(log.export(temporary.root))
        assertTrue(log.hinted(2))
        val later = checkNotNull(log.export(temporary.root))
        assertEquals(listOf(Event.Hint(1)), early)
        assertNotEquals(original, later)
        assertEquals("log\n3 1\n", original.readText())
        assertEquals("log\n3 1\n3 2\n", later.readText())
        assertEquals(2, temporary.root.listFiles()?.size)
    }

    @Test fun invalidDestinationNeverOverwritesAnotherFileOrConsumesTheLog() {
        day()
        val other = temporary.newFile("existing.txt")
        other.writeText("unchanged")
        assertNull(log.export(other))
        assertEquals("unchanged", other.readText())
        assertNull(log.export(File(temporary.root, "absent")))
        assertEquals(1, temporary.root.listFiles()?.size)
        assertTrue(checkNotNull(log.export(temporary.root)).isFile)
    }

    @Test fun invalidClockPairsOrUnknownNegativeCodesBlockAPartialDay() {
        val actions = listOf<PlaytestLogII.() -> Boolean>(
            { opened(-1, Long.MAX_VALUE) }, { opened(2, 1) }, { waited(5, 4, true) },
            { resumed(0, Long.MAX_VALUE, Long.MIN_VALUE) }, { resumed(-1, 0, 0) },
            { hinted(-1) }, { timedOut(-1) }, { coached(-1) }
        )
        for (bad in actions) {
            val sample = checkNotNull(PlaytestLogII.open(true))
            assertTrue(sample.hinted(0))
            assertFalse(sample.bad())
            assertNull(sample.snapshot())
            assertFalse(sample.hinted(1))
            assertNull(sample.export(temporary.root))
        }
        assertEquals(0, temporary.root.listFiles()?.size)
    }

    @Test fun orderedIntervalsCanUseZeroAndTheLargestElapsedValue() {
        assertTrue(log.opened(Long.MAX_VALUE, Long.MAX_VALUE))
        assertTrue(log.waited(0, Long.MAX_VALUE, true))
        assertTrue(log.resumed(0, 0, 0))
        val file = checkNotNull(log.export(temporary.root))
        assertEquals("log\n1 0\n2 9223372036854775807 1\n5 0 0\n", file.readText())
    }

    @Test fun overflowCannotTurnIntoATruncatedExport() {
        repeat(4096) { assertTrue(log.timedOut(it)) }
        assertEquals(4096, log.snapshot()?.size)
        assertFalse(log.timedOut(4096))
        assertNull(log.snapshot())
        assertNull(log.export(temporary.root))
        assertEquals(0, temporary.root.listFiles()?.size)
    }

    @Test fun retirementPreventsFurtherRecordingAndExport() {
        day()
        log.retire()
        log.retire()
        assertFalse(log.coached(1))
        assertNull(log.snapshot())
        assertNull(log.export(temporary.root))
        assertEquals(0, temporary.root.listFiles()?.size)
    }

    @Test fun optionalFeedbackUsesExactlyTheSameRowsWithoutAnAutomaticExport() {
        day()
        val form = checkNotNull(BetaFeedback.entry(true))
        for (question in BetaFeedback.Question.entries) form.answer(question, BetaFeedback.Answer.Skip)
        val plain = checkNotNull(form.preview { error("unchecked read") })
        val revision = BetaFeedback.Revision()
        form.tick(revision)
        val shown = checkNotNull(form.preview {
            BetaFeedback.Play(revision, checkNotNull(log.snapshot()), listOf(0, 2))
        })
        val file = checkNotNull(form.confirm(shown, revision))
        assertEquals(0, temporary.root.listFiles()?.size)
        val exported = checkNotNull(log.export(temporary.root))
        assertEquals(plain.text + exported.readText() + "route\n0\n2\n", file.text)
        assertFalse(form.checked)
    }
}
