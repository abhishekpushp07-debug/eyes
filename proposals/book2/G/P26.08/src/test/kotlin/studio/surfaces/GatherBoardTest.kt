package studio.surfaces

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Answer
import studio.surfaces.cross.GatherBoard.Checkpoint
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.GatherBoard.SetOf

internal class GatherBoardTest {
    private data class Message(val thread: String, val row: Int)
    private val a = Message("north", 1)
    private val b = Message("east", 1)
    private val c = Message("west", 1)
    private val rows = listOf(a, b, c)
    private val board = GatherBoard<Message>(setOf(1, 3))
    private val host = ReadingA11y(board)
    private val answers = mutableListOf<Answer<Message>>()
    private var reads = 0

    private fun install(source: () -> List<Message>? = { rows }) {
        assertTrue(board.install(requireNotNull(board.prepare())) {
            reads++
            source()
        })
    }

    private fun read(reader: ReadingA11y<Message> = host) =
        reader.gather({ it.thread }, { "Send $it" }, answers::add)

    private fun send(order: List<Message>): Answer<Message> {
        val attempt = GatherBoard<Message>(setOf(3))
        assertTrue(attempt.install(requireNotNull(attempt.prepare())) { rows })
        for (item in order) {
            val request = requireNotNull(attempt.find())
            assertTrue(attempt.attach(request, item))
        }
        assertTrue(attempt.commit(answers::add))
        assertFalse(attempt.commit(answers::add))
        return answers.last()
    }

    @Test fun threeConversationsProduceOneUnorderedAnswerPerAttempt() {
        assertEquals(SetOf(rows.toSet()), send(rows))
        assertEquals(answers.first(), send(rows.reversed()))
        assertEquals(2, answers.size)
    }

    @Test fun partialAnswersRetainSetIdentity() {
        assertEquals(SetOf(setOf(a, b)), send(rows.take(2)))
        assertEquals(SetOf(setOf(a)), send(listOf(a)))
    }

    @Test fun explicitEmptyAndLargestCapacity() {
        install()
        assertNull(requireNotNull(read()).send)
        assertFalse(board.commit(answers::add))
        val optional = GatherBoard<Message>(setOf(0, 2, 4))
        assertEquals(4, optional.capacity)
        assertTrue(optional.install(requireNotNull(optional.prepare())) { rows })
        assertTrue(optional.commit(answers::add))
        assertSame(GatherBoard.Nothing, answers.single())
    }

    @Test fun duplicateInvisibleAmbiguousAndFullAreQuietRefusals() {
        install()
        assertTrue(board.add(a))
        assertFalse(board.add(a.copy()))
        assertEquals(listOf(a), board.chips)
        assertFalse(board.add(Message("south", 8)))
        install { rows + b.copy() }
        assertFalse(board.add(b))
        install()
        assertTrue(board.add(b))
        assertTrue(board.add(c))
        assertNull(board.find())
        install { rows.drop(1) }
        assertFalse(board.commit(answers::add))
        assertTrue(answers.isEmpty())
    }

