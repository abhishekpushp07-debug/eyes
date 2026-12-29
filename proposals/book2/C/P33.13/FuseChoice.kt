package studio.surfaces.card

/** One commit sheet. The selected director supplies the question deadline and foreground age. */
class FuseChoice(
    labels: List<String>,
    private val passLabel: String,
    private val position: Position,
    initial: Sample
) {
    enum class Position { SheetTop, SceneRowsTop }
    class Row internal constructor(val label: String)

    /** Age is unscaled active time since presentation. Both deadline values use the same units. */
    data class Sample(val ageMs: Long, val remaining: Long, val duration: Long, val untimed: Boolean = false) {
        init { require(ageMs >= 0 && duration > 0 && remaining in 0..duration) }
    }

    sealed interface Exit {
        data class Choose(val option: Int) : Exit
        data object Timeout : Exit
    }

    private val options = labels.toList()
    private var current = initial
    private var closed = false
    var rows: List<Row> = emptyList()
        private set

    init {
        require(options.isNotEmpty() && options.none { it.isBlank() } && passLabel.isNotBlank())
        require(initial.remaining > 0)
        bind()
    }

    /** Rebind after a host change. Previously captured rows cannot activate the new sheet. */
    fun bind() {
        if (closed) return
        rows = buildList {
            for (label in options) add(Row(label))
            if (current.untimed) add(Row(passLabel))
        }
    }

    fun draw(line: (Position, Float) -> Unit) {
        if (!closed && !current.untimed) line(position, (current.remaining.toDouble() / current.duration).toFloat())
    }

    /** Call on every selected sample and before dispatching a completed tap. Expiry wins a tie. */
    fun advance(sample: Sample): Exit? {
        if (closed || sample.ageMs < current.ageMs) return null
        val changed = sample.untimed != current.untimed
        current = sample
        if (sample.remaining == 0L) return finish(Exit.Timeout)
        if (changed) bind()
        return null
    }

    fun tap(row: Row, downAgeMs: Long, sample: Sample): Exit? {
        if (row !in rows || sample.ageMs < current.ageMs) return null
        advance(sample)?.let { return it }
        val index = rows.indexOf(row)
        if (index < 0 || downAgeMs !in 600L..sample.ageMs) return null
        return finish(if (index == options.size) Exit.Timeout else Exit.Choose(index))
    }

    private fun finish(exit: Exit): Exit {
        closed = true
        rows = emptyList()
        return exit
    }
}
