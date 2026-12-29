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
    class Panel(writer: Writer? = null) {
        // A hosted picker uses the board's journal and never allocates a second writer.
        val writer by lazy(LazyThreadSafetyMode.NONE) { writer ?: Writer() }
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

    /** One UI-thread guard shared by every stack of the board, independent of the view lifetime. */
    class Writer {
        class Attachment internal constructor(val choice: Choice)

        private var checking = false
        private var ticket: Any? = null
        private var applied: Boolean? = null
        var revision: Any? = Any()
            private set

        val pendingAttachment get() = if (revision == null) ticket as? Attachment else null

        /** Reserve with the board's fresh removal ticket or a new attachment before dispatch. */
        fun reserve(child: Any): Boolean {
            if (revision == null || child === ticket) return false
            ticket = child
            applied = null
            revision = null
            return true
        }

        internal fun begin(expected: Any, shown: Choice, valid: () -> Boolean): Attachment? {
            if (checking || revision !== expected) return null
            checking = true
            return try {
                if (!valid() || revision !== expected) return null
                Attachment(shown).takeIf(::reserve)
            } finally {
                checking = false
            }
        }

        /** Only the child reports a terminal outcome. An unknown write stays locked. */
        fun record(child: Any, committed: Boolean): Boolean {
            if (ticket !== child || applied != null) return false
            applied = committed
            return true
        }

        /** The board has applied the receipt. Never remember a premature acknowledgement. */
        fun acknowledge(child: Any): Boolean {
            if (ticket !== child || applied == null || revision != null) return false
            revision = Any()
            return true
        }
    }

    // An event can arrive on the old receiver with its own valid-looking handles.
    private val occurrence = panel.enter()
    private val current get() = panel.occurrence === occurrence
    private var picker: Options? = null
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

    /** The owner supplies the live request. Checking a choice never reserves or dispatches it. */
    inner class Options(
        acceptsPins: Boolean,
        val acceptsFiles: Boolean,
        private val live: () -> Boolean,
    ) {
        init {
            picker = this
        }

        private val active get() = current && picker === this && live()
        val whole = if (active && acceptsPins) Whole(id) else null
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

        fun confirm(shown: Choice, available: () -> Boolean) = offered(shown) && available() && offered(shown)
    }

    /** Standalone picker. The hosted picker passes Options directly to the board's reservation. */
    inner class Picker(
        acceptsPins: Boolean,
        val acceptsFiles: Boolean,
        private val eligible: (Choice) -> Boolean = { true },
    ) {
        private val writer = panel.writer
        private val revision = writer.revision
        private val options = Options(acceptsPins, acceptsFiles) { revision != null && writer.revision === revision }
        val whole = options.whole
        val files get() = options.files
        var expanded by options::expanded
        fun dismiss() = options.dismiss()

        /** Reserve before dispatch. A later receipt belongs to the writer, even after dismissal. */
        fun begin(shown: Choice, available: () -> Boolean = { true }): Writer.Attachment? {
            return writer.begin(revision ?: return null, shown) {
                options.confirm(shown) { eligible(shown) } && options.confirm(shown, available)
            }
        }

        /** For synchronous writers only. False must mean a definite refusal. */
        fun choose(shown: Choice, attach: (Choice) -> Boolean): Boolean {
            val child = begin(shown) ?: return false
            val committed = attach(child.choice)
            return writer.record(child, committed) && writer.acknowledge(child) && committed
        }
    }
}
