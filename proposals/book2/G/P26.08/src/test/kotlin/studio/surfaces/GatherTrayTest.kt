package studio.surfaces

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.GatherBoard.SetOf
import studio.surfaces.cross.GatherTray
import studio.surfaces.cross.GatherTray.Item
import studio.surfaces.cross.GatherTray.Kind
import studio.surfaces.cross.GatherTray.Projection
import studio.surfaces.cross.PickerJournal

internal class GatherTrayTest {
    @get:Rule val folder = TemporaryFolder()
    private val pin = Item(Kind.PIN, "a", "Bundle")
    private val file = Item(Kind.FILE, "a", "Paper")
    private val row = Item(Kind.ROW, "a", "Row")
    private val message = Item(Kind.MESSAGE, "x/1", "Note")
    private var accepted = Kind.entries.toSet()
    private var shown = listOf(pin, file, row, message)
    private var reads = 0

    private fun open() = PickerJournal(folder.root.toPath().resolve("tray"), "trial", setOf(4))
    private fun source(): Projection {
        reads++
        return Projection(accepted, shown)
    }

    private fun mount(journal: PickerJournal) = GatherTray(journal).also { assertTrue(it.replace(::source)) }
    private fun GatherTray.View.read() = rebuild("Unavailable", Int::toString) { _, _ -> error("unexpected Send") }
    private fun GatherTray.View.find() = read()!!.find!!()!!

    @Test fun onlyUniqueAcceptedItemsReachTheTrayAndTheSameJournalSubmitsAPartialSet() = open().use { journal ->
        val view = mount(journal).View()
        shown += row.copy(label = "Other row")
        accepted -= Kind.MESSAGE
        val choices = view.choices(view.find())!!
        assertEquals(listOf(Kind.PIN, Kind.FILE), choices.map { it.kind })
        val first = choices.first().begin()!!
        assertEquals("pin:a", first.key)
        assertTrue(journal.board.receive(first, true))
        assertNull(choices.last().begin())
        val second = view.choices(view.find())!!.single().begin()!!
        assertEquals("file:a", second.key)
        assertTrue(journal.board.receive(second, true))
        val reading = view.rebuild("Unavailable", Int::toString) { id, answer ->
            assertEquals(Identity("trial", 3), id)
            assertEquals(SetOf(setOf("file:a", "pin:a")), answer)
            true
        }!!
        assertEquals(listOf("Bundle", "Paper"), reading.rows.map { it.label })
        assertEquals("2", reading.countLabel)
        assertTrue(reading.send!!())
        assertNull(view.read())
    }

    @Test fun removingAWithdrawnChipNeverRevealsItsOldLabelOrSilentlySubmitsLess() = open().use { journal ->
        val tray = mount(journal)
        val view = tray.View()
        val child = view.choices(view.find())!!.first().begin()!!
        assertTrue(journal.board.receive(child, true))
        val send = view.read()!!.send!!
        shown = listOf(message)
        assertFalse(send())
        assertNull(journal.submission)
        assertTrue(tray.replace(::source))
        val reading = view.read()!!
        assertEquals("Unavailable", reading.rows.single().label)
        assertNull(reading.send)
        val removal = reading.rows.single().remove()!!
        assertTrue(journal.board.receive(removal, true))
        assertEquals("Note", view.choices(view.find())!!.single().label)
    }

    @Test fun staleChoicesCannotAttachAfterRebuildRemountOrAChangeAtConfirmation() = open().use { journal ->
        val tray = mount(journal)
        val old = tray.View()
        val request = old.find()
        val latest = old.choices(request)!!.first()
        val view = tray.View()
        old.dispose()
        val first = view.choices(request)!!.first()
        val next = view.choices(request)!!.first()
        val before = reads
        assertNull(latest.begin())
        assertNull(old.choices(request))
        assertNull(first.begin())
        assertEquals(before, reads)
        shown = listOf(pin.copy(label = "Changed"))
        assertNull(next.begin())
        val changed = view.choices(request)!!.single()
        accepted -= Kind.PIN
        assertNull(changed.begin())
        assertTrue(view.choices(request)!!.isEmpty())
        assertNull(journal.outstanding)
    }

    private enum class Swap { READ, ITERATOR, HAS_NEXT, NEXT, ACCEPTS }

