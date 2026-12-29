package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.media.*
import studio.apps.ledger.SignedNotebookTest
import studio.apps.ledger.book.NotebookInventory
import studio.apps.ledger.book.NotebookInventory.Child
import studio.apps.ledger.book.NotebookInventory.Selection
import studio.engine.session.HistoryCorrection
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.*
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.media.image.PreviewFirst
import studio.platform.storage.Room
import studio.platform.storage.removeMedia
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event
import studio.services.play.delivery.ForegroundAttempts
import studio.ui.hub.delivery.*

/** Synthetic one-file catalogue. Retained history is independent of the removable media. */
internal class InventoryBridgeTest {
    private val writer = NotebookInventory()
    private val page = SignedNotebookTest().archive(1)
    private val key = page.episode
    private val unit = UnitId(key.title.value, "unit", "v")
    private val port = FakeDelivery(mapOf(unit to 64L), setOf(unit))
    private val transport = ForegroundAttempts { port.active == null }
    private val pin = PinId("held")
    private val source = Source(key, ThreadId("test"), "item")
    private val line = Line(source, "photo")
    private val facts = checkNotNull(SeasonFacts.start(
        SeasonRoster(emptySet(), mapOf(source.thread to emptyList()), setOf(source.thread)),
    ).getOrNull())
    private val carry = Carry(inventory = Inventory(persistentMapOf(pin to PinState(1))))
    private val row = Stored(key, EpisodeResult(carry, Stats()), facts)
    private val saved = checkNotNull(
        Snapshot.restore(Checkpoint(1, 0, Active(key, Journal()), emptyList())) { null },
    ).advance(Checkpoint(1, 1, null, listOf(row)), listOf(page))
    private val pack = object : HistoryCorrection.Pack {
        override val edition = Edition(key, 1, "shape", "fit")
        override fun find(source: Source) = line.takeIf { it.source == source }
        override fun open(seed: Long, prior: Carry) = object : HistoryCorrection.Cursor {
            override val ended = true
            override val settled = emptyList<InteractionRecord>()
            override val lines = listOf(line)
            override fun consume(code: Int) = false
        }
    }
    private val correction = HistoryCorrection(
        saved, row, pack.edition, listOf(Closed(source.thread, "2032-01-01", "end")), mapOf(pin to source),
    ) { saved }

    private fun select() = writer.select {
        val bound = transport.pending()
        transport.bindPending(bound) { false } && transport.matchesPending(bound) &&
            transport.active == null && port.active == null &&
            (port.state(unit).value == DeliveryState.Installed || port.state(unit).value is DeliveryState.NotInstalled)
    }

    private inner class Visit(val selection: Selection = checkNotNull(select())) {
        private val packs = HistoryCorrection.Packs(pack)
        val view = checkNotNull(correction.observe(packs) { packs.takeIf { writer.current(selection) } })
        val book = checkNotNull(writer.visit(selection)?.publish(
            key.copy(episode = 2), saved.pages, emptyList(), mapOf(key to { view.read()?.pages }),
        ) { writer.current(selection) })
        val shown = checkNotNull(book.previous())

        fun chat(): AwayMedia {
            val thread = checkNotNull(view.read()).history.threads.single() as Conversation
            val day = FittedDay(unit.title, key.season.value, 1, thread.edition.version, thread.edition.contentHash)
            val frame = PreviewFirst<String>({ _, w, h -> IntArray(w * h) }).bind("p", 64, 64, ByteArray(28)).frame(0)
            return checkNotNull(AwayMedia.show(
                day, true, false, true, thread.lines.map { Retained.Photo(it.words, "p") },
                mapOf("p" to IndexedPreview(day, frame)), "away", PictureOffer(day, unit.file, 64),
            ) { day.takeIf { view.read() != null } })
        }
    }