    private fun pendingRemoval(removed: Boolean) {
        install()
        assertTrue(board.add(a))
        val find = requireNotNull(read()?.find)
        val request = requireNotNull(find())
        val stale = requireNotNull(host.use(request, b))
        val receipt = requireNotNull(board.beginRemove(a))
        val before = board.revision
        val originalReads = reads
        var current = host
        var currentReads = 0
        val other = GatherBoard<Message>(setOf(3))
        assertTrue(other.install(requireNotNull(other.prepare())) { rows })
        assertTrue(other.add(a))
        val foreign = requireNotNull(other.beginRemove(a))

        fun blocked() {
            assertNull(board.find())
            assertNull(find())
            assertNull(board.pending)
            assertFalse(board.attach(request, b))
            assertNull(current.use(request, b))
            assertFalse(stale())
            assertFalse(board.add(b))
            assertNull(board.beginRemove(a))
            assertFalse(board.commit(answers::add))
            assertNull(current.gather({ error("label") }, { error("count") }, answers::add))
            assertEquals(before, board.revision)
            assertEquals(originalReads, reads)
            assertEquals(0, currentReads)
            assertTrue(answers.isEmpty())
        }
        blocked()
        install { error("retired provider") }
        current = ReadingA11y(board)
        blocked()
        install {
            currentReads++
            rows.map { it.copy() }
        }
        host.dispose()
        blocked()
        assertFalse(board.settle(foreign, !removed))
        blocked()
        // Ordinary navigation is outside the selection lock.
        assertTrue(other.settle(foreign, false))
        assertNotNull(other.find())
        blocked()
        assertTrue(board.settle(receipt, removed))
        assertFalse(board.settle(receipt, !removed))
        assertEquals(before + 1, board.revision)
        assertEquals(if (removed) emptyList<Message>() else listOf(a), board.chips)
        assertNull(board.pending)
        assertNull(current.use(request, b))
        assertFalse(board.attach(request, b))
        assertEquals(0, currentReads)
        assertNull(find())
        val next = requireNotNull(requireNotNull(read(current)?.find)())
        assertNotSame(request, next)
        assertEquals(2, currentReads)
        val use = requireNotNull(current.use(next, b))
        assertTrue(use())
        assertFalse(use())
        val reading = requireNotNull(read(current))
        assertEquals(if (removed) "Send 1" else "Send 2", reading.countLabel)
        assertTrue(requireNotNull(reading.send)())
        assertEquals(SetOf(if (removed) setOf(b) else setOf(a, b)), answers.single())
    }

    @Test fun unresolvedEditAcrossDraftsRefused() = pendingRemoval(false)
    @Test fun unresolvedEditAcrossDraftsRemoved() = pendingRemoval(true)

    @Test fun completedRemovalDuringFindValidationStillRequiresANewPress() {
        install()
        assertTrue(board.add(a))
        assertNull(board.findIfCurrent {
            board.settle(requireNotNull(board.beginRemove(a)), false)
        })
        assertNull(board.pending)
        assertEquals(listOf(a), board.chips)
        assertNotNull(requireNotNull(read()?.find)())
    }

    @Test fun writerOwnsTheTicketAcrossRemountAndAcknowledgesOnlyAfterApplyingTheChip() {
        var pending: Any? = null
        var otherRequest: GatherBoard.Request? = null
        assertTrue(board.install(board.prepare()!!) { rows })
        var terminal = false
        lateinit var attempt: GatherBoard<Message>
        attempt = GatherBoard(setOf(1, 3), object : GatherBoard.Writer {
            override val ready get() = pending == null
            override fun reserve(removal: GatherBoard.Removal): Boolean {
                pending = removal
                return true
            }
            override fun record(child: Any, committed: Boolean): Boolean {
                assertSame(pending, child)
                assertEquals(listOf(a), attempt.chips)
                return terminal
            }
            override fun acknowledge(child: Any): Boolean {
                assertSame(pending, child)
                assertTrue(attempt.chips.isEmpty())
                assertNull(attempt.find())
                pending = null
                // Independent navigation may open a different question inside the terminal acknowledgement.
                otherRequest = read()!!.find!!()!!
                assertNull(attempt.find())
                assertNull(attempt.pending)
                return true
            }
        })
        assertTrue(attempt.install(requireNotNull(attempt.prepare())) { reads++; rows })
        assertTrue(attempt.add(a))
        val reading = ReadingA11y(attempt).gather({ it.thread }, Int::toString, answers::add)!!
        val ticket = reading.rows.single().remove()!!
        val next = ReadingA11y(attempt)
        val before = reads
        assertFalse(attempt.settle(ticket, true))
        assertNull(next.gather({ error("lookup") }, Int::toString, answers::add))
        assertNull(attempt.find())
        assertEquals(listOf(a), attempt.chips)
        terminal = true
        assertTrue(attempt.settle(ticket, true))
        assertNull(reading.find!!())
        assertNull(attempt.pending)
        assertEquals(before, reads)
        assertNotNull(next.gather({ it.thread }, Int::toString, answers::add)!!.find!!())
        assertSame(requireNotNull(otherRequest), board.pending)
        assertNotSame(otherRequest, attempt.pending)
    }

