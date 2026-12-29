package studio.app

import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.PaperPin.Line
import studio.apps.evidence.pin.PaperPin.Page
import studio.apps.evidence.pin.PaperPin.Size
import studio.apps.files.doc.Hands
import studio.apps.files.doc.Sheet
import studio.apps.files.doc.TemplateEngine
import studio.script.model.ir.Document

/** An entry in the visible directory. Its key may differ from the transcript id. */
internal data class PaperFile(val id: String, val name: String, val document: Document)

internal data class CardSheet(val file: String, val page: Int, val sheet: Sheet, val scale: Float)

/** Measure at reading width, then fit each complete sheet to the card without reflowing its text. */
internal fun <I : Any> paperCards(
    files: List<PaperFile>,
    pins: List<PaperPin.Pin>,
    templates: TemplateEngine,
    hands: Hands,
    width: Int,
    fontScale: Float,
    size: Size,
    imageSize: (I) -> Size,
    draw: (List<CardSheet>, Size) -> I?,
): PaperPin<I> {
    val used = pins.flatMap { pin -> pin.sources.map { it.file } }.toSet()
    val layouts = mutableMapOf<String, List<Sheet>>()
    val documents = files.filter { it.id in used }.map { file ->
        val doc = file.document
        val sheets = templates.measure(doc, width, fontScale).sheets
        layouts[file.id] = sheets
        val rows = doc.indexedLines()
        val pages = sheets.mapIndexed { index, sheet ->
            val lines = sheet.lines.mapNotNull { box ->
                val number = box.source ?: return@mapNotNull null
                val row = rows[number - 1]
                require(row.page == index + 1)
                Line(number, row.text, hands.style(box.slots.first()).family)
            }
            Page(index + 1, lines)
        }
        PaperPin.Document(file.id, file.name, doc.template, pages)
    }
    return PaperPin(documents, pins, size) { pages, target ->
        val cards = pages.map { page ->
            val number = page.page.number
            val sheet = layouts.getValue(page.file)[number - 1]
            val fit = minOf(target.width.toFloat() / width, target.height.toFloat() / sheet.height)
            CardSheet(page.file, number, sheet, fit)
        }
        draw(cards, target)?.takeIf { imageSize(it) == target }
    }
}
