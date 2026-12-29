package studio.app

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.PaperPin.Card
import studio.apps.evidence.pin.PaperPin.FileStart
import studio.apps.evidence.pin.PaperPin.Origin
import studio.apps.evidence.pin.PaperPin.Pin
import studio.apps.evidence.pin.PaperPin.Size
import studio.apps.evidence.pin.PaperPin.Target
import studio.apps.files.doc.*
import studio.script.model.ir.*

internal class PaperCardsTest {
    private val size = Size(100, 120)
    private val typed = TemplateParams(
        "typed", Margins(4, 0, 4, 0), FontRole.MONOSPACE, Numbering.ROMAN, header = "H", footer = "F"
    )
    private val catalog = mapOf("a" to typed, "b" to typed.copy(base = "register"))
    private val measured = mutableListOf<String>()
    private val templates = TemplateEngine(catalog, TextHeight { slot, scale ->
        measured.add(slot.text)
        (40 * scale).toInt()
    })
    private val first = Page(listOf(Para(listOf("one", "two", "three", "four"), "auto")))
    private val fifth = Para(listOf("line five"), "auto", Hand.HAND_A)
    private val doc = Document("text", "a", listOf(first, Page(listOf(Rule(), fifth))), DocMeta(), 7)
    private val rows = listOf(Row(listOf("k", "v")), Row(listOf("1", "2"), Hand.HAND_B))
    private val register = Document("grid", "b", listOf(Page(rows)), DocMeta())
    private val files = listOf(PaperFile("x", "file", doc), PaperFile("y", "file", register))
    private val line = Target("x", 2, 5)
    private val rendered = mutableListOf<List<CardSheet>>()

    private fun board(pins: List<Pin>, image: () -> Size = { size }) =
        paperCards(files, pins, templates, Hands { true }, 400, 1f, size, { it }) { cards, dimensions ->
            assertEquals(size, dimensions)
            rendered.add(cards)
            image()
        }

    @Test fun typedMiniatureFitsTheWholeFirstPageAndRendersOnce() {
        val board = board(listOf(Pin("p", listOf(FileStart("x")))))
        repeat(10) { assertEquals(Card.Pages(size, 1), board.card("p")) }
        val mini = rendered.single().single()
        assertEquals(1, mini.page)
        assertEquals("x", mini.file)
        assertEquals(.25f, mini.scale, 0f)
        assertEquals(listOf("H", "I", "one", "two", "three", "four", "F"),
            mini.sheet.lines.flatMap { it.slots }.map { it.text })
        assertFalse("k" in measured)
        assertTrue(board.open("p", Target("x", 1, 1)) { assertEquals("x", it.file) })
    }

    @Test fun stackUsesTheRegisterGridAndTheSecondTypedSheetInSourceOrder() {
        val board = board(listOf(Pin("s", listOf(FileStart("y"), line))))
        assertEquals(Card.Pages(size, 2), board.card("s"))
        val stack = rendered.single()
        assertEquals(listOf("y" to 1, "x" to 2), stack.map { it.file to it.page })
        val grid = stack.first().sheet.lines.filter { it.source != null }.flatMap { it.slots }
        assertEquals(listOf(Part.COLUMN, Part.COLUMN, Part.CELL, Part.CELL), grid.map { it.part })
        assertTrue(grid.all { it.ruling == Ruling.GRID })
        val second = stack.last().sheet.lines.single { it.source != null }
        assertEquals(5, second.source)
        assertEquals(listOf("II", "line five"), second.slots.map { it.text })
        assertTrue(board.open("s", line) { assertEquals(line, it) })
    }

    @Test fun quotesKeepTheDirectoryEntryAndUseTheResolvedFamilyWithoutGeneratedNumbering() {
        val board = board(listOf(
            Pin("l", listOf(line), Origin.LINE),
            Pin("m", listOf(line), Origin.MARKED_WORDS),
            Pin("t", listOf(Target("x", 1, 1)), Origin.LINE),
        ))
        for (id in listOf("l", "m")) {
            assertEquals(Card.Quotation("file", PaperPin.Line(5, "line five", "cursive")), board.card(id))
            assertTrue(board.open(id, line) { assertEquals(line, it) })
            assertFalse(board.open(id, line.copy(file = doc.id)) { error("Transcript substituted") })
        }
        assertEquals(Card.Quotation("file", PaperPin.Line(1, "one", "monospace")), board.card("t"))
        assertTrue(rendered.isEmpty())
    }

    @Test fun wrongSizeIsNotCachedAndAnUnshownPageCannotSupplyAPin() {
        val p = Pin("p", listOf(line))
        val local = board(listOf(p)) { if (rendered.size == 1) Size(400, 500) else size }
        assertNull(local.card("p"))
        repeat(2) { assertEquals(Card.Pages(size, 1), local.card("p")) }
        assertEquals(2, rendered.size)
        assertThrows(IllegalArgumentException::class.java) {
            board(listOf(p.copy(sources = listOf(line.copy(page = 3)))))
        }
    }
}
