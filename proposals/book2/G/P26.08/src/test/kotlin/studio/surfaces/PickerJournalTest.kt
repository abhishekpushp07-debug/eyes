package studio.surfaces

import java.io.DataOutputStream
import java.io.EOFException
import java.io.UTFDataFormatException
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.PickerJournal

internal class PickerJournalTest {
    @get:Rule val folder = TemporaryFolder()
    private val path get() = folder.root.toPath().resolve("picker")
    private var reads = 0

    private fun open(attempt: String = "trial") = PickerJournal(path, attempt, setOf(3))

    private fun mount(board: GatherBoard<String>, key: String = "b"): ReadingA11y<String> {
        assertTrue(board.install(board.prepare()!!) {
            reads++
            listOf("a", key)
        })
        return ReadingA11y(board)
    }

    private fun ReadingA11y<String>.read(
        submit: (GatherBoard.Answer<String>) -> Boolean = { error("unexpected submit") },
    ) = gather({ it }, Int::toString, submit)

    private fun ReadingA11y<String>.attach(key: String): Any {
        val request = read()!!.find!!()
        return beginUse(request!!, key) { eligible -> if (eligible()) Any() else null }!!
    }

    @Test fun actorHandoffKeepsTheReservedSendAcrossReopenAndNeverReplaysIt() {
        val id = open().use { journal ->
            val reader = mount(journal.board)
            val child = reader.attach("a")
            assertFalse(journal.handoff { error("child edit") })
            assertTrue(journal.board.receive(child, true))
            var issued: Identity? = null
            val send = reader.read {
                journal.handoff { id ->
                    issued = id
                    assertEquals(id, journal.submission)
                    assertFalse(journal.handoff { error("duplicate") })
                }
            }!!.send!!
            assertTrue(send())
            assertFalse(send())
            assertEquals(issued, journal.submission)
            issued!!
        }
        reads = 0
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            assertFalse(journal.handoff { error("replayed") })
            assertNull(reader.read())
            assertFalse(journal.acknowledgeSubmission(id))
            assertTrue(journal.submissionReceipt(id, false))
            assertNull(board.find())
            assertTrue(journal.acknowledgeSubmission(id))
            assertNull(board.find())
            assertEquals(0, reads)
            assertNotNull(reader.read()!!.find!!())
            assertEquals(2, reads)
        }
    }

    @Test fun onlyTheCurrentSendCanReadItsReservedKeysAfterDeparture() {
        val first = open()
        val id = Identity("trial", 3)
        val keys = listOf("b", "a")
        first.use { journal ->
            val board = journal.board
            val reader = mount(board)
            for (key in keys) assertTrue(board.receive(reader.attach(key), true))
            assertNull(journal.submissionKeys(id))
            assertTrue(reader.read { journal.handoff { assertEquals(id, it) } }!!.send!!())
            board.depart()
            reads = 0
            assertTrue(board.chips.isEmpty())
            assertNull(journal.submissionKeys(id.copy(attempt = "other")))
            assertNull(journal.submissionKeys(id.copy(number = 2)))
            val reserved = journal.submissionKeys(id)!!
            assertEquals(keys, reserved)
            assertThrows(UnsupportedOperationException::class.java) { (reserved as MutableList<String>).clear() }
            assertEquals(keys, journal.submissionKeys(id))
            assertFalse(journal.acknowledgeSubmission(id))
            assertTrue(journal.submissionReceipt(id, false))
            assertEquals(keys, journal.submissionKeys(id))
        }
        assertNull(first.submissionKeys(id))
        open().use { journal ->
            assertEquals(keys, journal.submissionKeys(id))
            assertTrue(journal.acknowledgeSubmission(id))
            assertNull(journal.submissionKeys(id))
            assertEquals(keys, journal.board.chips)
            assertEquals(0, reads)
        }
    }

    @Test fun immediateActorRefusalIsNotOverwrittenBySuccessfulHandoff() {
        open().use { journal ->
            val reader = mount(journal.board)
            assertTrue(journal.board.receive(reader.attach("a"), true))
            assertTrue(reader.read {
                journal.handoff { id ->
                    assertTrue(journal.submissionReceipt(id, false))
                    assertTrue(journal.acknowledgeSubmission(id))
                }
            }!!.send!!())
            assertNull(journal.submission)
            assertEquals(listOf("a"), journal.board.chips)
            assertNotNull(reader.read()!!.send)
        }
    }

    @Test fun handoffFailureCannotBeRetriedOrTurnedIntoARefusal() {
        open().use { journal ->
            val reader = mount(journal.board)
            assertTrue(journal.board.receive(reader.attach("a"), true))
            val send = reader.read { journal.handoff { error("unknown delivery") } }!!.send!!
            assertThrows(IllegalStateException::class.java) { assertTrue(send()) }
            assertFalse(send())
            assertFalse(journal.handoff { error("replayed") })
            assertEquals(Identity("trial", 2), journal.submission)
            assertNull(reader.read())
        }
    }

    private fun recover(removal: Boolean, committed: Boolean) {
        val old = open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            val first = reader.attach("a")
            assertEquals(1L, board.checkpoint(first)!!.id.number)
            assertTrue(board.receive(first, true))
            val child = if (removal) reader.read()!!.rows.single().remove()!! else reader.attach("b")
            assertSame(child, journal.outstanding)
            assertEquals(2L, board.checkpoint(child)!!.id.number)
            assertFalse(board.receive(first, true))
            assertNull(board.find())
            child
        }
        reads = 0
        val previous = open().use { journal ->
            val board = journal.board
            val child = journal.outstanding!!
            assertNotSame(old, child)
            assertEquals(listOf("a"), board.chips)
            assertEquals(removal, child is GatherBoard.Removal)
            assertNull(mount(board).read())
            assertFalse(board.reconcile(child))
            assertFalse(journal.receipt(old, committed))
            assertNull(board.find())
            assertNull(board.pending)
            assertTrue(journal.receipt(child, committed))
            assertFalse(journal.receipt(child, !committed))
            assertNull(mount(board).read())
            assertNull(board.find())
            assertEquals(0, reads)
            child
        }
        val expected = when {
            !committed -> listOf("a")
            removal -> emptyList()
            else -> listOf("a", "b")
        }
        open().use { journal ->
            val board = journal.board
            val child = journal.outstanding!!
            val reader = mount(board)
            assertFalse(board.reconcile(previous))
            assertFalse(board.receive(child, !committed))
            assertNull(reader.read())
            assertEquals(listOf("a"), board.chips)
            assertTrue(board.reconcile(child))
            assertNull(journal.outstanding)
            assertFalse(board.reconcile(child))
            assertNull(board.pending)
            assertEquals(expected, board.chips)
            assertEquals(0, reads)
            assertNotNull(reader.read()!!.find!!())
            assertEquals(2, reads)
        }
        open().use { journal ->
            val board = journal.board
            assertNull(journal.outstanding)
            assertNull(board.pending)
            assertEquals(expected, board.chips)
            val next = mount(board, "c").attach("c")
            assertEquals(3L, board.checkpoint(next)!!.id.number)
        }
    }

    @Test fun attachmentSurvivesBothReopens() = recover(false, true)
    @Test fun refusedAttachmentSurvivesBothReopens() = recover(false, false)
    @Test fun removalSurvivesBothReopens() = recover(true, true)
    @Test fun refusedRemovalSurvivesBothReopens() = recover(true, false)

    private fun lostSend(accepted: Boolean) {
        val id = Identity("trial", 2)
        var calls = 0
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            val child = reader.attach("a")
            assertFalse(journal.submissionReceipt(board.checkpoint(child)!!.id, true))
            assertTrue(board.receive(child, true))
            val send = reader.read { target ->
                calls++
                assertEquals(GatherBoard.SetOf(setOf("a")), target)
                assertEquals(id, journal.submission)
                assertFalse(journal.submissionReceipt(id, !accepted))
                assertNull(board.find())
                error("lost Send result")
            }!!.send!!
            assertThrows(IllegalStateException::class.java) { assertTrue(send()) }
            assertEquals(1, calls)
            reads = 0
            assertFalse(send())
            assertNull(mount(board).read())
            assertNull(board.find())
            assertNull(board.beginRemove("a"))
            assertFalse(board.commit { error("unexpected dispatch") })
        }
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            assertEquals(id, journal.submission)
            assertNull(journal.outstanding)
            assertFalse(journal.acknowledgeSubmission(id))
            assertFalse(journal.submissionReceipt(id.copy(attempt = "other"), accepted))
            assertFalse(journal.submissionReceipt(id.copy(number = 1), accepted))
            assertFalse(journal.receipt(id, accepted))
            assertNull(reader.read())
            assertTrue(journal.submissionReceipt(id, accepted))
            assertFalse(journal.submissionReceipt(id, !accepted))
            assertNull(board.find())
            assertNull(reader.read())
        }
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            assertNull(reader.read())
            assertFalse(journal.acknowledgeSubmission(id.copy(number = 1)))
            assertNull(board.find())
            assertTrue(journal.acknowledgeSubmission(id))
            assertFalse(journal.acknowledgeSubmission(id))
            assertNull(journal.submission)
            assertNull(board.pending)
            assertEquals(0, reads)
            assertEquals(1, calls)
            if (accepted) {
                assertTrue(board.chips.isEmpty())
                assertNull(reader.read())
                assertNull(board.prepare())
            } else {
                assertEquals(listOf("a"), board.chips)
                assertNotNull(reader.read()!!.find!!())
                assertEquals(2, reads)
            }
        }
        open().use { journal ->
            val board = journal.board
            assertNull(journal.submission)
            if (!accepted) {
                val reader = mount(board)
                assertTrue(reader.read {
                    assertEquals(Identity("trial", 3), journal.submission)
                    assertFalse(journal.submissionReceipt(id, true))
                    true
                }!!.send!!())
            }
            assertNull(board.prepare())
            assertFalse(board.commit { error("duplicate") })
        }
    }

    @Test fun lostAcceptedSendClosesAttemptAcrossReopens() = lostSend(true)
    @Test fun lostRefusedSendRequiresAcknowledgementThenFreshPress() = lostSend(false)

    @Test fun optionalEmptySendSurvivesRefusalAndCompletion() {
        fun optional() = PickerJournal(path, "trial", setOf(0, 2))
        optional().use { journal ->
            val reader = mount(journal.board)
            val send = reader.read {
                assertSame(GatherBoard.Nothing, it)
                assertEquals(Identity("trial", 1), journal.submission)
                false
            }!!.send!!
            assertFalse(send())
            assertFalse(send())
            assertNull(journal.submission)
        }
        optional().use { journal ->
            assertTrue(mount(journal.board).read {
                assertSame(GatherBoard.Nothing, it)
                assertEquals(Identity("trial", 2), journal.submission)
                true
            }!!.send!!())
        }
        optional().use { assertNull(it.board.prepare()) }
    }

    @Test fun gatherOnePendingEditRetainsIdentityAndCanSubmitAfterUpgrade() {
        DataOutputStream(Files.newOutputStream(path)).use {
            it.writeUTF("gather-1")
            it.writeUTF("trial")
            it.writeLong(9)
            it.writeInt(0)
            it.writeByte(3)
            it.writeBoolean(false)
            it.writeUTF("a")
        }
        open().use { journal ->
            val board = journal.board
            assertTrue(board.reconcile(journal.outstanding!!))
            assertTrue(mount(board).read {
                assertEquals(GatherBoard.SetOf(setOf("a")), it)
                assertEquals(Identity("trial", 10), journal.submission)
                true
            }!!.send!!())
        }
        open().use { assertNull(it.board.prepare()) }
    }

    @Test fun cancellationDuringUseLookupCannotReserveAChildOrCancelTheNextFind() {
        open().use { journal ->
            val board = journal.board
            var cancel: GatherBoard.Request? = null
            fun install() = assertTrue(board.install(board.prepare()!!) {
                reads++
                cancel?.let(board::cancel)
                listOf("a", "b")
            })
            install()
            val reader = ReadingA11y(board)
            val find = reader.read()!!.find!!
            val request = find()!!
            cancel = request
            assertNull(reader.beginUse(request, "a") { eligible -> Any().takeIf { eligible() } })
            assertNull(journal.outstanding)
            assertNull(board.pending)
            val before = reads
            assertNull(reader.choices(request))
            assertNull(reader.beginUse<Any>(request, "a") { error("cancelled picker") })
            assertNull(find())
            assertNull(board.find())
            assertEquals(before, reads)

            install()
            val current = ReadingA11y(board)
            val next = current.read()!!.find!!()!!
            assertNotSame(request, next)
            val child = current.beginUse(next, "a") { eligible -> Any().takeIf { eligible() } }!!
            assertTrue(journal.receipt(child, true))
            assertNull(current.read())
            assertTrue(board.reconcile(child))
            assertEquals(listOf("a"), board.chips)
        }
    }

    @Test fun retiredClientsCannotReadAnEqualReplacementDuringCancellation() = open().use { journal ->
        val board = journal.board
        val source = {
            reads++
            listOf("a", "b")
        }
        assertTrue(board.install(board.prepare()!!, source))
        val first = ReadingA11y(board)
        val request = first.read()!!.find!!()!!
        lateinit var current: ReadingA11y<String>
        reads = 0
        assertNull(first.beginUse<Any>(request, "a") { firstCheck ->
            val second = ReadingA11y(board)
            assertFalse(firstCheck())
            assertNull(second.beginUse<Any>(request, "b") { secondCheck ->
                board.cancel(request)
                assertTrue(board.install(board.prepare()!!, source))
                assertFalse(secondCheck())
                current = ReadingA11y(board)
                null
            })
            second.dispose()
            null
        })
        first.dispose()
        assertNull(board.pending)
        assertNull(journal.outstanding)
        assertNull(board.find())
        assertEquals(0, reads)

        val child = current.attach("b")
        assertEquals(3, reads)
        reads = 0
        board.cancel(request)
        assertFalse(board.receive(request, true))
        assertTrue(board.install(board.prepare()!!, source))
        assertNull(current.read())
        assertNull(board.find())
        assertTrue(journal.receipt(child, true))
        assertTrue(board.install(board.prepare()!!, source))
        assertNull(current.read())
        assertNull(board.find())
        assertTrue(board.reconcile(child))
        assertEquals(listOf("b"), board.chips)
        assertNull(board.find())
        assertEquals(0, reads)
        val staleFind = current.read()!!.find!!
        assertEquals(1, reads)
        assertTrue(board.install(board.prepare()!!, source))
        assertNull(staleFind())
        assertNull(board.find())
        assertEquals(1, reads)
        val reading = current.read()!!
        assertEquals(2, reads)
        assertNull(board.pending)
        assertNotSame(request, reading.find!!()!!)
        assertEquals(3, reads)
    }

    private fun delayedReplacement(committed: Boolean) {
        val id = open().use { journal ->
            val child = mount(journal.board).attach("a")
            journal.board.checkpoint(child)!!.id
        }
        open().use { journal ->
            val board = journal.board
            val child = journal.outstanding!!
            assertEquals(id, board.checkpoint(child)!!.id)
            val previous = mount(board)
            val superseded = board.prepare()!!
            val ticket = board.prepare()!!
            val next = ReadingA11y(board)
            previous.dispose()
            reads = 0
            assertFalse(journal.acknowledgeSubmission(id))
            assertFalse(board.reconcile(child))
            assertTrue(journal.receipt(child, committed))
            assertNull(next.read())
            assertTrue(board.reconcile(child))
            assertFalse(board.install(superseded) { error("superseded") })
            assertNull(next.read())
            assertNull(board.pending)
            assertEquals(0, reads)
            assertTrue(board.install(ticket) { reads++; listOf("a", "b") })
            val reading = next.read()!!
            assertEquals(if (committed) listOf("a") else emptyList(), reading.rows.map { it.label })
            val stale = reading.find!!
            val last = board.prepare()!!
            assertNull(stale())
            assertEquals(1, reads)
            assertTrue(board.install(last) { reads++; listOf("a", "b") })
            val fresh = next.read()!!.find!!
            assertNull(stale())
            assertNull(board.pending)
            assertEquals(2, reads)
            assertSame(fresh()!!, board.pending)
            assertEquals(3, reads)
        }
    }

    @Test fun delayedInventoryAfterRecoveredAcceptance() = delayedReplacement(true)
    @Test fun delayedInventoryAfterRecoveredRefusal() = delayedReplacement(false)

    private enum class Replacement { READER, PREPARED, INSTALLED }

    private fun interruptedUse(replacement: Replacement, onNext: Boolean) = open().use { journal ->
        val board = journal.board
        val previous = ReadingA11y(board)
        lateinit var current: ReadingA11y<String>
        lateinit var ticket: GatherBoard.Install
        val keys = listOf("a", "b")
        val cancelled = CancellationException("picker unmounted")
        var interrupt = false
        lateinit var source: () -> List<String>
        fun replace(): Nothing {
            interrupt = false
            current = ReadingA11y(board)
            if (replacement != Replacement.READER) ticket = board.prepare()!!
            if (replacement == Replacement.INSTALLED) assertTrue(board.install(ticket, source))
            throw cancelled
        }
        source = {
            reads++
            if (!interrupt) keys else object : List<String> by keys {
                override fun iterator() = object : Iterator<String> {
                    override fun hasNext() = if (onNext) true else replace()
                    override fun next(): String = replace()
                }
            }
        }
        assertTrue(board.install(board.prepare()!!, source))
        val find = previous.read()!!.find!!
        val request = find()!!
        fun use(reader: ReadingA11y<String>) =
            reader.beginUse(request, "a") { eligible -> Any().takeIf { eligible() } }
        interrupt = true
        assertSame(cancelled, assertThrows(CancellationException::class.java) { assertNull(use(previous)) })
        previous.dispose()
        assertNull(use(previous))
        assertNull(use(current))
        assertNull(journal.outstanding)
        assertNull(board.pending)
        assertNull(find())
        assertEquals(3, reads)
        if (replacement == Replacement.PREPARED) {
            assertNull(current.read())
            assertTrue(board.install(ticket, source))
        }

        val child = current.attach("b")
        val id = board.checkpoint(child)!!.id
        assertEquals(Identity("trial", 1), id)
        assertFalse(journal.acknowledgeSubmission(id))
        assertFalse(board.reconcile(child))
        assertNull(current.read())
        assertTrue(journal.receipt(child, onNext))
        assertFalse(journal.acknowledgeSubmission(id))
        assertSame(child, journal.outstanding)
        assertNull(current.read())
        assertTrue(board.reconcile(child))
        assertNull(board.find())
        assertEquals(6, reads)
        val fresh = current.read()!!
        assertEquals(if (onNext) listOf("b") else emptyList(), fresh.rows.map { it.label })
        assertNull(board.pending)
        assertNotSame(request, fresh.find!!()!!)
        assertEquals(8, reads)
    }

    @Test fun cancelledHasNextOnRemountRetiresUse() = interruptedUse(Replacement.READER, false)
    @Test fun cancelledNextOnRemountRetiresUse() = interruptedUse(Replacement.READER, true)
    @Test fun cancelledHasNextPreservesPreparedSource() = interruptedUse(Replacement.PREPARED, false)
    @Test fun cancelledNextPreservesEqualReinstall() = interruptedUse(Replacement.INSTALLED, true)

    @Test fun bareFindCannotBorrowAReplacementReading() = open().use { journal ->
        val board = journal.board
        val first = mount(board)
        val child = first.attach("a")
        val bare = board::find
        assertNull(bare())
        val next = mount(board)
        assertTrue(journal.receipt(child, false))
        assertNull(bare())
        assertTrue(board.reconcile(child))
        reads = 0
        val press = next.read()!!.find!!
        assertNull(bare())
        assertNull(board.findIfCurrent { true })
        assertNull(board.pending)
        assertEquals(1, reads)
        assertSame(press()!!, board.pending)
        assertEquals(2, reads)
    }

    @Test fun eligibilityExpiresWhenThePickerReturnsOrThrowsEvenIfFindIsStillOpen() = open().use { journal ->
        val board = journal.board
        val reader = mount(board)
        val request = reader.read()!!.find!!()!!
        lateinit var declined: () -> Boolean
        lateinit var interrupted: () -> Boolean
        assertNull(reader.beginUse<Any>(request, "a") {
            declined = it
            null
        })
        assertThrows(IllegalStateException::class.java) {
            reader.beginUse<Any>(request, "a") {
                interrupted = it
                error("interrupted picker")
            }
        }
        reads = 0
        val child = reader.beginUse(request, "b") { current ->
            val stale = listOf(declined(), interrupted())
            assertEquals(0, reads)
            assertEquals(listOf(false, false), stale)
            Any().takeIf { current() }
        }!!
        assertEquals(1, reads)
        assertTrue(board.receive(child, true))
        assertEquals(listOf("b"), board.chips)
    }

    private fun dismissWhileReserved(disposeFirst: Boolean, accepted: Boolean) = open().use { journal ->
        val board = journal.board
        val source = {
            reads++
            listOf("a", "b")
        }
        fun reinstall() = assertTrue(board.install(board.prepare()!!, source))
        reinstall()
        val old = ReadingA11y(board)
        val find = old.read()!!.find!!
        val request = find()!!
        lateinit var retained: () -> Boolean
        val child = old.beginUse(request, "a") {
            retained = it
            Any().takeIf { retained() }
        }!!
        val id = board.checkpoint(child)!!.id
        reads = 0
        if (disposeFirst) old.dispose()
        board.cancel(request)
        assertFalse(journal.acknowledgeSubmission(id))
        reinstall()
        val live = ReadingA11y(board)
        if (!disposeFirst) old.dispose()
        fun blocked() {
            assertFalse(retained())
            assertNull(find())
            assertNull(old.read())
            assertNull(live.read())
            assertNull(live.choices(request))
            assertNull(board.find())
            assertNull(board.pending)
            assertSame(child, journal.outstanding)
            assertTrue(board.chips.isEmpty())
            assertEquals(0, reads)
        }
        assertFalse(board.receive(request, accepted))
        assertFalse(board.reconcile(child))
        blocked()
        assertTrue(journal.receipt(child, accepted))
        assertFalse(board.receive(child, !accepted))
        assertFalse(journal.acknowledgeSubmission(id))
        reinstall()
        blocked()
        assertTrue(board.reconcile(child))
        assertFalse(board.reconcile(child))
        assertNull(journal.outstanding)
        assertEquals(if (accepted) listOf("a") else emptyList(), board.chips)
        assertNull(board.find())
        assertFalse(retained())
        assertEquals(0, reads)
        val stale = live.read()!!.find!!
        reinstall()
        assertNull(stale())
        assertNull(board.find())
        assertEquals(1, reads)
        val fresh = live.read()!!.find!!
        assertNull(board.pending)
        assertEquals(2, reads)
        val next = fresh()!!
        assertNotSame(request, next)
        board.cancel(request)
        old.dispose()
        assertSame(next, board.pending)
        assertEquals(3, reads)
    }

    @Test fun detachBeforePickerDismissalAndAcceptance() = dismissWhileReserved(true, true)
    @Test fun detachBeforePickerDismissalAndRefusal() = dismissWhileReserved(true, false)
    @Test fun detachAfterPickerDismissalAndAcceptance() = dismissWhileReserved(false, true)
    @Test fun detachAfterPickerDismissalAndRefusal() = dismissWhileReserved(false, false)

    @Test fun delayedActivationCannotReplaceAReaderProviderOrNestedChild() {
        open().use { journal ->
            val board = journal.board
            var reader = mount(board)
            val first = reader.read()!!.find!!()!!
            assertNull(reader.beginUse(first, "a") { eligible ->
                assertTrue(eligible())
                assertTrue(board.install(board.prepare()!!) { listOf("a", "b") })
                Any()
            })
            assertNull(journal.outstanding)
            val next = reader.read()!!.find!!()!!
            assertNull(reader.beginUse(next, "a") { eligible ->
                assertTrue(eligible())
                reader = ReadingA11y(board)
                Any()
            })
            assertNull(journal.outstanding)
            assertNull(reader.beginUse(next, "a") { eligible -> next.takeIf { eligible() } })
            assertNull(reader.beginUse(next, "a") { eligible -> GatherBoard.Removal().takeIf { eligible() } })
            var nested: Any? = null
            assertNull(reader.beginUse(next, "a") { eligible ->
                assertTrue(eligible())
                nested = reader.beginUse(next, "b") { check -> Any().takeIf { check() } }
                Any()
            })
            assertSame(nested, journal.outstanding)
            assertTrue(board.receive(nested!!, true))
            assertEquals(listOf("b"), board.chips)
        }
    }

    @Test fun onlyOneWriterAndNoBypassThroughImmediateActions() {
        open().use { journal ->
            assertThrows(OverlappingFileLockException::class.java) { open() }
            val board = journal.board
            val reader = mount(board)
            assertFalse(board.add("a"))
            val request = reader.read()!!.find!!()!!
            assertNull(reader.use(request, "a"))
            assertFalse(board.attach(request, "a"))
            val child = reader.beginUse(request, "a") { eligible -> if (eligible()) Any() else null }!!
            assertFalse(board.receive(request, true))
            assertFalse(journal.receipt(request, false))
            assertSame(child, journal.outstanding)
            assertTrue(board.receive(child, true))
        }
        assertThrows(IllegalArgumentException::class.java) { open("foreign") }
        open().use { assertEquals(listOf("a"), it.board.chips) }
        val image = Files.readAllBytes(path)
        Files.write(path, image.copyOf(image.size - 1))
        assertThrows(EOFException::class.java) { open() }
    }

    private fun failWrite(directory: Path, action: () -> Unit) {
        val moved = Files.move(directory, directory.resolveSibling("offline"))
        try {
            assertThrows(NoSuchFileException::class.java) { action() }
        } finally {
            Files.move(moved, directory)
        }
    }

    @Test fun unavailableStorageCannotDispatchOrReleaseSend() {
        val directory = folder.newFolder("writer").toPath()
        val file = directory.resolve("picker")
        fun optional() = PickerJournal(file, "trial", setOf(0, 2))
        val id = Identity("trial", 1)
        optional().use { journal ->
            val send = mount(journal.board).read()!!.send!!
            failWrite(directory) { assertTrue(send()) }
            assertFalse(Files.exists(file))
            assertNull(journal.board.prepare())
        }
        optional().use { journal ->
            val board = journal.board
            val reader = mount(board)
            val send = reader.read {
                Files.move(directory, directory.resolveSibling("offline"))
                true
            }!!.send!!
            assertThrows(NoSuchFileException::class.java) { assertTrue(send()) }
            Files.move(directory.resolveSibling("offline"), directory)
            reads = 0
            assertEquals(id, journal.submission)
            assertNull(board.find())
            assertTrue(journal.submissionReceipt(id, true))
            failWrite(directory) { journal.acknowledgeSubmission(id) }
            assertNull(reader.read())
            assertNull(board.find())
            assertEquals(0, reads)
        }
        optional().use { journal ->
            assertTrue(journal.acknowledgeSubmission(id))
            assertNull(journal.board.prepare())
        }
    }

    @Test fun lostStorageDuringReceiptOrAcknowledgementKeepsTheChildLocked() {
        val directory = folder.newFolder("writer").toPath()
        val file = directory.resolve("picker")
        PickerJournal(file, "trial", setOf(3)).use { journal ->
            val board = journal.board
            val reader = mount(board)
            val child = reader.attach("a")
            val before = reads
            failWrite(directory) { board.receive(child, true) }
            assertTrue(board.chips.isEmpty())
            assertFalse(board.reconcile(child))
            assertNull(board.find())
            assertTrue(journal.receipt(child, true))
            failWrite(directory) { board.reconcile(child) }
            assertEquals(listOf("a"), board.chips)
            assertSame(child, journal.outstanding)
            val applied = board.revision
            assertFalse(board.receive(child, false))
            assertNull(reader.read())
            assertNull(board.find())
            assertTrue(board.reconcile(child))
            assertEquals(applied, board.revision)
            assertEquals(before, reads)
            assertNull(journal.outstanding)
            assertNull(board.pending)
        }
        PickerJournal(file, "trial", setOf(3)).use { assertEquals(listOf("a"), it.board.chips) }
    }

    @Test fun failedReservationLeavesNoDispatchOrPartialImage() {
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            assertTrue(board.receive(reader.attach("a"), true))
            val original = Files.readAllBytes(path)
            val huge = "x".repeat(65536)
            assertThrows(UTFDataFormatException::class.java) { mount(board, huge).attach(huge) }
            assertArrayEquals(original, Files.readAllBytes(path))
            assertNull(board.find())
            assertNull(journal.outstanding)
            assertFalse(folder.root.listFiles()!!.any { it.extension == "tmp" })
        }
        open().use {
            assertNull(it.outstanding)
            assertEquals(listOf("a"), it.board.chips)
        }
    }
}
