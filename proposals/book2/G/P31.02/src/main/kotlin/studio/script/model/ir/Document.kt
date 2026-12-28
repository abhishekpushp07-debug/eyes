package studio.script.model.ir

import kotlinx.serialization.Serializable

public typealias FileId = String

@Serializable
public data class Document(
    val id: FileId,
    val template: String,
    val pages: List<Page>,
    val meta: DocMeta,
    val stubPages: Int = 0,
) {
    init {
        require(id.isNotBlank() && template.isNotBlank())
        require(pages.isNotEmpty() && stubPages in 0..(Int.MAX_VALUE - pages.size))
    }

    public val totalPages: Int get() = pages.size + stubPages

    /** Layout wrapping and decorative rules never consume a source address. */
    public fun indexedLines(): List<DocumentLine> = buildList {
        pages.forEachIndexed { pageIndex, page ->
            page.blocks.forEachIndexed { blockIndex, block ->
                block.lines.forEachIndexed { offset, text ->
                    add(DocumentLine(size + 1, pageIndex + 1, blockIndex + 1, offset + 1, text))
                }
            }
        }
    }
}

public data class DocumentLine(val index: Int, val page: Int, val block: Int, val line: Int, val text: String)

@Serializable
public data class DocMeta(
    val created: String? = null,
    val modified: String? = null,
    val author: String? = null,
    val pageSize: String? = null,
    val margins: String? = null,
    val typeface: String? = null,
    val numbering: String? = null,
    val sender: String? = null,
    val received: String? = null,
)

@Serializable
public data class Page(val blocks: List<Block>) {
    init {
        blocks.forEachIndexed { index, block ->
            if (block is Annotation) {
                require(index > 0 && blocks[index - 1] !is Rule && blocks[index - 1] !is Annotation)
            }
            if (block !is Rule) require(block.lines.isNotEmpty())
        }
    }
}

@Serializable
public enum class Hand { TYPED, HAND_A, HAND_B }

@Serializable
public sealed interface Block {
    public val hand: Hand
    public val lines: List<String>
    public val ink: String?
}

@Serializable
public data class Heading(
    override val lines: List<String>,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block

@Serializable
public data class Para(
    override val lines: List<String>,
    val number: String? = null,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block

@Serializable
public data class Field(
    val label: String,
    val value: String,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block {
    override val lines: List<String> get() = listOf("$label\t$value")
}

@Serializable
public data class Row(
    val cells: List<String>,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block {
    init {
        require(cells.isNotEmpty())
    }

    override val lines: List<String> get() = listOf(cells.joinToString("\t"))
}

@Serializable
public data class Signature(
    override val lines: List<String>,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block

@Serializable
public data class Stamp(
    override val lines: List<String>,
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block

@Serializable
public data class Rule(
    override val hand: Hand = Hand.TYPED,
    override val ink: String? = null,
) : Block {
    override val lines: List<String> get() = emptyList()
}

@Serializable
public data class Annotation(
    override val lines: List<String>,
    override val hand: Hand = Hand.HAND_B,
    override val ink: String? = null,
) : Block
