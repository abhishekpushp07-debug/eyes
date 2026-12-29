package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.media.*
import studio.apps.ledger.SignedNotebookTest
import studio.apps.ledger.book.NotebookHost
import studio.engine.session.HistoryCorrection
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.*
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.media.image.PreviewFirst

/** Scratch only. Join three proposed modules at the writer with a synthetic pack and decoder. */
internal class WithdrawalTest {
    private val page = SignedNotebookTest().archive(1)
    private val key = page.episode
    private val pin = PinId("held")
    private val source = Source(key, ThreadId("test"), "item")
    private val line = Line(source, "photo")
    private val closed = Closed(source.thread, "2032-01-01", "end")
    private val fit = Edition(key, 1, "shape", "fit")
    private val facts = checkNotNull(SeasonFacts.start(
        SeasonRoster(emptySet(), mapOf(source.thread to emptyList()), setOf(source.thread)),
    ).getOrNull())
    private val carry = Carry(inventory = Inventory(persistentMapOf(pin to PinState(1))))
    private val row = Stored(key, EpisodeResult(carry, Stats(), replay = Replay(7, persistentListOf(8))), facts)
    private val saved = checkNotNull(
        Snapshot.restore(Checkpoint(1, 0, Active(key, Journal()), emptyList())) { null },
    ).advance(Checkpoint(1, 1, null, listOf(row)), listOf(page))
    private val correction = HistoryCorrection(saved, row, fit, listOf(closed), mapOf(pin to source)) { saved }
    private val host = NotebookHost()
    private var inventory: HistoryCorrection.Packs? = null

    private fun install(compatible: Boolean): HistoryCorrection.Publication {
        host.withdraw()
        val pack = object : HistoryCorrection.Pack {
            override val edition = if (compatible) fit else fit.copy(version = 2, contentHash = "changed")
            override fun find(source: Source) = line.takeIf { source == line.source }
            override fun open(seed: Long, prior: Carry) = object : HistoryCorrection.Cursor {
                override var ended = false
                override val settled = emptyList<InteractionRecord>()
                override val lines = listOf(line)
                override fun consume(code: Int): Boolean {
                    ended = compatible && seed == 7L && code == 8
                    return ended
                }
            }
        }
        val next = HistoryCorrection.Packs(pack)
        inventory = next
        return checkNotNull(correction.observe(next) { inventory })
    }

    private fun book(view: HistoryCorrection.Publication) = host.begin().publish(
        key.copy(episode = 2), saved.pages, emptyList(), mapOf(key to { view.read()?.pages }),
    ) { view.read() != null }

    private fun media(view: HistoryCorrection.Publication): AwayMedia? {
        val thread = view.read()?.history?.threads?.single() as? Conversation ?: return null
        val edition = thread.edition
        val day = FittedDay(key.title.value, key.season.value, key.episode, edition.version, edition.contentHash)
        val frame = PreviewFirst<String>({ _, w, h -> IntArray(w * h) }).bind("p", 64, 64, ByteArray(28)).frame(0)
        return AwayMedia.show(
            day, true, false, true, thread.lines.map { Retained.Photo(it.words, "p") },
            mapOf("p" to IndexedPreview(day, frame)), "away", PictureOffer(day, "unit", 64),
        ) { if (view.read() != null) day else null }
    }

    @Test fun withdrawalDuringFindThenIdenticalReinstallNeedsFreshPageRowAndPress() {
        val prior = install(true)
        val oldBook = checkNotNull(book(prior))
        val oldPage = checkNotNull(oldBook.previous())
        val oldChat = checkNotNull(media(prior))
        val oldRow = oldChat.rows.single()
        assertNotNull(oldChat.offer)
        assertTrue(oldChat.find({ oldChat }) {
            host.withdraw()
            inventory = null
            true
        }.isEmpty())
        assertNull(prior.read())
        assertNull(media(prior))
        assertNull(book(prior))
        assertTrue(oldBook.pages.isEmpty())
        assertTrue(oldChat.rows.isEmpty())
        assertNull(oldChat.offer)

        val fresh = install(true)
        val chat = checkNotNull(media(fresh))
        assertEquals(oldChat.day, chat.day)
        assertNotSame(oldChat.day, chat.day)
        assertTrue(oldChat.rows.isEmpty())
        assertNull(oldChat.offer)
        assertFalse(oldChat.press(oldRow, { oldChat }) { _, _ -> fail() })
        assertFalse(chat.press(oldRow, { chat }) { _, _ -> fail() })
        assertTrue(chat.press(chat.rows.single(), { chat }) { _, target -> assertSame(chat.day, target.day) })
        val next = checkNotNull(book(fresh))
        assertNull(next.fromChip(oldPage, 2, 1, oldPage.signed.id))
        assertEquals(page.text, next.previous()?.signed?.text)
        assertSame(page, fresh.read()?.pages?.single())
        assertEquals(line, fresh.read()?.history?.open(pin))
    }

    @Test fun divergentReplayClosesConversationWithoutLosingIndependentPinOrSignature() {
        val prior = install(true)
        val old = checkNotNull(media(prior))
        val shown = checkNotNull(book(prior))
        val change = install(false)
        assertNull(prior.read())
        assertNull(old.offer)
        assertTrue(old.rows.isEmpty())
        assertTrue(shown.pages.isEmpty())
        val reading = checkNotNull(change.read())
        assertEquals(listOf(closed), reading.history.threads)
        assertNull(media(change))
        assertEquals(setOf(pin), reading.history.held)
        assertEquals(line, reading.history.open(pin))
        assertSame(page, reading.pages.single())
        assertEquals(page.text, book(change)?.previous()?.signed?.text)
    }
}
