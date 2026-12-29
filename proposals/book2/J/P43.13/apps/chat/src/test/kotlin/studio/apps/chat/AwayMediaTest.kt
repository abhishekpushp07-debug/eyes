package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.media.*
import studio.media.image.PreviewFirst

class AwayMediaTest {
    private val day = FittedDay("a", "s", 2, 3, "fit")
    private var installed: FittedDay? = day
    private val offer = PictureOffer(day, "u", 12_001_789)
    private val items = mutableListOf(
        Retained.Message("a"), Retained.Photo("alt", "p"), Retained.Voice("b", "0:06"),
        Retained.Paper("c"), Retained.ScanReader("d"), Retained.Pin("e", "f")
    )
    private val renderer = PreviewFirst<String>({ _, w, h -> IntArray(w * h) { 255 } })
    private val slot = renderer.bind("p", 800, 600, ByteArray(28))
    private val preview = IndexedPreview(day, slot.frame(0))
    private fun show(
        observed: FittedDay = day,
        finished: Boolean = true,
        playing: Boolean = false,
        settled: Boolean = true,
        index: IndexedPreview = preview,
        target: PictureOffer? = offer,
    ) = AwayMedia.show(observed, finished, playing, settled, items, mapOf("p" to index), "away", target) { installed }

    @Test fun everyRowSurvivesAndVisibleWordsRemainSearchable() {
        val view = show()!!
        assertEquals(items, view.rows.map { it.content })
        items.clear()
        assertEquals(6, view.rows.size)
        val frame = view.rows.single { it.awayMark == "away" }.frame!!
        assertEquals(800 to 600, frame.width to frame.height)
        assertEquals(255, frame.preview!![0])
        assertFalse(frame.broken)
        assertNull(frame.image)
        for (row in view.rows) assertSame(row, view.find({ view }) { it == row.content.words }.single())
        assertSame(view.rows.last(), view.find({ view }) { it == "f" }.single())
    }

    @Test fun onlyOriginalPhotoRoutesExactSizeOnceEvenDuringDispatch() {
        val view = show()!!
        val row = view.rows[1]
        assertFalse(view.press(view.rows[0], { view }) { _, _ -> fail() })
        assertFalse(view.press(show()!!.rows[1], { view }) { _, _ -> fail() })
        val sent = mutableListOf<PictureOffer>()
        assertTrue(view.press(row, { view }) { sender, target ->
            assertSame(view, sender)
            sent += target
            assertFalse(view.press(row, { view }) { _, _ -> fail() })
        })
        assertEquals(listOf(offer), sent)
    }

    @Test fun noActivePlayAndNoFindOrDeferredPressAcrossRemovalOrRestore() {
        assertNull(show(finished = false))
        assertNull(show(playing = true))
        assertNull(show(settled = false))
        val old = show()!!
        assertTrue(old.find({ null }) { error("lookup") }.isEmpty())
        val fresh = show()!!
        assertFalse(old.press(old.rows[1], { fresh }) { _, _ -> fail() })
        assertFalse(old.press(old.rows[1], { old }) { _, _ -> fail() })
        assertTrue(fresh.press(fresh.rows[1], { fresh }) { _, _ -> })
    }

    @Test fun onlyExactFittedEditionCanSupplyPreviewAndOffer() {
        for (other in listOf(day.copy(title = "b"), day.copy(season = "x"), day.copy(episode = 1),
            day.copy(version = 4), day.copy(hash = "prior"))) {
            assertNull(show(index = preview.copy(day = other)))
            val readOnly = show(target = offer.copy(day = other))!!
            assertNull(readOnly.offer)
            assertFalse(readOnly.press(readOnly.rows[1], { readOnly }) { _, _ -> fail() })
        }
        for (bytes in listOf(0L, -1L, 60_000_001L)) assertNull(show(target = offer.copy(bytes = bytes))!!.offer)
        slot.complete(null, 1)
        assertNull(show(index = IndexedPreview(day, slot.frame(2))))
    }

    @Test fun retirementDuringInitialOrFinalReadSuppressesLookupOrResult() {
        for (at in listOf(1, 8)) {
            val view = show()!!
            var reads = 0
            var matches = 0
            val hits = view.find({
                if (++reads == at) assertTrue(view.press(view.rows[1], { view }) { _, _ -> })
                view
            }) {
                matches++
                it == "a"
            }
            assertTrue(hits.isEmpty())
            assertEquals(at - 1, matches)
            val refreshed = show()!!
            assertEquals(1, refreshed.find({ refreshed }) { it == "a" }.size)
        }
    }

    @Test fun evictionDropsRowsLookupAndOfferEvenWhenReinstallingIdenticalBytes() {
        val old = show()!!
        val row = old.rows[1]
        val cold = show()!!
        assertSame(old.day, cold.day)
        assertSame(offer, cold.offer)
        assertEquals(items.size, cold.rows.size)
        installed = null
        assertTrue(old.rows.isEmpty())
        assertNull(cold.offer)
        assertNull(show())
        val fresh = day.copy()
        installed = fresh
        assertTrue(old.rows.isEmpty())
        assertTrue(old.find({ old }) { error("retired lookup") }.isEmpty())
        assertFalse(old.press(row, { old }) { _, _ -> fail() })
        assertNull(show(observed = fresh))
        val current = preview.copy(day = fresh)
        assertNull(show(observed = fresh, index = current)!!.offer)
        val rebuilt = show(observed = fresh, index = current, target = offer.copy(day = fresh))!!
        assertTrue(rebuilt.press(rebuilt.rows[1], { rebuilt }) { _, target -> assertSame(fresh, target.day) })
    }

    @Test fun retirementInsideMatcherOrPressCannotPublishAResultOrRoute() {
        val view = show()!!
        var reads = 0
        assertTrue(view.find({ view }) {
            reads++
            installed = null
            true
        }.isEmpty())
        assertEquals(1, reads)
        val next = day.copy()
        installed = next
        val rebuilt = show(observed = next, index = preview.copy(day = next), target = offer.copy(day = next))!!
        assertFalse(rebuilt.press(rebuilt.rows[1], {
            installed = null
            rebuilt
        }) { _, _ -> fail() })
    }

    @Test fun pendingFindSpendsTheOldViewBeforeInventoryOrLookupEvenIfTheSameDayReturns() {
        var reads = 0
        val old = AwayMedia.show(day, true, false, true, items, mapOf("p" to preview), "away", offer) {
            reads++
            installed
        }!!
        val photo = old.rows[1]
        reads = 0
        assertTrue(old.find({ null }) { error("pending lookup") }.isEmpty())
        assertEquals(0, reads)
        assertTrue(old.find({ old }) { error("replayed lookup") }.isEmpty())
        assertFalse(old.press(photo, { old }) { _, _ -> fail() })
        assertEquals(0, reads)
        val rebuilt = show()!!
        assertEquals(1, rebuilt.find({ rebuilt }) { it == "a" }.size)
        assertTrue(rebuilt.press(rebuilt.rows[1], { rebuilt }) { _, _ -> })
    }
}
