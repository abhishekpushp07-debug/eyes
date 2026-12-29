package studio.apps.evidence.pin

/**
 * One evidence board for a fixed card size and a snapshot of visible documents.
 * Replace the board on document, visibility, theme or size changes. Only shown pages belong here.
 */
public class PaperPin<Image : Any>(
    files: List<Document>,
    pins: List<Pin>,
    private val size: Size,
    private val render: (pages: List<Miniature>, size: Size) -> Image?,
) {
    public data class Size(val width: Int, val height: Int) {
        init {
            require(width > 0 && height > 0)
        }
    }

    public data class Document(val id: String, val name: String, val template: String, val pages: List<Page>)
    public data class Page(val number: Int, val lines: List<Line>)
    public data class Line(val number: Int, val text: String, val face: String)

    public sealed interface Source { public val file: String }
    public data class FileStart(override val file: String) : Source
    /** Page and document-wide line numbers are one-based. */
    public data class Target(override val file: String, val page: Int, val line: Int) : Source
    public enum class Origin { STORY, LINE, MARKED_WORDS }
    public data class Pin(val id: String, val sources: List<Source>, val origin: Origin = Origin.STORY)
    public data class Detail(val name: String, val target: Target)
    public data class Miniature(val file: String, val template: String, val page: Page)

    public sealed interface Card<out I> {
        public data class Pages<I>(val image: I, val stackSize: Int) : Card<I>
        public data class Quotation(val fileName: String, val line: Line) : Card<Nothing>
    }

    private data class Paper(
        val details: List<Detail>,
        val pages: List<Miniature>,
        val quote: Card.Quotation?,
    )

    private val papers = linkedMapOf<String, Paper>()
    private val cache = mutableMapOf<String, Card.Pages<Image>>()
    private val rendering = mutableSetOf<String>()

    init {
        val documents = mutableMapOf<String, Document>()
        val starts = mutableMapOf<String, Target>()
        for (file in files) {
            require(file.id.isNotBlank() && file.name.isNotBlank() && file.template.isNotBlank())
            val numbers = mutableSetOf<Int>()
            val lines = mutableSetOf<Int>()
            val pages = file.pages.map { page ->
                require(page.number > 0 && numbers.add(page.number))
                val fixed = buildList { addAll(page.lines) }
                require(fixed.all { it.number > 0 && it.face.isNotBlank() && lines.add(it.number) })
                // A decorative page can precede line one. A visible later line cannot replace it.
                if (fixed.any { it.number == 1 }) starts[file.id] = Target(file.id, page.number, 1)
                Page(page.number, fixed)
            }
            require(documents.put(file.id, file.copy(pages = pages)) == null) { "Duplicate file" }
        }

        val ids = mutableSetOf<String>()
        for (pin in pins) {
            require(pin.id.isNotBlank() && ids.add(pin.id)) { "Invalid or duplicate pin" }
            val sources = pin.sources.toList()
            if (pin.origin != Origin.STORY) require(sources.size == 1)
            if (sources.isEmpty()) continue
            require(sources.distinctBy { it.file }.size == sources.size) { "Repeated file on pin" }
            val details = mutableListOf<Detail>()
            var quote: Card.Quotation? = null
            val pages = buildList {
                for (source in sources) {
                    val target = when (source) {
                        is Target -> source
                        is FileStart -> {
                            require(pin.origin == Origin.STORY) { "A player pin needs an exact line" }
                            requireNotNull(starts[source.file]) { "Missing first line" }
                        }
                    }
                    val file = requireNotNull(documents[target.file]) { "Missing paper" }
                    val page = requireNotNull(file.pages.find { it.number == target.page }) { "Missing page" }
                    val line = requireNotNull(page.lines.find { it.number == target.line }) { "Line outside page" }
                    details.add(Detail(file.name, target))
                    if (pin.origin != Origin.STORY) quote = Card.Quotation(file.name, line)
                    add(Miniature(file.id, file.template, page))
                }
            }
            papers[pin.id] = Paper(buildList { addAll(details) }, pages, quote)
        }
    }

    /** Filter the picker's existing candidate order without adding any other known pin. */
    public fun papersOnly(candidates: List<String>): List<String> = candidates.filter { it in papers }

    public fun details(pin: String): List<Detail> = papers[pin]?.details.orEmpty()

    public fun open(pin: String, selection: Target, navigate: (Target) -> Unit): Boolean {
        val source = details(pin).find { it.target == selection } ?: return false
        navigate(source.target)
        return true
    }

    /** The serial board owner supplies a template renderer. A failed or reentrant render leaves no placeholder. */
    public fun card(pin: String): Card<Image>? {
        val paper = papers[pin] ?: return null
        paper.quote?.let { return it }
        cache[pin]?.let { return it }
        if (!rendering.add(pin)) return null
        try {
            val image = render(paper.pages, size) ?: return null
            return Card.Pages(image, paper.pages.size).also { cache[pin] = it }
        } finally {
            rendering.remove(pin)
        }
    }
}
