package studio.script.compiler.bind

import studio.script.model.ir.*
import studio.script.model.ir.Annotation

/** Typed branch after syntax parsing. Page order and sentence boundaries are supplied by the parser. */
internal object DocBindingV2 {
    data class Template(val fields: Boolean = false, val columns: Int = 0)

    sealed interface Result
    data class Bound(val document: Document) : Result
    data class Error(val code: String, val page: Int? = null, val block: Int? = null) : Result

    private val lineBreak = Regex("\\R")
    private val keys = setOf(
        "created", "modified", "author", "pageSize", "margins", "typeface", "numbering", "sender", "received",
    )

    fun unknownFact(meta: Map<String, String>): String? = meta.keys.firstOrNull { it !in keys }

    fun bind(
        id: String,
        template: String,
        templates: Map<String, Template>,
        pages: List<List<Block>>,
        meta: Map<String, String> = emptyMap(),
        stub: Int = 0,
    ): Result {
        if (id.isBlank()) return Error("BIND_DOC_ID")
        val layout = templates[template]?.takeIf { template.isNotBlank() } ?: return Error("BIND_DOC_TEMPLATE")
        if (pages.isEmpty() || stub !in 0..(Int.MAX_VALUE - pages.size)) return Error("BIND_DOC_PAGES")
        if (unknownFact(meta) != null) return Error("BIND_DOC_META_KEY")
        val facts = DocMeta(
            meta["created"], meta["modified"], meta["author"], meta["pageSize"], meta["margins"],
            meta["typeface"], meta["numbering"], meta["sender"], meta["received"],
        )
        val result = buildList {
            pages.forEachIndexed { p, input ->
                val blocks = buildList<Block> {
                    input.forEachIndexed { b, block ->
                        fun error(code: String) = Error(code, p + 1, b + 1)
                        if (block is Field && (!layout.fields || lineBreak.containsMatchIn(block.label) ||
                                lineBreak.containsMatchIn(block.value))
                        ) return error("BIND_DOC_FIELD")
                        if (block is Row && (layout.columns <= 0 || block.cells.size != layout.columns ||
                                block.cells.any(lineBreak::containsMatchIn))
                        ) return error("BIND_DOC_ROW_CELLS")
                        if (block is Annotation && (isEmpty() || last() is Rule || last() is Annotation)) {
                            return error("BIND_DOC_ANNOTATION")
                        }
                        if (block !is Rule && block !is Row && block !is Field &&
                            (block.lines.isEmpty() || block.lines.any { it.isBlank() || lineBreak.containsMatchIn(it) })
                        ) return error("BIND_DOC_WORDS")
                        add(freeze(block))
                    }
                }
                add(Page(blocks))
            }
        }
        return Bound(Document(id, template, result, facts, stub))
    }

    private fun List<String>.snapshot(): List<String> = buildList { addAll(this@snapshot) }

    private fun freeze(block: Block): Block = when (block) {
        is Heading -> block.copy(lines = block.lines.snapshot())
        is Para -> block.copy(lines = block.lines.snapshot())
        is Annotation -> block.copy(lines = block.lines.snapshot())
        is Signature -> block.copy(lines = block.lines.snapshot())
        is Stamp -> block.copy(lines = block.lines.snapshot())
        is Row -> block.copy(cells = block.cells.snapshot())
        is Field, is Rule -> block
    }
}
