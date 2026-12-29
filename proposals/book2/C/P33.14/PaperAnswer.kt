package studio.surfaces.answer

/** Retain one question across foreground hosts. T is the original target, including Nothing. */
class PaperAnswer<T : Any> private constructor(
    val document: String,
    private val options: Set<T>,
    private val nothing: T,
    private val closeQuestion: String,
    private val documentOf: (T) -> String?,
    private val miss: (T) -> Unit,
    private val submit: (T) -> Unit
) {
    companion object {
        /** documentOf returns a key only for paper lines and rows. Other questions keep their usual surface. */
        fun <T : Any> open(
            options: Collection<T>, nothing: T, closeQuestion: String,
            documentOf: (T) -> String?, miss: (T) -> Unit, submit: (T) -> Unit
        ): PaperAnswer<T>? {
            val bound = options.toSet()
            val paper = bound.minus(nothing).map { documentOf(it) ?: return null }.distinct().singleOrNull()
            if (paper.isNullOrBlank() || (nothing in bound && closeQuestion.isBlank())) return null
            return PaperAnswer(paper, bound, nothing, closeQuestion, documentOf, miss, submit)
        }
    }

    class Bar<T> internal constructor(val target: T, val prompt: String?, val onConfirmed: () -> Unit)

    var open = true
        private set
    private var selected: T? = null
    private var asking = false
    private var active: Page? = null

    fun bind(): Page? = if (open) Page().also { active = it } else null

    inner class Page internal constructor() {
        var bar: Bar<T>? = currentBar()
            private set

        private fun currentBar(): Bar<T>? {
            val target = if (asking) nothing else selected ?: return null
            val prompt = if (asking) closeQuestion else null
            lateinit var candidate: Bar<T>
            candidate = Bar(target, prompt) {
                // A completion belongs to one presentation, even after selecting the same row again.
                if (active === this && bar === candidate) {
                    open = false
                    active = null
                    bar = null
                    submit(target)
                }
            }
            return candidate
        }

        fun tap(row: T) {
            if (active !== this || asking || row == nothing || documentOf(row) != document) return
            selected = row.takeIf { it in options }
            bar = currentBar()
            if (selected == null) miss(row)
        }

        /** Both close and back use this path. False leaves ordinary navigation to the host. */
        fun requestClose(): Boolean {
            if (active !== this || nothing !in options) return false
            if (!asking) {
                asking = true
                bar = currentBar()
            }
            return true
        }

        fun cancelClose() {
            if (active !== this || !asking) return
            asking = false
            bar = currentBar()
        }

        fun pause() {
            if (active === this) active = null
            bar = null
        }
    }
}