    private class Journal(var ticket: Any? = null) : GatherBoard.Journal {
        var result: Boolean? = null
        var accepting = true
        var records = 0
        override val ready get() = ticket == null
        override fun identity(child: Any) = Identity("question", 7).takeIf { child === ticket }
        override fun terminal(child: Any) = result.takeIf { child === ticket }
        override fun reserve(removal: GatherBoard.Removal): Boolean {
            if (!ready) return false
            ticket = removal
            return true
        }

        override fun record(child: Any, committed: Boolean): Boolean {
            if (child !== ticket || result != null) return false
            records++
            result = committed
            return true
        }

        override fun acknowledge(child: Any): Boolean {
            if (!accepting || terminal(child) == null) return false
            ticket = null
            return true
        }
    }

    // Synthetic codec. The real writer owns the atomic reservation, checkpoint and terminal storage.
    private fun roundTrip(saved: Checkpoint<Message>): Checkpoint<Message> {
        val file = File.createTempFile("gather", ".bin")
        try {
            DataOutputStream(file.outputStream()).use { output ->
                fun message(key: Message) {
                    output.writeUTF(key.thread)
                    output.writeInt(key.row)
                }
                output.writeUTF(saved.id.attempt)
                output.writeLong(saved.id.number)
                output.writeInt(saved.chips.size)
                saved.chips.forEach(::message)
                message(saved.item)
                output.writeBoolean(saved.removal)
            }
            return DataInputStream(file.inputStream()).use { input ->
                fun message() = Message(input.readUTF(), input.readInt())
                val id = Identity(input.readUTF(), input.readLong())
                Checkpoint(id, List(input.readInt()) { message() }, message(), input.readBoolean())
            }
        } finally {
            file.delete()
        }
    }

    private fun recover(removal: Boolean, committed: Boolean) {
        val writer = Journal()
        val first = GatherBoard<Message>(setOf(3), writer)
        assertTrue(first.install(first.prepare()!!) { rows })
        assertTrue(first.add(a))
        val old = if (removal) first.beginRemove(a)!! else {
            ReadingA11y(first).beginUse(first.find()!!, b) { eligible ->
                if (eligible()) Any().also { writer.ticket = it } else null
            }!!
        }
        assertFalse(writer.acknowledge(old))
        val saved = roundTrip(first.checkpoint(old)!!)
        val child = if (removal) GatherBoard.Removal() else Any()
        val resumed = Journal(child)
        val current = GatherBoard<Message>(setOf(3), resumed)
        assertFalse(current.restore(saved, old))
        assertFalse(current.restore(saved.copy(id = Identity("prior", 7)), child))
        assertFalse(current.restore(saved.copy(id = Identity("question", 6)), child))
        assertFalse(current.restore(saved.copy(removal = !removal), child))
        assertFalse(current.restore(saved.copy(chips = listOf(a, a)), child))
        assertFalse(current.restore(saved.copy(chips = listOf(b)), child))
        assertTrue(current.restore(saved, child))
        assertFalse(current.restore(saved, child))
        assertEquals(listOf(a), current.chips)
        assertTrue(current.install(current.prepare()!!) { error("retired provider") })
        assertFalse(current.reconcile(child))
        assertFalse(resumed.acknowledge(child))
        assertNull(current.find())
        assertNull(current.pending)
        assertTrue(current.install(current.prepare()!!) {
            reads++
            rows.dropLast(1)
        })
        val reader = ReadingA11y(current)
        assertNull(read(reader))
        assertTrue(resumed.record(child, committed))
        assertFalse(current.reconcile(old))
        assertFalse(current.receive(child, !committed))
        assertTrue(current.reconcile(child))
        assertFalse(current.reconcile(child))
        assertEquals(1, resumed.records)
        assertTrue(resumed.ready)
        assertEquals(0, reads)
        assertNull(current.pending)
        val expected = when {
            !committed -> listOf(a)
            removal -> emptyList()
            else -> listOf(a, b)
        }
        assertEquals(expected, current.chips)
        assertNotNull(read(reader)!!.find!!())
        assertEquals(2, reads)
    }

