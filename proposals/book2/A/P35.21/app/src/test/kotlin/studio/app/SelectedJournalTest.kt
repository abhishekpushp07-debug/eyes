package studio.app

import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.TitleId

/** Raw values exercise selection and accounting without standing in for the engine's journal codec. */
internal class SelectedJournalTest {
    private val stream = MutableStateFlow(7L to 1)
    private var selected = stream
    private var primary: Outcome<String> = Outcome.Ok("a")
    private var reads = 0
    private var onRead: () -> Unit = {}
    private val journal = SelectedJournal(
        stream.value,
        { selected },
        { it.first },
        {
            reads++
            onRead()
            primary
        },
        { text -> text.map { if (it == 't') SeasonId("timeout") else TitleId(it.toString()) } },
    )

    private fun observe() = journal.observe(stream.value, stream.value.second) { _, _ -> }

    private fun finish() = journal.finish(
        stream.value,
        stream.value.second,
        { it.encodeToByteArray() },
        { Hash.fnv1a64(it) },
    )

    @Test fun sameCountDifferentSelectedSessionCannotSupplyOrClose() {
        val foreign = MutableStateFlow(7L to 1)
        selected = foreign
        primary = Outcome.Ok("t")
        val failure = assertThrows(IllegalStateException::class.java) { observe() }
        assertEquals("Replaced session or playback", failure.message)
        selected = stream
        primary = Outcome.Ok("a")
        assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals(0, reads)
    }

    @Test fun sameStoreReplacementRevokesOldPlaybackEvenAfterReturn() {
        observe()
        stream.value = 8L to 1
        assertThrows(IllegalStateException::class.java) { finish() }
        stream.value = 7L to 1
        assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals(1, reads)
    }

    @Test fun selectionLostDuringTheFinalReadCannotPublishCounts() {
        observe()
        onRead = { selected = MutableStateFlow(7L to 1) }
        assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals(2, reads)
    }

    @Test fun lastInputOnlyInCompactedWriteIsNotCountedFromFrameSize() {
        observe()
        stream.value = 7L to 2
        primary = Outcome.Ok("at")
        val failure = assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals("Incomplete final journal", failure.message)
    }

    @Test fun equalLengthDifferentCompactedJournalCannotAuthoriseOldTotals() {
        observe()
        primary = Outcome.Ok("t")
        val failure = assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals("Wrong compacted journal", failure.message)
    }

    @Test fun badPrimaryHasNoFallbackToEarlierObservation() {
        observe()
        primary = Outcome.Err(listOf(Problem(ProblemCode.SAVE_CORRUPT, Severity.ERROR, "bad")))
        val failure = assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals("Invalid primary save", failure.message)
    }

    @Test fun staleCallbackDoesNotRevokeTheStillCurrentPlayback() {
        val old = stream.value
        stream.value = 7L to 3
        primary = Outcome.Ok("aat")
        val failure = assertThrows(IllegalStateException::class.java) { journal.observe(old, 1) { _, _ -> } }
        assertEquals("Stale frame", failure.message)
        assertEquals(0, reads)
        observe()
        observe()
        assertEquals(mapOf(TitleId::class to 2, SeasonId::class to 1), finish())
        assertThrows(IllegalStateException::class.java) { finish() }
        assertEquals(3, reads)
    }

    @Test fun rejectedSourceAndRewrittenPrefixDoNotReplaceEvidence() {
        observe()
        primary = Outcome.Ok("b")
        assertThrows(IllegalStateException::class.java) { observe() }
        primary = Outcome.Ok("at")
        stream.value = 7L to 2
        assertThrows(IllegalStateException::class.java) {
            journal.observe(stream.value, 2) { _, _ -> error("Wrong seed") }
        }
        primary = Outcome.Ok("aa")
        observe()
        assertEquals(mapOf(TitleId::class to 2), finish())
    }
}
