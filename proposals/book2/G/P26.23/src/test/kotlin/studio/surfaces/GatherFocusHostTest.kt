package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GatherFocusHostTest {
    private data class Action(val label: String)

    private val first = Action("Remove")
    private val second = Action("Remove")
    private val send = Action("Send 2")
    private val host = GatherFocusHost<Action>()
    private val events = mutableListOf<Action?>()
    private var pending: Action? = second

    private fun record(action: Action?): Boolean {
        pending = null
        return events.add(action)
    }

    private fun mount(action: Action) = host.attach(action, { pending }, ::record)

    private fun overlap(target: Action, detachBeforeReply: Boolean) {
        pending = target
        val old = mount(target)
        val miss = checkNotNull(old.issue())
        assertFalse(miss(false))
        val retry = checkNotNull(old.issue())
        val live = mount(target)
        assertFalse(retry(true))
        assertNull(old.issue())
        assertFalse(old.userFocus(false))
        assertFalse(old.userFocus(true))
        val request = checkNotNull(live.issue())
        if (detachBeforeReply) old.dispose()
        assertFalse(miss(true))
        assertFalse(retry(true))
        assertSame(target, pending)
        assertTrue(events.isEmpty())
        assertTrue(request(true))
        old.dispose()
        old.dispose()
        assertFalse(request(true))
        assertNull(live.issue())
        assertSame(target, events.single())
        assertTrue(live.userFocus(false))
        assertNull(events.last())
    }

    @Test fun lateChipDetachBeforeReply() = overlap(second, true)
    @Test fun lateChipDetachAfterReply() = overlap(second, false)
    @Test fun lateCountDetachBeforeReply() = overlap(send, true)
    @Test fun lateCountDetachAfterReply() = overlap(send, false)

    @Test fun equalLabelsDoNotTransferTheRequest() {
        val old = mount(second)
        val late = checkNotNull(old.issue())
        val other = mount(first)
        assertNull(other.issue())
        assertFalse(late(true))
        assertSame(second, pending)
        assertTrue(other.userFocus(true))
        assertSame(first, events.single())
    }

    @Test fun lateRepliesAfterNewMissNeverStealRetry() {
        val old = mount(second)
        val stale = checkNotNull(old.issue())
        val live = mount(second)
        val early = checkNotNull(live.issue())
        val newest = checkNotNull(live.issue())
        assertFalse(newest(false))
        assertFalse(stale(true))
        assertFalse(early(true))
        assertFalse(newest(true))
        val retry = checkNotNull(live.issue())
        old.dispose()
        assertSame(second, pending)
        assertTrue(events.isEmpty())
        assertTrue(retry(true))
        assertSame(second, events.single())
    }

    @Test fun realMovementWinsOverDelayedRestoration() {
        val late = checkNotNull(mount(second).issue())
        val neighbour = GatherFocusHost<Action>().attach(first, { pending }, ::record)
        assertTrue(neighbour.userFocus(true))
        assertFalse(late(true))
        assertSame(first, events.single())
    }

    @Test fun realBlurSurvivesOldDetach() {
        val old = mount(second)
        val live = mount(second)
        val restore = checkNotNull(live.issue())
        old.dispose()
        assertTrue(live.userFocus(false))
        assertFalse(restore(true))
        assertNull(events.single())
    }

    @Test fun disposingNewestNeverReactivatesPredecessor() {
        val old = mount(second)
        val firstReply = checkNotNull(old.issue())
        val live = mount(second)
        val secondReply = checkNotNull(live.issue())
        live.dispose()
        assertNull(old.issue())
        assertNull(live.issue())
        assertFalse(firstReply(true))
        assertFalse(secondReply(true))
        assertFalse(live.userFocus(true))
        assertSame(second, pending)
        old.dispose()
        assertTrue(checkNotNull(mount(second).issue())(true))
        assertSame(second, events.single())
    }

    @Test fun replacementDuringLookupRetiresIssuer() {
        val old = host.attach(second, {
            mount(second)
            pending
        }, ::record)
        assertNull(old.issue())
        assertTrue(events.isEmpty())
    }

    @Test fun replacementDuringCompletionRevokesSameDestination() {
        var replace = false
        val old = host.attach(second, {
            if (replace) mount(second)
            pending
        }, ::record)
        val late = checkNotNull(old.issue())
        replace = true
        assertFalse(late(true))
        assertTrue(events.isEmpty())
        assertSame(second, pending)
    }

    @Test fun blurDuringLookupBeatsEvenACachedDestination() {
        lateinit var live: GatherFocusHost<Action>.Attachment
        var blur = false
        live = host.attach(second, {
            val cached = pending
            if (blur) assertTrue(live.userFocus(false))
            cached
        }, ::record)
        val old = checkNotNull(live.issue())
        blur = true
        assertFalse(old(true))
        assertNull(events.single())
        assertNull(pending)
    }

    @Test fun nestedMissDuringCompletionInvalidatesOldSuccess() {
        lateinit var live: GatherFocusHost<Action>.Attachment
        var nested = false
        live = host.attach(second, {
            if (nested) {
                nested = false
                assertFalse(checkNotNull(live.issue())(false))
            }
            pending
        }, ::record)
        val old = checkNotNull(live.issue())
        nested = true
        assertFalse(old(true))
        assertSame(second, pending)
        assertTrue(checkNotNull(live.issue())(true))
        assertSame(second, events.single())
    }
}
