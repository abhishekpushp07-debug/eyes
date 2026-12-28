package studio.apps.files

import kotlin.math.ceil
import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

class TemplateEngineTest {
    private val params = TemplateParams("typed", Margins(4, 3, 6, 2), FontRole.MONOSPACE, Numbering.BRACKET)
    private val metrics = TextHeight { slot, scale ->
        val rows = ceil(slot.text.length * scale / slot.width).toInt().coerceAtLeast(1)
        ceil(10 * rows * scale).toInt()
    }

    private fun template(p: TemplateParams) = TemplateEngine(mapOf("sample" to p), metrics)
    private fun doc(vararg blocks: Block) = Document("paper", "sample", listOf(Page(blocks.toList())), DocMeta())

    private fun layout(base: String, vararg blocks: Block): List<LineBox> =
        template(params.copy(base = base)).measure(doc(*blocks), 110, 1f).sheets.single().lines

    @Test fun threeStylesChangeOnlyTheGeneratedTokens() {
        val d = doc(*List(3) { Para(listOf("sample $it"), "auto") }.toTypedArray())
        val expected = mapOf(
            Numbering.BRACKET to listOf("(1)", "(2)", "(3)"),
            Numbering.FULL_STOP to listOf("1.", "2.", "3."),
            Numbering.ROMAN to listOf("I", "II", "III"),
        )
        for ((style, tokens) in expected) {
            val lines = template(params.copy(numbering = style)).measure(d, 110, 1f).sheets.single().lines
            assertEquals(listOf(1, 2, 3), lines.map { it.source })
            assertEquals(tokens, lines.map { it.slots.first().text })
            assertEquals(d.indexedLines().map { it.text }, lines.map { it.slots.last().text })
            assertTrue(lines.all { it.slots.first().part == Part.NUMBER })
        }
    }

    @Test fun sourceOrderSurvivesDecorationsWrappingAndContinuationPages() {
        val d = doc()
        val p = params.copy(header = "above", footer = "below", numbering = Numbering.ROMAN)
        val pages = listOf(
            Page(listOf(Para(listOf("first", "second"), "auto"), Annotation(listOf("a")), Rule())),
            Page(listOf(Para(listOf("x"), "auto"), Para(listOf("y"), "auto"), Para(listOf("z"), "auto"))),
        )
        val paper = d.copy(pages = pages, stubPages = 5)
        val engine = TemplateEngine(mapOf("sample" to p), metrics, density = 2f)
        val sheets = engine.measure(paper, 120, 1.3f).sheets
        assertEquals(2, sheets.size)
        val lines = sheets.flatMap { it.lines }
        assertEquals(paper.indexedLines().map { it.index }, lines.mapNotNull { it.source })
        assertEquals(listOf("I", "II", "III", "IV"),
            lines.flatMap { it.slots }.filter { it.part == Part.NUMBER }.map { it.text })
        for (sheet in sheets) {
            val first = sheet.lines.first()
            val last = sheet.lines.last()
            assertEquals(Part.HEADER, first.slots.single().part)
            assertEquals(Part.FOOTER, last.slots.single().part)
            assertEquals(8f, first.slots.single().left)
            assertEquals(100f, first.slots.single().width)
            assertEquals(6, first.top)
            assertEquals(last.top + last.height + 4, sheet.height)
            assertTrue(sheet.lines.zipWithNext().all { (a, b) -> a.top + a.height == b.top })
            assertTrue(sheet.lines.flatMap { it.slots }.all { it.face == FontRole.MONOSPACE })
        }
    }

    @Test fun ruledFieldsGrowAtTheTallestCellWithoutChangingAddresses() {
        val engine = template(params.copy(base = "form"))
        val d = doc(Heading(listOf("sample")), Field("k", "x".repeat(60)), Field("key", ""))
        val small = engine.measure(d, 110, 1f).sheets.single().lines
        val big = engine.measure(d, 110, 1.3f).sheets.single().lines
        assertEquals(listOf(Part.HEADING, Part.LABEL, Part.VALUE, Part.LABEL, Part.VALUE),
            big.flatMap { it.slots }.map { it.part })
        assertEquals(listOf(1, 2, 3), big.map { it.source })
        assertTrue(big[1].height > small[1].height * 2)
        assertEquals(big[1].top + big[1].height, big.last().top)
        assertEquals(Ruling.BELOW, big.last().slots.last().ruling)
        assertEquals("", big.last().slots.last().text)
    }

