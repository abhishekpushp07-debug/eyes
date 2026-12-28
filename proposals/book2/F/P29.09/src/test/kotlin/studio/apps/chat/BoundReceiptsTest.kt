package studio.apps.chat

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.BoundReceipts
import studio.apps.chat.live.BoundReceipts.Binding
import studio.apps.chat.live.BoundReceipts.Change
import studio.apps.chat.live.BoundReceipts.Saved
import studio.kernel.StoryInstant

internal class BoundReceiptsTest {
    private val sent = StoryInstant(1_439)
    private val read = Binding("thread/episode/7", sent, Receipt.READ, 250)
    private val at = sent + 1L

    private fun BoundReceipts.tick(ms: Long) = advance(ms, at, true, true, false) { true }

    // Round-trip only synthetic checkpoint fields. No persistence service or retained object identity.
    private fun Saved.reload(): BoundReceipts {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            it.writeUTF(binding.occurrence)
            it.writeLong(binding.sent.epochMinute)
            it.writeUTF(binding.target.name)
            it.writeLong(binding.delayMs)
            it.writeLong(remainingMs)
            it.writeBoolean(reached != null)
            if (reached != null) it.writeLong(reached.epochMinute)
        }
        val copy = DataInputStream(buffer.toByteArray().inputStream()).use {
            val b = Binding(it.readUTF(), StoryInstant(it.readLong()), Receipt.valueOf(it.readUTF()), it.readLong())
            Saved(b, it.readLong(), if (it.readBoolean()) StoryInstant(it.readLong()) else null)
        }
        return assertNotNull(BoundReceipts.open(binding, 0, copy))
    }

    @Test fun sentStaysSingleAfterTenMinutesAndInHistory() {
        val outgoing = assertNotNull(BoundReceipts.open(read.copy(target = Receipt.SENT), 0))
        assertNull(outgoing.tick(600_000))
        for (row in listOf(outgoing, outgoing.saved.reload())) {
            assertNull(row.tick(Long.MAX_VALUE))
            assertEquals(Receipt.SENT, row.status)
            var marks = 0
            row.draw(true, { _, _ -> marks++ }, { _, _ -> error("Unexpected dot") })
            assertEquals(1, marks)
        }
    }

    @Test fun exactVirtualBoundaryAcrossRestartPublishesOnce() {
        val outgoing = assertNotNull(BoundReceipts.open(read, 100))
        assertNull(outgoing.tick(340))
        assertNull(outgoing.tick(339))
        val row = outgoing.saved.reload()
        assertEquals(10L, row.saved.remainingMs)
        assertNull(row.tick(9))
        assertEquals(Receipt.DELIVERED, row.status)
        assertEquals("Not read", row.info().last())
        assertEquals(Change(Receipt.READ, true, "receipt"), row.tick(10))
        assertNull(row.tick(10))
        assertNull(row.tick(11))
        val history = row.saved.reload()
        assertNull(history.tick(600_000))
        assertEquals(Receipt.READ, history.status)
        assertEquals(listOf("Sent 1 Jan 1970 · 23:59", "Delivered 1 Jan 1970 · 23:59", "Read 2 Jan 1970 · 00:00"),
            history.info())
    }

    @Test fun failedCommitAndReentryCannotPublish() {
        val row = assertNotNull(BoundReceipts.open(read, 0))
        assertNull(row.advance(250, at, true, true, false) {
            assertNull(row.tick(250))
            false
        })
        assertEquals(Receipt.DELIVERED, row.status)
        assertEquals(Change(Receipt.READ, true, "receipt"), row.tick(251))
        assertNull(row.saved.reload().tick(1))
    }

    @Test fun delayedDeliveryIsGreyAndQuiet() {
        val row = assertNotNull(BoundReceipts.open(read.copy(target = Receipt.DELIVERED), 0))
        assertEquals(Receipt.SENT, row.status)
        assertEquals("Not delivered", row.info()[1])
        assertEquals(Change(Receipt.DELIVERED, true, null), row.tick(250))
        assertNull(row.tick(600_000))
        assertEquals("Delivered 2 Jan 1970 · 00:00", row.saved.reload().info()[1])
    }

    @Test fun offscreenAndNoTickSkinsRetireTheCue() {
        for ((visible, ticks) in listOf(false to true, true to false)) {
            val row = assertNotNull(BoundReceipts.open(read, 0))
            assertNull(row.advance(250, at, visible, ticks, false) { true })
            assertNull(row.tick(251))
            assertEquals(Receipt.READ, row.status)
        }
    }

    @Test fun zeroWaitAndReducedMotion() {
        val row = assertNotNull(BoundReceipts.open(read.copy(delayMs = 0), Long.MAX_VALUE))
        val change = row.advance(Long.MAX_VALUE, sent, true, true, true) { true }
        assertEquals(Change(Receipt.READ, false, "receipt"), change)
        assertNull(row.tick(Long.MAX_VALUE))
    }

    @Test fun refusesMismatchedAndImpossibleCheckpoints() {
        val point = Saved(read, 3, null)
        assertNull(BoundReceipts.open(read.copy(occurrence = "other"), 0, point))
        assertNull(BoundReceipts.open(read.copy(target = Receipt.SENT), 0, point))
        assertNull(BoundReceipts.open(read, 0, point.copy(reached = sent)))
        assertNull(BoundReceipts.open(read, 0, point.copy(remainingMs = 251)))
        assertNull(BoundReceipts.open(read, 0, point.copy(remainingMs = -1)))
        assertNull(BoundReceipts.open(read.copy(delayMs = -1), 0))
        assertNull(BoundReceipts.open(read.copy(sent = StoryInstant(Long.MIN_VALUE)), 0))
        assertNull(BoundReceipts.open(read, 0, Saved(read, 0, StoryInstant(Long.MAX_VALUE))))
        val before = sent + -1L
        assertNull(BoundReceipts.open(read, 0, Saved(read, 0, before)))
        val live = assertNotNull(BoundReceipts.open(read, 0))
        assertNull(live.advance(250, before, true, true, false) { error("Invalid chronology") })
        assertEquals(Receipt.DELIVERED, live.status)
    }
}