    private fun interrupted(at: Swap, replace: Boolean = false, detached: Boolean = false) = open().use { journal ->
        val tray = GatherTray(journal)
        val board = journal.board
        var view = tray.View()
        var armed = false
        var retired = false
        var staleRows = 0
        var staleKinds = 0
        val fresh = { Projection(accepted, listOf(pin.copy(label = "Replacement"))) }
        fun swap(point: Swap) {
            if (at != point || retired) return
            retired = true
            view = tray.View()
            if (replace) assertTrue(tray.replace(fresh))
        }
        fun accessed(kind: Boolean = false) {
            if (!retired) return
            if (kind) staleKinds++ else staleRows++
            check(detached) { "Revoked projection after $at: revealed=$staleRows accepts=$staleKinds" }
        }
        val kinds = object : Set<Kind> by accepted {
            override fun contains(element: Kind): Boolean {
                accessed(kind = true)
                swap(Swap.ACCEPTS)
                return element in accepted
            }
        }
        val rows = object : List<Item> by shown {
            override fun iterator(): Iterator<Item> {
                accessed()
                swap(Swap.ITERATOR)
                val items = shown.iterator()
                return object : Iterator<Item> {
                    override fun hasNext(): Boolean {
                        accessed()
                        swap(Swap.HAS_NEXT)
                        return items.hasNext()
                    }

                    override fun next(): Item {
                        accessed()
                        swap(Swap.NEXT)
                        return items.next()
                    }
                }
            }
        }
        assertTrue(tray.replace {
            when {
                retired -> fresh()
                !armed -> source()
                else -> Projection(kinds, rows).also { swap(Swap.READ) }
            }
        })
        val request = view.find()
        val old = view.choices(request)!!.first()
        armed = true
        assertNull(old.begin())
        assertTrue(retired)
        assertNull(old.begin())
        assertNull(journal.outstanding)
        assertTrue(board.chips.isEmpty())
        if (!detached) {
            assertEquals(0, staleRows)
            assertEquals(0, staleKinds)
        }
        val next = if (replace) {
            assertNull(board.pending)
            assertNull(view.choices(request))
            view.find()
        } else {
            assertSame(request, board.pending)
            request
        }
        val choice = view.choices(next)!!.single()
        assertEquals("Replacement", choice.label)
        assertNull(old.begin())
        assertNull(journal.outstanding)
        assertTrue(board.receive(choice.begin()!!, true))
        assertEquals(listOf(pin.key), board.chips)
    }

    @Test fun detachedProjectionSurvivesRemount() = interrupted(Swap.READ, detached = true)
    @Test fun remountAtReadRetiresProjection() = interrupted(Swap.READ)
    @Test fun remountAtIteratorRetiresProjection() = interrupted(Swap.ITERATOR)
    @Test fun remountAtHasNextRetiresProjection() = interrupted(Swap.HAS_NEXT)
    @Test fun remountAtNextRetiresAcceptedKinds() = interrupted(Swap.NEXT)
    @Test fun remountAtContainsRetiresRevealedIterator() = interrupted(Swap.ACCEPTS)
    @Test fun reinstallAtContainsExpiresRequest() = interrupted(Swap.ACCEPTS, replace = true)