    @Test fun registerAndStatementShareSourceRowsButUseDifferentRules() {
        val row = Row(listOf("x", "y"))
        val rows = layout("register", row, row.copy(cells = listOf("1", "2")))
        assertTrue(rows.first().slots.all { it.part == Part.COLUMN })
        assertTrue(rows.last().slots.all { it.part == Part.CELL })
        assertTrue(rows.flatMap { it.slots }.all { it.ruling == Ruling.GRID })
        assertEquals(listOf(4f, 54f), rows.first().slots.map { it.left })
        val chart = layout("statement", Heading(listOf("a")), row)
        assertEquals(Part.HEADING, chart.first().slots.single().part)
        assertEquals(Part.AMOUNT, chart.last().slots.last().part)
        assertEquals(Alignment.END, chart.last().slots.last().align)
        assertTrue(chart.last().slots.all { it.ruling == Ruling.BELOW })
    }

    @Test fun letterUsesCallerTintAndPositionsWithIndependentAnnotationStyle() {
        val p = params.copy(base = "letter", tint = "tint-1", face = FontRole.SERIF,
            salutation = Alignment.END, signOff = Alignment.CENTER)
        val d = doc(Para(listOf("a")), Para(listOf("b"), hand = Hand.HAND_A, ink = "black"),
            Annotation(listOf("c"), Hand.HAND_B, "blue"), Signature(listOf("d")))
        val pages = d.pages + Page(listOf(Para(listOf("e"))))
        val sheets = template(p).measure(d.copy(pages = pages), 110, 1f).sheets
        val sheet = sheets.first()
        val next = sheets.last().lines.single().slots.single()
        assertEquals(Part.TEXT, next.part)
        assertEquals(Alignment.START, next.align)
        val slots = sheet.lines.map { it.slots.single() }
        assertEquals("tint-1", sheet.tint)
        assertEquals(listOf(Part.SALUTATION, Part.TEXT, Part.ANNOTATION, Part.SIGNATURE), slots.map { it.part })
        assertEquals(Alignment.END, slots.first().align)
        assertEquals(Alignment.CENTER, slots.last().align)
        assertEquals(Hand.HAND_A, slots[1].hand)
        assertEquals(Hand.HAND_B, slots[2].hand)
        assertEquals("blue", slots[2].ink)
        assertTrue(slots.all { it.face == FontRole.SERIF })
    }

    @Test fun mailPreservesLiteralNumbersAndDisplaysSuppliedFactsOnlyOnce() {
        val d = doc(Para(listOf("a"), "003)"), Para(listOf("b"), "i."))
        val mail = d.copy(meta = DocMeta(sender = "a", received = "b"), pages = d.pages + d.pages)
        val sheets = template(params.copy(base = "mail")).measure(mail, 110, 1f).sheets
        assertEquals(listOf(Part.SENDER, Part.DATE), sheets.first().lines.take(2).map { it.slots.single().part })
        assertEquals(listOf("003)", "i."), sheets.last().lines.map { it.slots.first().text })
        assertEquals(listOf(1, 2, 3, 4), sheets.flatMap { it.lines }.mapNotNull { it.source })
        assertTrue(layout("mail", Para(listOf("a"))).single().source == 1)
    }

    @Test fun cardIsCenteredAndCaptureKeepsNeutralInsetRows() {
        val card = layout("card", Heading(listOf("h")), Para(listOf("a")), Signature(listOf("b")))
        assertTrue(card.flatMap { it.slots }.all { it.align == Alignment.CENTER })
        val bubble = layout("capture", Row(listOf("a", "b"))).single()
        assertTrue(bubble.slots.all { it.part == Part.MESSAGE })
        assertTrue(bubble.slots.first().left > 4)
        assertTrue(bubble.slots.last().let { it.left + it.width < 104 })
        assertEquals(listOf("a", "b"), bubble.slots.map { it.text })
    }

    @Test fun catalogIsASnapshotAndInvalidMeasurementsAreRefused() {
        val catalog = mutableMapOf("sample" to params)
        val engine = TemplateEngine(catalog, metrics)
        catalog.clear()
        val d = doc(Para(listOf("a")))
        assertTrue(engine.measure(d, 1, 1f).sheets.single().lines.single().slots.single().width > 0)
        assertThrows(IllegalArgumentException::class.java) { params.copy(base = "unknown") }
        assertThrows(IllegalArgumentException::class.java) { engine.measure(d, 100, Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) { engine.measure(d, 0, 1f) }
    }
}