    @Test fun coldRemovalAfterLostCallback() = recover(true, true)
    @Test fun coldRemovalAfterRefusal() = recover(true, false)
    @Test fun coldAttachmentAfterLostCallback() = recover(false, true)
    @Test fun coldAttachmentAfterRefusal() = recover(false, false)

    @Test fun departureDuringCheckpointCopyCannotRestoreChips() {
        val child = GatherBoard.Removal()
        val writer = Journal(child)
        val attempt = GatherBoard<Message>(setOf(3), writer)
        val chips = object : AbstractList<Message>() {
            override val size = 1
            override fun get(index: Int): Message {
                attempt.depart()
                return a
            }
        }
        val saved = Checkpoint(writer.identity(child)!!, chips, a, true)
        assertFalse(attempt.restore(saved, child))
        assertTrue(attempt.chips.isEmpty())
        assertFalse(writer.ready)
        assertNull(attempt.prepare())
    }

    @Test fun retryOnlyAcknowledgesAnAppliedEditEvenAfterDeparture() {
        val writer = Journal()
        val attempt = GatherBoard<Message>(setOf(3), writer)
        assertTrue(attempt.install(attempt.prepare()!!) { rows })
        assertTrue(attempt.add(a))
        val child = attempt.beginRemove(a)!!
        writer.accepting = false
        assertFalse(attempt.settle(child, true))
        assertTrue(attempt.chips.isEmpty())
        val applied = attempt.revision
        assertFalse(attempt.settle(child, false))
        assertFalse(attempt.reconcile(child))
        assertNull(attempt.find())
        assertEquals(applied, attempt.revision)
        attempt.depart()
        writer.accepting = true
        assertTrue(attempt.reconcile(child))
        assertEquals(1, writer.records)
        assertTrue(writer.ready)
        assertNull(attempt.prepare())
    }

    @Test fun departingBeforeAttachmentReceiptDrainsWriterWithoutRestoringChips() {
        val writer = Journal()
        val attempt = GatherBoard<Message>(setOf(3), writer)
        assertTrue(attempt.install(attempt.prepare()!!) { rows })
        val child = ReadingA11y(attempt).beginUse(attempt.find()!!, a) { eligible ->
            if (eligible()) Any().also { writer.ticket = it } else null
        }!!
        attempt.depart()
        assertFalse(writer.acknowledge(child))
        assertFalse(attempt.receive(Any(), true))
        assertTrue(attempt.receive(child, true))
        assertTrue(writer.ready)
        assertTrue(attempt.chips.isEmpty())
        assertNull(attempt.prepare())
    }

    @Test fun refusalOnFullBoardDoesNotCreateSpace() {
        install()
        rows.forEach { assertTrue(board.add(it)) }
        val reading = requireNotNull(read())
        assertNull(reading.find)
        val ticket = requireNotNull(reading.rows.first().remove())
        assertNull(board.find())
        assertTrue(board.settle(ticket, false))
        assertNull(board.find())
        assertEquals(rows, board.chips)
    }

    @Test fun aSecondFindCannotReadTheProviderOrDisplaceAnOpenRequest() {
        install()
        val request = board.find()!!
        val before = reads
        assertNull(board.find())
        assertEquals(before, reads)
        assertSame(request, board.pending)
        assertTrue(board.attach(request, a))
        assertEquals(listOf(a), board.chips)
    }

    @Test fun settledReplacementInvalidatesOldRequestAndLateInstall() {
        install()
        val old = requireNotNull(board.find())
        val use = requireNotNull(host.use(old, a))
        val late = requireNotNull(board.prepare())
        install { rows.map { it.copy() } }
        assertFalse(board.install(late) { error("late") })
        assertFalse(use())
        assertNull(host.use(old, a))
        val next = requireNotNull(board.find())
        board.cancel(old)
        assertTrue(requireNotNull(host.use(next, a))())
    }

