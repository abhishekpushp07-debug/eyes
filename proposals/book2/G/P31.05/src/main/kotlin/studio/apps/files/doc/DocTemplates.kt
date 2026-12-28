package studio.apps.files.doc

import studio.script.model.ir.Document
import studio.script.model.ir.Hand

public interface TemplateLayout {
    public fun measure(doc: Document, width: Int, scale: Float): PageLayout
}

public data class Margins(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    init { require(left >= 0 && top >= 0 && right >= 0 && bottom >= 0) }
}

public enum class FontRole { MONOSPACE, SERIF, SANS_SERIF }
public enum class Alignment { START, CENTER, END }
public enum class Numbering { BRACKET, FULL_STOP, ROMAN }

public data class TemplateParams(
    val base: String,
    val marginsDp: Margins,
    val face: FontRole,
    val numbering: Numbering,
    val header: String? = null,
    val footer: String? = null,
    val tint: String? = null,
    val salutation: Alignment = Alignment.START,
    val signOff: Alignment = Alignment.END,
) {
    init { require(base in bases) }

    public companion object {
        public val bases: Set<String> = setOf("typed", "form", "register", "statement", "letter", "card", "mail", "capture")
    }
}

public enum class Part {
    HEADER, FOOTER, HEADING, TEXT, NUMBER, LABEL, VALUE, COLUMN, CELL, AMOUNT, SALUTATION, SIGNATURE, STAMP,
    SENDER, DATE, MESSAGE, ANNOTATION, RULE,
}

public enum class Ruling { NONE, BELOW, GRID }

/** Measured slots use pixels. The host shapes and wraps text within each slot using its resolved system face. */
public data class Slot(
    val part: Part,
    val text: String,
    val left: Float,
    val width: Float,
    val align: Alignment,
    val face: FontRole,
    val hand: Hand,
    val ink: String?,
    val ruling: Ruling,
)

public fun interface TextHeight {
    public fun measure(slot: Slot, scale: Float): Int
}

public data class LineBox(val source: Int?, val top: Int, val height: Int, val slots: List<Slot>)
public data class Sheet(val tint: String?, val height: Int, val lines: List<LineBox>)
public data class PageLayout(val width: Int, val sheets: List<Sheet>)
