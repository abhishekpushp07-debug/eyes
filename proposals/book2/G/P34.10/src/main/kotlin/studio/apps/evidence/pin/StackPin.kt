package studio.apps.evidence.pin

import studio.apps.evidence.pin.PaperPin.Card
import studio.apps.evidence.pin.PaperPin.Detail
import studio.apps.evidence.pin.PaperPin.Origin
import studio.apps.evidence.pin.PaperPin.Pin
import studio.apps.evidence.pin.PaperPin.Target

/** One revealed multi-paper pin. The board caches the fan and its source images together. */
internal class StackPin<I : Any>(
    private val board: PaperPin<Art<I>>,
    private val id: String,
    val caption: String,
    private val panel: Panel = Panel(),
) {
    /** Keep one per displayed stack slot, even across equal restorations of the same board. */
    class Panel {
        var occurrence: Any? = null
            private set

        fun clear() { occurrence = null }
        internal fun enter(): Any = Any().also { occurrence = it }
    }

    class Art<I : Any>(val fan: I, miniatures: Map<String, I>) {
        val miniatures = buildMap { putAll(miniatures) }
    }

    sealed interface Choice
    data class Whole(val pin: String) : Choice
    data class File(val file: String) : Choice

    // An event can arrive on the old receiver with its own valid-looking handles.
    private val occurrence = panel.enter()
    private val current get() = panel.occurrence === occurrence
    private var picker: Picker? = null
    private val papers = board.details(id).map { it.copy() }
    init {
        require(papers.size >= 2)
    }

    val exhibits = buildList { for (paper in papers) add(File(paper.target.file)) }

    fun card(): Card.Pages<Art<I>>? {
        if (!current) return null
        val card = board.card(id) as? Card.Pages ?: return null
        return card.takeIf { current && it.image.miniatures.keys == exhibits.map { file -> file.file }.toSet() }
    }

    fun details(): List<Pair<Detail, I>>? {
        val images = card()?.image?.miniatures ?: return null
        return buildList { for (paper in papers) add(paper to images.getValue(paper.target.file)) }
    }

    fun open(paper: Detail, navigate: (Target) -> Unit): Boolean =
        current && papers.any { it === paper } && board.open(id, paper.target, navigate)

    /** The original writer allocates a fresh id and owns the receipt. */
    fun pin(paper: Detail, newId: String, create: (Pin) -> Boolean): Boolean {
        if (!current || papers.none { it === paper } || newId.isBlank() || newId == id) return false
        return create(Pin(newId, listOf(paper.target), Origin.LINE))
    }

    /** Rebuild on each question or visibility change. Expansion never changes whole-pin eligibility. */
    inner class Picker(
        acceptsPins: Boolean,
        val acceptsFiles: Boolean,
        private val eligible: (Choice) -> Boolean = { true },
    ) {
        init {
            picker = this
        }

        private val active get() = current && picker === this
        private var choosing = false
        val whole = if (acceptsPins) Whole(id) else null
        var files: List<File> = emptyList()
            private set
        var expanded: Boolean
            get() = files.isNotEmpty()
            set(value) {
                if (!active || value == expanded || !acceptsFiles) return
                files = if (value) buildList { for (file in exhibits) add(file.copy()) } else emptyList()
            }

        fun dismiss() {
            if (active) picker = null
        }

        private fun offered(shown: Choice) = active && (shown === whole || files.any { it === shown })

        fun choose(shown: Choice, attach: (Choice) -> Boolean): Boolean {
            if (choosing || !offered(shown)) return false
            choosing = true
            return try {
                eligible(shown) && offered(shown) && attach(shown)
            } finally {
                choosing = false
            }
        }
    }
}
