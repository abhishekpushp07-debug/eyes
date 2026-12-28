package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.apps.chat.answer.DetailsAnswer.*

internal class DetailsAnswerTest {
    private val photo = Panel.Photo("image")
    private val message = Panel.Message("group", 8, "Sample")
    private val attempt = Attempt()
    private val action = Offer(attempt, Details(photo), Route.ACT)
    private val question = Offer(attempt, Details(message), Route.CONFIRM)
    private var current: Offer? = action
    private val acts = mutableListOf<Details>()
    private val submitted = mutableListOf<Details>()

    private fun host(lookup: (Details) -> Offer? = { current }) =
        DetailsAnswer("Choose", lookup, { _, target -> acts.add(target) }, { _, target -> submitted.add(target) })

    @Test fun repeatedOpeningOfPhotoActsOnceAcrossPanelOwners() {
        val first = host()
        assertNull(first.open(photo, action))
        assertNull(first.open(photo, action))
        assertNull(host().open(photo, action))
        assertEquals(listOf(Details(photo)), acts)
        assertTrue(submitted.isEmpty())
    }

    @Test fun missingCaptureYieldsOneLocalizedLineAndKnownRowsKeepTheirOrder() {
        assertEquals(listOf("Unknown"), DetailsAnswer.photoRows(null, null, " ", "Unknown"))
        assertEquals(listOf("A", "B", "C"), DetailsAnswer.photoRows("A", "B", "C", "Unknown"))
        assertEquals(listOf("B"), DetailsAnswer.photoRows(null, "B", null, "Unknown"))
    }

    @Test fun messageConfirmationUsesExactOccurrenceAndOnlyOnce() {
        current = question
        val panel = host()
        val button = requireNotNull(panel.open(message, question))
        assertEquals("Choose", button.label)
        assertTrue(submitted.isEmpty())
        assertTrue(button.confirm())
        assertFalse(button.confirm())
        assertNull(panel.open(message, question))
        assertEquals(listOf(Details(message)), submitted)
        assertTrue(acts.isEmpty())
    }

    @Test fun messageCanActAndPhotoCanRequireConfirmation() {
        val messageAction = question.copy(route = Route.ACT)
        current = messageAction
        assertNull(host().open(message, messageAction))
        assertEquals(listOf(Details(message)), acts)
        val photoQuestion = action.copy(attempt = Attempt(), route = Route.CONFIRM)
        current = photoQuestion
        assertTrue(requireNotNull(host().open(photo, photoQuestion)).confirm())
        assertEquals(listOf(Details(photo)), submitted)
    }

    @Test fun unlistedWrongOrAmbiguousPanelsHaveNoAction() {
        val panel = host()
        assertNull(panel.open(message, action))
        assertNull(panel.open(photo, null))
        current = null
        assertNull(panel.open(photo, action))
        val blank = message.copy(displayed = "  ")
        current = question.copy(target = Details(blank))
        assertNull(panel.open(blank, current))
        assertTrue(acts.isEmpty() && submitted.isEmpty())
    }

    @Test fun recycledRowRetryAndDismissalRevokeOldButton() {
        current = question
        val panel = host()
        val old = requireNotNull(panel.open(message, question))
        current = question.copy(target = Details(message.copy(sequence = 9)))
        assertFalse(old.confirm())
        current = question
        val retry = requireNotNull(panel.open(message, question))
        current = question.copy(attempt = Attempt())
        assertFalse(retry.confirm())
        val dismissed = requireNotNull(panel.open(message, current))
        panel.dismiss()
        assertFalse(dismissed.confirm())
        val fresh = requireNotNull(panel.open(message, current))
        dismissed.dismiss()
        assertTrue(fresh.confirm())
        assertEquals(listOf(Details(message)), submitted)
    }

    @Test fun acceptanceBlocksReentryAndRefusalNeedsANewOpening() {
        current = question
        val sibling = host()
        var accept = false
        val panel = DetailsAnswer("Choose", { current }, { _, _ -> error("act") }) { id, _ ->
            assertSame(attempt, id)
            assertNull(sibling.open(message, question))
            accept
        }
        val first = requireNotNull(panel.open(message, question))
        assertFalse(first.confirm())
        assertFalse(first.confirm())
        accept = true
        assertTrue(requireNotNull(panel.open(message, question)).confirm())
        assertNull(sibling.open(message, question))
        assertEquals(2L, attempt.dispatches)
    }

    @Test fun dismissalDuringLookupCannotPublishOrSend() {
        current = question
        lateinit var panel: DetailsAnswer
        var dismiss = true
        panel = host {
            if (dismiss) panel.dismiss()
            current
        }
        assertNull(panel.open(message, question))
        dismiss = false
        val button = requireNotNull(panel.open(message, question))
        dismiss = true
        assertFalse(button.confirm())
        assertTrue(submitted.isEmpty())
    }

    @Test fun siblingRefusalAlsoRetiresPreviouslyOpenedConfirmations() {
        current = question
        val owner = host()
        val stale = requireNotNull(owner.open(message, question))
        val sibling = DetailsAnswer("Choose", { current }, { _, _ -> error("act") }, { _, _ -> false })
        assertFalse(requireNotNull(sibling.open(message, question)).confirm())
        assertFalse(stale.confirm())
        assertTrue(requireNotNull(owner.open(message, question)).confirm())
        assertEquals(listOf(Details(message)), submitted)
    }

    @Test fun siblingRefusalDuringLookupInvalidatesOldSnapshot() {
        val sibling = DetailsAnswer("Choose", { action }, { _, _ -> false }, { _, _ -> error("confirm") })
        val panel = host {
            sibling.open(photo, action)
            action
        }
        assertNull(panel.open(photo, action))
        assertTrue(acts.isEmpty())
        assertNull(host().open(photo, action))
        assertEquals(listOf(Details(photo)), acts)
    }

    @Test fun interruptedAcknowledgmentCannotRepeatACommittedAction() {
        val panel = DetailsAnswer("Choose", { action }, { _, target ->
            acts.add(target)
            error("lost acknowledgment")
        }, { _, _ -> error("confirm") })
        assertThrows(IllegalStateException::class.java) { panel.open(photo, action) }
        assertNull(host().open(photo, action))
        assertEquals(listOf(Details(photo)), acts)
    }
}
