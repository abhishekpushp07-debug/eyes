package studio.apps.files.doc

import kotlin.math.roundToInt
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

/** The catalog is the decoded title table. A viewer submits only documents bound against that same table. */
public class TemplateEngine(
    templates: Map<String, TemplateParams>,
    private val textHeight: TextHeight,
    private val density: Float = 1f,
) : TemplateLayout {
    private val templates = templates.toMap()

    init { require(density.isFinite() && density > 0f) }

    override fun measure(doc: Document, width: Int, scale: Float): PageLayout {
        require(width > 0 && scale.isFinite() && scale > 0f)
        val p = templates.getValue(doc.template)
        val margins = p.marginsDp
        val left = (margins.left * density).coerceAtMost(width - 1f)
        val span = (width - left - margins.right * density).coerceAtLeast(1f)
        val card = p.base == "card"
        val centered = if (card) Alignment.CENTER else Alignment.START
        var source = 0
        var auto = 0
        val sheets = doc.pages.mapIndexed { pageIndex, page ->
            val lines = mutableListOf<LineBox>()
            var y = (margins.top * density).roundToInt()
            var firstRow = true
            var salutation = p.base == "letter" && pageIndex == 0

            fun add(index: Int?, slots: List<Slot>) {
                val height = slots.maxOf {
                    if (it.part == Part.RULE) density.roundToInt() else textHeight.measure(it, scale)
                }.coerceAtLeast(1)
                lines.add(LineBox(index, y, height, slots))
                y = Math.addExact(y, height)
            }

            fun decoration(part: Part, text: String?, align: Alignment = centered) {
                if (text != null) add(null, listOf(
                    Slot(part, text, left, span, align, p.face, Hand.TYPED, null, Ruling.NONE)
                ))
            }

            decoration(Part.HEADER, p.header)
            if (p.base == "mail" && pageIndex == 0) {
                decoration(Part.SENDER, doc.meta.sender)
                decoration(Part.DATE, doc.meta.received, Alignment.END)
            }

            for (block in page.blocks) {
                fun slot(
                    part: Part,
                    text: String,
                    start: Float = 0f,
                    fraction: Float = 1f,
                    align: Alignment = centered,
                    ruling: Ruling = Ruling.NONE,
                ) = Slot(part, text, left + span * start, span * fraction, align, p.face, block.hand, block.ink, ruling)

                when (block) {
                    is Rule -> add(null, listOf(slot(Part.RULE, "", ruling = Ruling.BELOW)))
                    is Field -> add(++source, listOf(
                        slot(Part.LABEL, block.label, 0f, .4f),
                        slot(Part.VALUE, block.value, .4f, .6f, ruling = Ruling.BELOW),
                    ))
                    is Row -> {
                        val count = block.cells.size.toFloat()
                        add(++source, block.cells.mapIndexed { i, cell ->
                            val last = i == block.cells.lastIndex
                            when (p.base) {
                                "register" -> slot(
                                    if (firstRow) Part.COLUMN else Part.CELL, cell, i / count, 1 / count,
                                    ruling = Ruling.GRID,
                                )
                                "statement" -> slot(
                                    if (last) Part.AMOUNT else Part.CELL, cell, i / count, 1 / count,
                                    if (last) Alignment.END else Alignment.START, Ruling.BELOW,
                                )
                                "capture" -> slot(Part.MESSAGE, cell, .05f + .9f * i / count, .9f / count)
                                else -> slot(Part.CELL, cell, i / count, 1 / count)
                            }
                        })
                        firstRow = false
                    }
                    is Para -> {
                        val token = when (val n = block.number) {
                            "auto" -> p.numbering.token(++auto)
                            else -> n
                        }
                        block.lines.forEachIndexed { offset, text ->
                            val words = when {
                                salutation && token == null -> slot(Part.SALUTATION, text, align = p.salutation)
                                token != null -> slot(Part.TEXT, text, .2f, .8f)
                                else -> slot(Part.TEXT, text)
                            }
                            if (token != null && offset == 0) {
                                add(++source, listOf(slot(Part.NUMBER, token, 0f, .2f), words))
                            } else add(++source, listOf(words))
                        }
                        salutation = false
                    }
                    is Heading -> block.lines.forEach { add(++source, listOf(slot(Part.HEADING, it))) }
                    is Signature -> block.lines.forEach {
                        add(++source, listOf(slot(Part.SIGNATURE, it, align = if (card) centered else p.signOff)))
                    }
                    is Stamp -> block.lines.forEach { add(++source, listOf(slot(Part.STAMP, it))) }
                    is Annotation -> block.lines.forEach { add(++source, listOf(slot(Part.ANNOTATION, it))) }
                }
            }
            decoration(Part.FOOTER, p.footer)
            Sheet(p.tint, Math.addExact(y, (margins.bottom * density).roundToInt()), lines.toList())
        }
        return PageLayout(width, sheets)
    }
}

private val roman = listOf(
    1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L",
    40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
)

private fun Numbering.token(index: Int): String = when (this) {
    Numbering.BRACKET -> "($index)"
    Numbering.FULL_STOP -> "$index."
    Numbering.ROMAN -> buildString {
        var n = index
        for ((value, digits) in roman) {
            repeat(n / value) { append(digits) }
            n %= value
        }
    }
}
