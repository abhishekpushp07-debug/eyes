package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.PaperPin.Card
import studio.apps.evidence.pin.PaperPin.Detail
import studio.apps.evidence.pin.PaperPin.Document
import studio.apps.evidence.pin.PaperPin.FileStart
import studio.apps.evidence.pin.PaperPin.Line
import studio.apps.evidence.pin.PaperPin.Miniature
import studio.apps.evidence.pin.PaperPin.Origin
import studio.apps.evidence.pin.PaperPin.Page
import studio.apps.evidence.pin.PaperPin.Pin
import studio.apps.evidence.pin.PaperPin.Size
import studio.apps.evidence.pin.PaperPin.Target

internal class PaperPinTest {
    private val first = Page(1, (1..3).map { Line(it, "L$it", "serif") })
    private val fifth = Line(5, "L5", "hand")
    private val second = Page(2, listOf(Line(4, "L4", "regular"), fifth))
    private val typed = Document("a", "same", "typed", listOf(first, second))
    private val register = Document("b", "same", "register", listOf(Page(1, listOf(Line(1, "L1", "mono")))))
    private val files = listOf(typed, register)
    private val start = Target("a", 1, 1)
    private val saved = Target("a", 2, 5)
    private val cell = Target("b", 1, 1)
    private val pins = listOf(
        Pin("single", listOf(start)),
        Pin("line", listOf(saved), Origin.LINE),
        Pin("words", listOf(saved), Origin.MARKED_WORDS),
        Pin("stack", listOf(cell, saved)),
        Pin("other", emptyList()),
    )
    private val size = Size(112, 156)
    private val calls = mutableListOf<Pair<List<Miniature>, Size>>()
    private val board = PaperPin(files, pins, size) { pages, dimensions ->
        calls.add(pages to dimensions)
        Any()
    }

    @Test
    fun typedPinOpensTheFirstLineAndReusesOneCardForTenBoardOpenings() {
        val rendered = board.card("single") as Card.Pages
        assertEquals(1, rendered.stackSize)
        repeat(9) { assertSame(rendered, board.card("single")) }
        assertEquals(listOf(listOf(Miniature("a", "typed", first)) to size), calls)
        val detail = board.details("single").single()
        val opened = mutableListOf<Target>()
        assertTrue(board.open("single", detail.target) { opened.add(it) })
        assertEquals(listOf(start), opened)
    }

    @Test
    fun fileOnlySourceBindsTheNumberedStartAndKeepsExplicitStackAnchors() {
        val unordered = typed.copy(pages = listOf(second, first.copy(lines = first.lines.reversed())))
        val records = register.copy(pages = register.pages + second)
        val explicit = saved.copy(file = "b")
        val mixed = Pin("mixed", listOf(FileStart("a"), explicit))
        val local = PaperPin(listOf(unordered, records), listOf(mixed), size) { pages, _ ->
            pages.map { it.file to it.page.number }
        }
        val opened = mutableListOf<Target>()
        for (detail in local.details("mixed")) {
            assertTrue(local.open("mixed", detail.target) { opened.add(it) })
        }
        assertEquals(listOf(start, explicit), opened)
        assertEquals(Card.Pages(listOf("a" to 1, "b" to 2), 2), local.card("mixed"))
        assertFalse(local.open("mixed", saved) { error("Wrong page") })
    }

    @Test
    fun fileOnlySourceSkipsDecorativePagesWithoutSkippingDocumentLineOne() {
        val decorated = typed.copy(pages = listOf(Page(1, emptyList()), first.copy(number = 2)))
        val story = Pin("paper", listOf(FileStart("a")))
        val local = PaperPin(listOf(decorated), listOf(story), size) { pages, _ -> pages.single().page.number }
        val anchor = start.copy(page = 2)
        assertEquals(Card.Pages(2, 1), local.card("paper"))
        assertTrue(local.open("paper", anchor) { assertEquals(anchor, it) })
        assertFalse(local.open("paper", start) { error("Decorative page") })
    }

    @Test
    fun fileOnlySourceCannotSkipAHiddenStartOrStandInForAPlayerSelection() {
        val source = listOf(FileStart("a"))
        fun rejected(document: Document, origin: Origin) {
            assertThrows(IllegalArgumentException::class.java) {
                PaperPin(listOf(document), listOf(Pin("p", source, origin)), size) { _, _ -> error("Invalid render") }
            }
        }
        rejected(typed.copy(pages = listOf(second)), Origin.STORY)
        rejected(typed.copy(pages = listOf(first.copy(lines = first.lines.drop(1)))), Origin.STORY)
        rejected(typed, Origin.LINE)
        rejected(typed, Origin.MARKED_WORDS)
    }