    @Test fun storageRemovalDuringFindWaitsForChildThenRescanAndFreshPress() = runBlocking {
        val old = Visit()
        val chat = old.chat()
        val oldRow = chat.rows.single()
        var measured = 64L
        val room = object : Room<UnitId> {
            override fun freeBytes() = 0L
            override fun saveBytes() = 5L
            override fun unitBytes(unit: UnitId) = measured
        }
        val title = TitleStorage(unit.title, listOf(LocalMedia(unit, setOf(1), true, true)), setOf(1), null)
        val page = checkNotNull(StoragePage.measure(listOf(title), room, 4, 0, 73, "keep"))
        lateinit var child: Child
        assertTrue(chat.find({ chat.takeIf { writer.current(old.selection) } }) {
            check(page.request(page.rows.single(), { page }) { _, id ->
                check(id == unit)
                child = checkNotNull(writer.reserve(old.selection))
            })
            true
        }.isEmpty())
        assertNull(old.view.read())
        assertTrue(old.book.pages.isEmpty())
        assertNull(old.book.fromChip(old.shown, 2, 1, old.shown.signed.id))
        assertNull(select())
        assertNull(chat.offer)
        assertTrue(chat.find({ chat }) { error("pending match") }.isEmpty())
        val removed = room.removeMedia(unit, { it == unit && port.active == null }) {
            assertNull(select())
            port.remove(it)
            check(writer.terminal(child))
        }
        assertFalse(removed)
        assertFalse(writer.acknowledge(child) { removed })
        measured = 0
        assertNull(select())
        assertTrue(writer.acknowledge(child) {
            port.state(unit).value is DeliveryState.NotInstalled && room.unitBytes(unit) == 0L
        })
        assertNull(writer.visit(old.selection))
        assertNull(old.view.read())
        val fresh = Visit()
        assertSame(this@InventoryBridgeTest.page, fresh.view.read()?.pages?.single())
        assertEquals(line, fresh.view.read()?.history?.open(pin))
        assertNull(fresh.book.fromChip(old.shown, 2, 1, old.shown.signed.id))
        val next = fresh.chat()
        assertNotSame(chat.day, next.day)
        assertFalse(next.press(oldRow, { next }) { _, _ -> fail() })
        assertTrue(next.press(next.rows.single(), { next }) { _, offer -> assertSame(next.day, offer.day) })
    }

    @Test fun identicalReinstallCannotAdoptOutstandingSearchOrOldAcknowledgement() = runBlocking {
        val old = Visit()
        val previous = checkNotNull(writer.reserve(old.selection))
        port.remove(unit)
        check(writer.terminal(previous))
        check(writer.acknowledge(previous) { port.state(unit).value is DeliveryState.NotInstalled })
        val away = Visit()
        val chat = away.chat()
        val stale = chat.rows.single()
        var reads = 0
        lateinit var installed: Visit
        val hits = away.book.search("cafe") {
            reads++
            val child = checkNotNull(writer.reserve(away.selection))
            assertNull(away.view.read())
            val attempt = checkNotNull(transport.admit(Any(), unit, 1, true))
            port.fetch(unit, false)
            val exact = checkNotNull(port.active)
            check(port.advance(exact, Event.Progress(64)))
            assertNull(select())
            check(port.advance(exact, Event.Verified))
            check(transport.settle(attempt, null, 2, 7))
            check(writer.terminal(child))
            assertFalse(writer.acknowledge(previous) { error("wrong owner") })
            val pending = transport.pending()
            assertFalse(writer.acknowledge(child) {
                transport.bindPending(pending) { it.attempt === attempt && it.generation == 8L }
            })
            assertNull(select())
            check(transport.bindPending(pending) { it.attempt === attempt && it.generation == 7L })
            check(transport.matchesPending(pending))
            check(transport.verify(attempt, 7, true, 3))
            check(writer.acknowledge(child) { transport.matchesPending(emptyList()) })
            assertNull(writer.visit(away.selection))
            installed = Visit()
            saved.pages
        }
        assertTrue(hits.isEmpty())
        assertEquals(1, reads)
        assertFalse(writer.acknowledge(previous) { error("stale rescan") })
        assertTrue(writer.current(installed.selection))
        assertNull(away.view.read())
        assertTrue(chat.rows.isEmpty())
        assertFalse(chat.press(stale, { chat }) { _, _ -> fail() })
        assertNull(installed.book.fromChip(away.shown, 2, 1, away.shown.signed.id))
        assertSame(installed.shown, installed.book.search("cafe") { saved.pages }.single())
        assertSame(page, installed.view.read()?.pages?.single())
        assertEquals(line, installed.view.read()?.history?.open(pin))
    }
}