    @Test fun departureRevokesDelayedProviderReceiptAndUse() {
        install()
        assertTrue(board.add(a))
        val old = requireNotNull(host.use(requireNotNull(board.find()), b))
        val edit = requireNotNull(board.beginRemove(a))
        val delayed = requireNotNull(board.prepare())
        val before = reads
        board.depart()
        assertFalse(board.install(delayed) { error("late") })
        assertFalse(board.settle(edit, false))
        assertFalse(old())
        assertNull(board.prepare())
        assertNull(board.find())
        assertNull(read())
        assertEquals(before, reads)
    }

    private fun prepareDuringFind(withdrawn: Boolean) {
        lateinit var delayed: GatherBoard.Install
        install {
            delayed = board.prepare()!!
            if (withdrawn) null else rows
        }
        assertNull(board.findIfCurrent { true })
        assertNull(board.pending)
        assertNull(read())
        assertEquals(1, reads)
        assertTrue(board.install(delayed) { rows })
        assertSame(board.findIfCurrent { true }!!, board.pending)
    }

    @Test fun oldWithdrawalCannotCloseAScheduledReplacement() = prepareDuringFind(true)
    @Test fun oldRowsCannotClaimFindAheadOfAScheduledReplacement() = prepareDuringFind(false)

    @Test fun replacementDuringCopyRejectsStaleUseEvenWhenRowsAreEqual() {
        var replace = false
        install {
            object : AbstractList<Message>() {
                override val size = rows.size
                override fun get(index: Int): Message {
                    if (replace) {
                        replace = false
                        install()
                    }
                    return rows[index]
                }
            }
        }
        val use = requireNotNull(host.use(requireNotNull(board.find()), a))
        replace = true
        assertFalse(use())
        assertTrue(board.chips.isEmpty())
        assertTrue(requireNotNull(host.use(requireNotNull(board.find()), a))())
    }

    @Test fun cancellationKeepsWithdrawalLocalEvenWhenReinstallingTheSameProvider() {
        var reinstall = true
        lateinit var source: () -> List<Message>?
        source = {
            val request = board.pending
            if (request == null) rows else {
                board.cancel(request)
                if (reinstall) assertTrue(board.install(board.prepare()!!, source))
                null
            }
        }
        assertTrue(board.install(board.prepare()!!, source))
        assertNull(host.choices(board.find()!!))
        reinstall = false
        assertNull(host.choices(board.find()!!))
        assertNull(board.prepare())
    }

    @Test fun staleNullResultCannotRevokeSuccessor() {
        install {
            install()
            null
        }
        assertNull(board.find())
        assertNotNull(board.find())
        board.cancel(requireNotNull(board.pending))
        install { null }
        assertNull(board.find())
        assertNull(board.prepare())
    }

    @Test fun disposalInsideUseLeavesQuestionAvailableToReplacement() {
        var dispose = false
        install {
            if (dispose) host.dispose()
            rows
        }
        val request = requireNotNull(board.find())
        val use = requireNotNull(host.use(request, a))
        dispose = true
        assertFalse(use())
        assertNull(host.use(request, a))
        assertTrue(requireNotNull(ReadingA11y(board).use(request, a))())
    }

    @Test fun overlapRetiresOldRowsAndSendBeforeLateDisposal() {
        install()
        assertTrue(board.add(a))
        val old = requireNotNull(read())
        val before = board.revision
        val atMount = reads
        val replacement = ReadingA11y(board)
        assertNull(old.rows.single().remove())
        assertNull(requireNotNull(old.find)())
        assertFalse(requireNotNull(old.send)())
        assertNull(read())
        assertEquals(atMount, reads)
        assertEquals(before, board.revision)
        assertTrue(answers.isEmpty())
        val live = requireNotNull(read(replacement))
        host.dispose()
        assertTrue(requireNotNull(live.send)())
        assertEquals(SetOf(setOf(a)), answers.single())
    }

