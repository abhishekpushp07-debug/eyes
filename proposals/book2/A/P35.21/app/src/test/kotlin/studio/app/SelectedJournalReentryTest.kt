package studio.app

import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.Hash
import studio.kernel.Outcome

/** All callbacks run on one thread with an unchanged frame, stream and playback. */
internal class SelectedJournalReentryTest {
    private val stream = MutableStateFlow(Any())
    private var primary = "a"
    private var reads = 0
    private var nextPlayback: () -> Unit = {}
    private val journal = SelectedJournal(
        stream.value,
        { stream },
        {
            val callback = nextPlayback
            nextPlayback = {}
            callback()
            7L
        },
        {
            reads++
            Outcome.Ok(primary)
        },
        { if (it == "a") listOf<Any>("a") else listOf<Any>(1) },
    )

    private fun observe() = journal.observe(stream.value, 1) { _, _ -> }
    private fun finish() = journal.finish(stream.value, 1, { it.encodeToByteArray() }, Hash::fnv1a64)

    @Test fun finalPlaybackCannotReturnTheSameCountsTwice() {
        observe()
        val publications = mutableListOf<Map<*, *>>()
        val outer = journal.finish(stream.value, 1, { saved ->
            nextPlayback = {
                try {
                    publications.add(finish())
                } catch (failure: IllegalStateException) {
                    assertEquals("Reentrant journal access", failure.message)
                }
            }
            saved.encodeToByteArray()
        }, Hash::fnv1a64)
        publications.add(outer)
        assertEquals(listOf(mapOf(String::class to 1)), publications)
        assertEquals(2, reads)
        assertThrows(IllegalStateException::class.java) { finish() }
    }

    @Test fun finalPlaybackCannotAcceptAndThenOverwriteAnotherKind() {
        val accepted = mutableListOf<String>()
        journal.observe(stream.value, 1) { _, _ ->
            nextPlayback = {
                primary = "b"
                try {
                    observe()
                    accepted.add(primary)
                } catch (failure: IllegalStateException) {
                    assertEquals("Reentrant journal access", failure.message)
                } finally {
                    primary = "a"
                }
            }
        }
        accepted.add(primary)
        assertEquals(mapOf(String::class to 1), finish())
        assertEquals(listOf("a"), accepted)
        assertEquals(2, reads)
    }

    @Test fun uncaughtReentryLeavesTheOwnerFreeToRetry() {
        val failure = assertThrows(IllegalStateException::class.java) {
            journal.observe(stream.value, 1) { _, _ -> observe() }
        }
        assertEquals("Reentrant journal access", failure.message)
        assertEquals(1, reads)
        primary = "b"
        observe()
        assertEquals(mapOf(Int::class to 1), finish())
        assertEquals(3, reads)
    }
}