    @Test
    fun savedLineAndMarkedWordsQuoteTheEntireFifthLineInItsOwnTypeface() {
        val opened = mutableListOf<Target>()
        for (pin in listOf("line", "words")) {
            assertEquals(Card.Quotation(typed.name, fifth), board.card(pin))
            assertTrue(board.open(pin, board.details(pin).single().target) { opened.add(it) })
        }
        assertEquals(listOf(saved, saved), opened)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun stackUsesOneRenderAndKeepsTheFileOrderEvenWhenNamesMatch() {
        repeat(10) { assertEquals(2, (board.card("stack") as Card.Pages).stackSize) }
        val pages = listOf(Miniature("b", "register", register.pages.single()), Miniature("a", "typed", second))
        assertEquals(pages to size, calls.single())
        assertEquals(listOf(Detail("same", cell), Detail("same", saved)), board.details("stack"))
        val opened = mutableListOf<Target>()
        board.details("stack").forEach { entry ->
            assertTrue(board.open("stack", entry.target) { opened.add(it) })
        }
        assertEquals(listOf(cell, saved), opened)
    }

    @Test
    fun changingAnyCoordinateOrSubstitutingAnotherPinCannotNavigate() {
        val wrong = listOf(
            saved.copy(file = "b"),
            saved.copy(page = 1),
            saved.copy(line = 4),
            start,
            cell,
        )
        for (target in wrong) {
            assertFalse(board.open("line", target) { error("Unexpected navigation") })
        }
        assertFalse(board.open("missing", saved) { error("Unknown pin") })
        assertFalse(board.open("other", saved) { error("Non-paper pin") })
    }

    @Test
    fun pickerPreservesCandidateOrderWithoutAddingOmittedFilesOrRendering() {
        val candidates = listOf("missing", "words", "other", "stack", "single")
        assertEquals(listOf("words", "stack", "single"), board.papersOnly(candidates))
        assertTrue(board.details("other").isEmpty())
        assertNull(board.card("other"))
        assertNull(board.card("missing"))
        assertTrue(calls.isEmpty())
    }

    @Test
    fun badTargetsAndAmbiguousIdsAreRejectedBeforeRendering() {
        fun invalid(documents: List<Document> = files, bindings: List<Pin> = pins) {
            assertThrows(IllegalArgumentException::class.java) {
                PaperPin(documents, bindings, size) { _, _ -> error("Invalid board rendered") }
            }
        }
        invalid(files + typed)
        invalid(bindings = pins + pins.first())
        invalid(listOf(typed.copy(pages = listOf(first, first))), emptyList())
        invalid(listOf(typed.copy(pages = listOf(first, Page(2, first.lines)))), emptyList())
        invalid(bindings = listOf(Pin("same", listOf(start, saved))))
        invalid(bindings = listOf(Pin("multi", listOf(start, cell), Origin.LINE)))
        invalid(bindings = listOf(Pin("missing", emptyList(), Origin.MARKED_WORDS)))
        for (bad in listOf(saved.copy(file = "absent"), saved.copy(page = 3), saved.copy(line = 1))) {
            invalid(bindings = listOf(Pin("bad", listOf(bad))))
        }
        assertThrows(IllegalArgumentException::class.java) { Size(0, 7) }
    }

    @Test
    fun lateSourceMutationsCannotChangeTheImageOrItsRoute() {
        val lines = first.lines.toMutableList()
        val pages = mutableListOf(Page(1, lines))
        val references = mutableListOf(start)
        val local = PaperPin(listOf(typed.copy(pages = pages)), listOf(Pin("p", references)), size) { input, _ ->
            input.single().page.lines.first()
        }
        references[0] = cell
        lines.clear()
        pages.clear()
        assertEquals(Card.Pages(first.lines.first(), 1), local.card("p"))
        assertEquals(listOf(Detail(typed.name, start)), local.details("p"))
        assertThrows(UnsupportedOperationException::class.java) { (local.details("p") as MutableList<*>).clear() }
        assertFalse(local.open("p", cell) { error("Changed source") })
    }

    @Test
    fun unavailableInterruptedAndReentrantRendersCannotInstallAPartialCard() {
        var count = 0
        lateinit var local: PaperPin<String>
        local = PaperPin(files, pins, size) { _, _ ->
            count++
            assertNull(local.card("single"))
            when (count) {
                1 -> null
                2 -> error("interrupted")
                else -> "image"
            }
        }
        assertNull(local.card("single"))
        assertThrows(IllegalStateException::class.java) { local.card("single") }
        assertEquals(Card.Pages("image", 1), local.card("single"))
        assertEquals(Card.Pages("image", 1), local.card("single"))
        assertEquals(3, count)
    }

    @Test
    fun replacementBoardCannotReuseAnOldSizeOrAnEarlierFileRevision() {
        val old = board.card("single")
        val changed = typed.copy(template = "changed")
        val updated = PaperPin(listOf(changed), listOf(pins.first()), Size(30, 40)) { pages, dimensions ->
            pages.single().template to dimensions
        }
        assertEquals(Card.Pages("changed" to Size(30, 40), 1), updated.card("single"))
        assertSame(old, board.card("single"))
    }
}
