package studio.surfaces.answer

/** Retain one question across foreground hosts. T is the original target, including Nothing. */
class PaperAnswer<T : Any> private constructor(
    val document: String,
    private val publication: Publication?,
    private val options: Set<T>,
    private val nothing: T,
    private val closeQuestion: String,
    private val documentOf: (T) -> String?,
    private val miss: (T) -> Unit,
    private val submit: (T) -> Boolean
) {
    internal interface Publication { val current: Boolean }

    companion object {
        /** documentOf returns a key only for paper lines and rows. Other questions keep their usual surface. */
        fun <T : Any> open(
            options: Collection<T>, nothing: T, closeQuestion: String,
            documentOf: (T) -> String?, miss: (T) -> Unit, submit: (T) -> Boolean
        ): PaperAnswer<T>? = published(null, options, nothing, closeQuestion, documentOf, miss, submit)

        internal fun <T : Any> published(
            publication: Publication?, options: Collection<T>, nothing: T, closeQuestion: String,
            documentOf: (T) -> String?, miss: (T) -> Unit, submit: (T) -> Boolean
        ): PaperAnswer<T>? {
            val bound = options.toSet()
            val paper = bound.minus(nothing).map { documentOf(it) ?: return null }.distinct().singleOrNull()
            if (paper.isNullOrBlank() || (nothing in bound && closeQuestion.isBlank())) return null
            return PaperAnswer(paper, publication, bound, nothing, closeQuestion, documentOf, miss, submit)
        }
    }

    class Bar<T> internal constructor(val target: T, val prompt: String?, val onConfirmed: () -> Boolean)

    private var retired = false
    val open get() = !retired && publication?.current != false
    private var selected: T? = null
    private var asking = false
    private var submitting = false
    private var active: Page? = null

    fun bind(): Page? {
        if (!open || submitting) return null
        active?.pause()
        return Page().also { active = it }
    }

    /** Transfer only the selection and prompt. The new controller must supply its own writers. */
    fun replace(miss: (T) -> Unit, submit: (T) -> Boolean): PaperAnswer<T>? {
        if (!open || submitting) return null
        val next = PaperAnswer(document, publication, options, nothing, closeQuestion, documentOf, miss, submit)
        next.selected = selected
        next.asking = asking
        active?.pause()
        retired = true
        return next
    }

    inner class Page internal constructor() {
        var bar: Bar<T>? = currentBar()
            get() = if (open) field else null
            private set

        private var scan: Any? = null

        /** A new viewer of the same edition keeps the answer, never the gesture. */
        internal fun attachScan(source: Publication, viewer: Any) {
            if (!open || active !== this || submitting || source !== publication) return
            scan = viewer
            bar = currentBar()
        }

        internal fun acceptsScan(viewer: Any) = scan === viewer && acceptingDocument != null

        private fun currentBar(): Bar<T>? {
            val target = if (asking) nothing else selected ?: return null
            val prompt = if (asking) closeQuestion else null
            lateinit var candidate: Bar<T>
            candidate = Bar(target, prompt) {
                // A completion belongs to one presentation, even after selecting the same row again.
                if (active !== this || bar !== candidate || submitting) false else {
                    // A throw may follow a write. Only a definite refusal permits retry.
                    submitting = true
                    val accepted = submit(target)
                    submitting = false
                    if (accepted) {
                        retired = true
                        pause()
                    }
                    accepted
                }
            }
            return candidate
        }

        val acceptingDocument: String? get() = document.takeIf { open && active === this && !submitting && !asking }

        fun tap(row: T): Boolean {
            val expected = acceptingDocument ?: return false
            if (row == nothing || documentOf(row) != expected) return false
            selected = row.takeIf { it in options }
            bar = currentBar()
            if (selected == null) miss(row)
            return true
        }

        /** Both close and back use this path. False leaves ordinary navigation to the host. */
        fun requestClose(): Boolean {
            if (!open || active !== this || nothing !in options) return false
            if (!submitting && !asking) {
                asking = true
                bar = currentBar()
            }
            return true
        }

        fun cancelClose(prompt: Bar<T>) {
            if (active !== this || submitting || !asking || bar !== prompt) return
            asking = false
            bar = currentBar()
        }

        fun pause() {
            if (active === this) active = null
            scan = null
            bar = null
        }
    }
}
