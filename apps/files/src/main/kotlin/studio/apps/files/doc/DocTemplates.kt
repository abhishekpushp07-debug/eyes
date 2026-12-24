package studio.apps.files.doc

internal enum class DocumentFace { SERIF, MONOSPACE }

internal enum class ParagraphNumbering { NONE, CLOSING_BRACKET, PERIOD }

internal data class PageMargins(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
) {
    val valid: Boolean
        get() = left in ZERO..MAX && right in ZERO..MAX && top in ZERO..MAX && bottom in ZERO..MAX

    private companion object {
        const val ZERO = 0f
        const val MAX = 0.45f
    }
}

internal data class DocTemplate(
    val face: DocumentFace,
    val margins: PageMargins,
    val numbering: ParagraphNumbering,
    val footerLine: Boolean,
    val header: String? = null,
)

internal data class TemplateAlias(
    val base: String,
    val margins: PageMargins? = null,
    val numbering: ParagraphNumbering? = null,
    val header: String? = null,
)

internal object DocTemplates {
    private const val NORMAL = 0.09f
    private const val WIDE = 0.17f

    private val plain =
        DocTemplate(
            DocumentFace.SERIF,
            PageMargins(NORMAL, NORMAL, NORMAL, NORMAL),
            ParagraphNumbering.NONE,
            footerLine = false,
        )
    private val typewriter =
        DocTemplate(
            DocumentFace.MONOSPACE,
            PageMargins(WIDE, NORMAL, NORMAL, NORMAL),
            ParagraphNumbering.CLOSING_BRACKET,
            footerLine = true,
        )

    fun resolve(
        id: String,
        aliases: Map<String, TemplateAlias> = emptyMap(),
    ): DocTemplate {
        val alias = aliases[id]
        val base = if ((alias?.base ?: id) == "typewriter") typewriter else plain
        return base.copy(
            margins = alias?.margins?.takeIf { it.valid } ?: base.margins,
            numbering = alias?.numbering ?: base.numbering,
            header = alias?.header,
        )
    }
}