    @Test fun remountTransfersOpenFindWithoutRevivingAnyPreviousOwner() {
        install()
        val request = requireNotNull(board.find())
        val old = requireNotNull(host.use(request, a))
        val middle = ReadingA11y(board)
        val delayed = requireNotNull(middle.use(request, a))
        val current = ReadingA11y(board)
        val atMount = reads
        assertFalse(old())
        assertFalse(delayed())
        assertNull(host.use(request, a))
        assertNull(middle.use(request, a))
        assertEquals(atMount, reads)
        assertSame(request, board.pending)
        val use = requireNotNull(current.use(request, a))
        middle.dispose()
        host.dispose()
        assertTrue(use())
        assertEquals(listOf(a), board.chips)
    }

    @Test fun overlapDuringOfferAndUseRequiresANewAction() {
        var replace = false
        var current = host
        install {
            if (replace) current = ReadingA11y(board)
            rows
        }
        val request = requireNotNull(board.find())
        replace = true
        assertNull(host.use(request, a))
        replace = false
        val stale = requireNotNull(current.use(request, a))
        replace = true
        assertFalse(stale())
        assertTrue(board.chips.isEmpty())
        assertSame(request, board.pending)
        replace = false
        assertTrue(requireNotNull(current.use(request, a))())
    }

    @Test fun replacementInsideLabelOrCountAbortsPublication() {
        install()
        assertTrue(board.add(a))
        var current = host
        assertNull(host.gather({
            current = ReadingA11y(board)
            it.thread
        }, { error("stale count") }, answers::add))
        assertNull(current.gather({ it.thread }, {
            current = ReadingA11y(board)
            "Send $it"
        }, answers::add))
        val row = requireNotNull(read(current)).rows.single()
        assertTrue(board.settle(requireNotNull(row.remove()), true))
        assertTrue(board.chips.isEmpty())
    }

    @Test fun overlapDuringSendLookupPreventsDispatchAndAllowsRetry() {
        var replace = false
        var current = host
        install {
            if (replace) current = ReadingA11y(board)
            rows
        }
        assertTrue(board.add(a))
        val stale = requireNotNull(read()?.send)
        val before = board.revision
        replace = true
        assertFalse(stale())
        assertTrue(answers.isEmpty())
        assertEquals(before, board.revision)
        replace = false
        assertTrue(requireNotNull(read(current)?.send)())
        assertEquals(SetOf(setOf(a)), answers.single())
    }

    @Test fun overlapDuringFindLookupRequiresFreshPressAndLeavesNoRequest() {
        var replace = false
        var current = host
        install {
            if (replace) current = ReadingA11y(board)
            rows
        }
        val find = requireNotNull(read()?.find)
        val before = board.revision
        replace = true
        assertNull(find())
        assertNull(board.pending)
        assertEquals(before, board.revision)
        replace = false
        val fresh = requireNotNull(read(current)?.find)
        val request = requireNotNull(fresh())
        assertNull(fresh())
        assertSame(request, board.pending)
    }

    @Test fun staleReadAndNestedDispatchCannotEditOrSend() {
        install()
        assertTrue(board.add(a))
        val old = requireNotNull(read())
        val live = requireNotNull(read())
        assertNull(old.rows.single().remove())
        assertFalse(requireNotNull(old.send)())
        assertTrue(board.commit {
            assertFalse(requireNotNull(live.send)())
            assertNull(board.beginRemove(a))
            assertFalse(board.commit(answers::add))
            answers.add(it)
        })
        assertEquals(SetOf(setOf(a)), answers.single())
    }

    @Test fun knownRefusalCanRetryButLostResultCannotDuplicateAWrite() {
        install()
        assertTrue(board.add(a))
        assertFalse(board.commit { false })
        assertThrows(IllegalStateException::class.java) {
            board.commit {
                answers.add(it)
                error("lost acknowledgment")
            }
        }
        assertFalse(board.commit(answers::add))
        assertNull(board.find())
        assertEquals(1, answers.size)
    }
}
