package studio.ui.hub

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.file.Files
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.BetaFeedback.Answer
import studio.ui.hub.beta.BetaFeedback.Event
import studio.ui.hub.beta.BetaFeedback.Play
import studio.ui.hub.beta.BetaFeedback.Question
import studio.ui.hub.beta.BetaFeedback.Revision
import studio.ui.hub.beta.FeedbackHandoff
import studio.ui.hub.beta.FeedbackHandoff.State
import studio.ui.hub.beta.offerFeedback

class FeedbackHandoffTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root get() = temporary.root
    private val form = filled()
    private val revision = Revision()

    private fun filled() = checkNotNull(BetaFeedback.entry(true)).apply {
        for (q in Question.entries) answer(q, Answer.Skip)
    }

    private fun plain() = checkNotNull(form.preview { error("unticked read") })

    private fun attached(): BetaFeedback.Preview {
        form.tick(revision)
        return checkNotNull(form.preview { Play(revision, listOf(Event.Hint(2)), listOf(3, 0, 3)) })
    }

    private fun reject(shown: BetaFeedback.Preview, current: Revision? = null) {
        val actual = form.offerFeedback(shown, current, root) { error("unexpected handoff") }
        assertEquals(FeedbackHandoff(State.Rejected), actual)
    }

    @Test fun onePlainFileExistsOnlyInsideTheExplicitChooserCall() {
        val shown = plain()
        val neighbour = temporary.newFile("feedback.txt").apply { writeText("existing") }
        val offered = mutableListOf<File>()
        assertEquals(listOf(neighbour), root.listFiles()?.toList())
        val outcome = form.offerFeedback(shown, null, root) { file ->
            offered.add(file)
            assertEquals("feedback.txt", file.name)
            assertEquals(root, file.parentFile.parentFile)
            assertEquals(listOf(file), file.parentFile.listFiles()?.toList())
            assertTrue(shown.text.encodeToByteArray().contentEquals(file.readBytes()))
            assertFalse(file.readText().contains("\nlog\n"))
            assertFalse(file.readText().contains("\nroute\n"))
            true
        }
        assertEquals(FeedbackHandoff(State.Accepted), outcome)
        assertFalse(offered.single().exists())
        assertEquals(listOf(neighbour), root.listFiles()?.toList())
        assertEquals("existing", neighbour.readText())
        reject(shown)
    }

    @Test fun attachmentComesOnlyFromTheDisplayedRevisionAndIsConsumedBeforeTheCallback() {
        val shown = attached()
        assertTrue(shown.text.endsWith("log\n3 2\nroute\n3\n0\n3\n"))
        val result = form.offerFeedback(shown, revision, root) {
            assertFalse(form.checked)
            reject(shown, revision)
            assertEquals(shown.text, it.readText())
            true
        }
        assertEquals(FeedbackHandoff(State.Accepted), result)
        reject(shown, revision)
        assertEquals(0, root.listFiles()?.size)
    }

    @Test fun forgedEqualForeignAndSupersededPreviewsHaveNoAuthority() {
        val first = plain()
        val current = plain()
        val other = checkNotNull(filled().preview { null })
        reject(first)
        reject(other)
        reject(BetaFeedback.Preview(current.text))
        reject(BetaFeedback.Preview("not a preview"))
        assertEquals(0, root.listFiles()?.size)
        assertEquals(State.Accepted, form.offerFeedback(current, null, root) { true }.state)
    }

    @Test fun untickWrongRevisionEditAndRetirementPreventSharing() {
        val withdrawn = attached()
        form.tick(null)
        reject(withdrawn, revision)
        val stale = attached()
        reject(stale, Revision())
        reject(stale, revision)
        val edited = plain()
        form.answer(Question.Hints, Answer.No)
        reject(edited)
        val retired = attached()
        form.retire()
        reject(retired, revision)
        assertEquals(0, root.listFiles()?.size)
    }

    @Test fun cancellationDoesNotRetryOrCarryConsentIntoTheNextAttempt() {
        val shown = attached()
        val result = form.offerFeedback(shown, revision, root) { false }
        assertEquals(FeedbackHandoff(State.Cancelled), result)
        reject(shown, revision)
        assertFalse(form.checked)
        assertFalse(plain().text.contains("\nlog\n"))
        assertEquals(0, root.listFiles()?.size)
    }

    @Test fun inaccessibleStagingConsumesTheActionAndLeavesExistingFilesAlone() {
        val existing = temporary.newFile("existing").apply { writeText("unchanged") }
        val link = root.resolve("link")
        Files.createSymbolicLink(link.toPath(), root.toPath())
        for (destination in listOf(existing, root.resolve("absent"), link)) {
            val shown = attached()
            val outcome = form.offerFeedback(shown, revision, destination) { error("unexpected offer") }
            assertEquals(FeedbackHandoff(State.Unavailable), outcome)
            reject(shown, revision)
            assertFalse(form.checked)
        }
        assertEquals("unchanged", existing.readText())
        assertEquals(2, root.listFiles()?.size)
    }

    @Test fun exceptionsFromTheChooserPropagateAfterCleanupAndCannotReplay() {
        val failures = listOf(IOException(), InterruptedIOException(), CancellationException(), IllegalStateException())
        for (failure in failures) {
            val shown = plain()
            val thrown = assertThrows(Exception::class.java) {
                form.offerFeedback(shown, null, root) { throw failure }
            }
            assertSame(failure, thrown)
            assertEquals(0, root.listFiles()?.size)
            reject(shown)
        }
    }

    @Test fun cleanupIsNonrecursiveAndReportsAStagingRemnantWithoutRetrying() {
        val shown = plain()
        val result = form.offerFeedback(shown, null, root) {
            it.parentFile.resolve("foreign").writeText("preserve")
            true
        }
        assertEquals(FeedbackHandoff(State.Accepted, cleanupPending = true), result)
        val remaining = checkNotNull(root.listFiles()?.single()?.listFiles()?.single())
        assertEquals("foreign", remaining.name)
        assertEquals("preserve", remaining.readText())
        reject(shown)
    }

    @Test fun cleanupTroubleCannotHideAnInterruptedChooser() {
        val interrupted = InterruptedIOException()
        val shown = plain()
        val thrown = assertThrows(InterruptedIOException::class.java) {
            form.offerFeedback(shown, null, root) {
                it.parentFile.resolve("foreign").createNewFile()
                throw interrupted
            }
        }
        assertSame(interrupted, thrown)
        reject(shown)
    }
}