    private fun declinedChoiceThenReplacement(committed: Boolean, ackFirst: Boolean) = open().use { journal ->
        val tray = mount(journal)
        val board = journal.board
        val view = tray.View()
        val find = view.read()!!.find!!
        val request = find()!!
        val choices = view.choices(request)!!
        shown = listOf(pin.copy(label = "Changed"), file)
        assertNull(choices.first().begin())
        assertNull(journal.outstanding)
        assertSame(request, board.pending)
        val child = choices[1].begin()!!
        val id = Identity("trial", 1)
        assertEquals(id, board.checkpoint(child)!!.id)

        reads = 0
        assertTrue(tray.replace { error("retired projection") })
        fun blocked() {
            assertNull(find())
            assertNull(choices.first().begin())
            assertNull(choices[1].begin())
            assertNull(view.choices(request))
            assertNull(view.read())
            assertNull(board.find())
            assertNull(board.pending)
            assertTrue(board.chips.isEmpty())
            assertSame(child, journal.outstanding)
            assertEquals(0, reads)
        }
        if (ackFirst) assertFalse(journal.acknowledgeSubmission(id))
        assertFalse(board.reconcile(child))
        blocked()
        var replacementReads = 0
        val replacement = {
            replacementReads++
            Projection(accepted, listOf(file.copy(label = "New paper"), row))
        }
        assertTrue(tray.replace(replacement))
        assertTrue(journal.receipt(child, committed))
        if (!ackFirst) assertFalse(journal.acknowledgeSubmission(id))
        assertFalse(board.receive(child, !committed))
        blocked()
        assertTrue(board.reconcile(child))
        assertNull(journal.outstanding)
        assertNull(board.find())
        assertEquals(0, reads)
        assertEquals(0, replacementReads)

        val reading = view.read()!!
        assertEquals(if (committed) listOf("New paper") else emptyList(), reading.rows.map { it.label })
        assertTrue(tray.replace(replacement))
        assertNull(reading.find!!())
        assertNull(board.find())
        assertEquals(1, replacementReads)
        val fresh = view.read()!!.find!!
        assertNull(find())
        assertNull(board.pending)
        assertEquals(2, replacementReads)
        val next = fresh()!!
        assertNotSame(request, next)
        assertEquals(3, replacementReads)
        val selected = view.choices(next)!!.single { it.kind == Kind.ROW }.begin()!!
        assertEquals(id.copy(number = 2), board.checkpoint(selected)!!.id)
        assertTrue(board.receive(selected, true))
        assertEquals(if (committed) listOf(file.key, row.key) else listOf(row.key), board.chips)
        assertEquals(0, reads)
    }

    @Test fun replacementAfterDeclinedChoiceAndAcceptedFile() = declinedChoiceThenReplacement(true, true)
    @Test fun replacementAfterDeclinedChoiceAndRefusedFile() = declinedChoiceThenReplacement(false, true)
    @Test fun acceptedFileBeforeParentAck() = declinedChoiceThenReplacement(true, false)
    @Test fun refusedFileBeforeParentAck() = declinedChoiceThenReplacement(false, false)

    @Test fun terminalReceiptAcrossReopenRequiresAcknowledgementRebuildAndFreshPress() {
        val child = open().use { journal ->
            val tray = mount(journal)
            val view = tray.View()
            val find = view.read()!!.find!!
            val request = find()!!
            val choice = view.choices(request)!!.first()
            val child = choice.begin()!!
            reads = 0
            assertFalse(journal.acknowledgeSubmission(Identity("trial", 1)))
            assertFalse(journal.board.receive(request, true))
            assertTrue(tray.replace(::source))
            assertNull(find())
            assertNull(view.choices(request))
            assertNull(choice.begin())
            assertNull(view.read())
            assertTrue(journal.receipt(child, true))
            assertNull(view.read())
            assertEquals(0, reads)
            child
        }
        open().use { journal ->
            val board = journal.board
            val view = mount(journal).View()
            assertFalse(board.reconcile(child))
            assertNull(view.read())
            assertTrue(board.reconcile(journal.outstanding!!))
            shown = listOf(pin.copy(label = "New label"), row)
            assertNull(board.find())
            assertNull(board.pending)
            assertEquals(0, reads)
            val reading = view.read()!!
            assertEquals("New label", reading.rows.single().label)
            assertNull(board.pending)
            assertEquals(1, reads)
            val request = reading.find!!()!!
            assertEquals(2, reads)
            assertEquals("Row", view.choices(request)!!.single().label)
        }
    }

    @Test fun interruptedRebuildDoesNotOpenFindEvenForAnEqualReplacement() = open().use { journal ->
        val tray = mount(journal)
        val board = journal.board
        val view = tray.View()
        val old = view.read()!!.find!!
        assertNull(view.rebuild("Unavailable", {
            assertNull(board.find())
            assertTrue(tray.replace(::source))
            it.toString()
        }) { _, _ -> error("unexpected Send") })
        assertNull(old())
        assertNull(board.find())
        assertEquals(2, reads)
        assertNotNull(view.find())
    }

    @Test fun onlyTheReadingCanStartFindAndRemountDuringLookupRetiresIt() = open().use { journal ->
        val tray = GatherTray(journal)
        val board = journal.board
        var view = tray.View()
        var replace = false
        assertTrue(tray.replace {
            if (replace) view = tray.View()
            source()
        })
        val press = view.read()!!.find!!
        replace = true
        assertNull(board.find())
        assertEquals(1, reads)
        assertNull(press())
        replace = false
        assertNull(board.pending)
        assertNull(board.find())
        assertEquals(2, reads)
        assertNotNull(view.find())
    }
}
