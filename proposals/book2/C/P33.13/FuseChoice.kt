package studio.surfaces.card

/** One commit sheet. The selected director supplies the question deadline and foreground age. */
class FuseChoice(
    labels: List<String>,
    private val passLabel: String,
    private val position: Position,
    initial: Sample,
    private var reader: Boolean = false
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
    private var selected: Host? = null
    private var boundAt = initial.ageMs
    var rows: List<Row> = emptyList()
        private set

    init {
        require(options.isNotEmpty() && options.none { it.isBlank() } && passLabel.isNotBlank())
        require(initial.remaining > 0)
        bind()
    }

    /** Replace on return, owner change or a change of screen reader. */
    fun bind(reader: Boolean = this.reader) = Host(if (reader) 1_200L else 600L).also {
        if (!closed) {
            this.reader = reader
            selected = it
            refresh()
        }
    }

    /** Lifecycle writer only. A paused prompt stays detached until the writer binds it on return. */
    fun replace(): FuseChoice? {
        if (closed) return null
        val next = FuseChoice(options, passLabel, position, current, reader)
        if (selected == null) next.selected?.pause()
        retire()
        return next
    }

    private fun refresh() {
        boundAt = current.ageMs
        rows = buildList {
            for (label in options) add(Row(label))
            if (current.untimed) add(Row(passLabel))
        }
    }

    inner class Host internal constructor(internal val delayMs: Long) {
        private var pressed: Row? = null
        private var pointer = 0L
        private var downAge = 0L

        fun update(sample: Sample): Exit? = if (selected === this) advance(sample) else null

        fun down(id: Long, row: Row, sample: Sample): Exit? {
            if (selected !== this || row !in rows || sample.ageMs < current.ageMs) return null
            advance(sample)?.let { return it }
            if (row in rows && pressed == null && sample.ageMs >= delayMs) {
                pointer = id
                pressed = row
                downAge = sample.ageMs
            }
            return null
        }

        fun up(id: Long, row: Row, sample: Sample): Exit? {
            if (selected !== this || id != pointer || pressed == null) return null
            val target = pressed
            pressed = null
            return if (target === row) tap(row, downAge, sample) else update(sample)
        }

        fun cancel(id: Long) {
            if (pointer == id) pressed = null
        }

        fun pause() {
            if (selected === this) {
                selected = null
                rows = emptyList()
            }
        }

        internal fun clear() { pressed = null }
    }

    fun draw(line: (Position, Float) -> Unit) {
        if (selected != null && !current.untimed) line(position, (current.remaining.toDouble() / current.duration).toFloat())
    }

    /** Selected synchronous callers only. Use Host.update for scheduled frames. Expiry wins a tie. */
    fun advance(sample: Sample): Exit? {
        if (selected == null || sample.ageMs < current.ageMs) return null
        val changed = sample.untimed != current.untimed
        current = sample
        if (sample.remaining == 0L) return finish(Exit.Timeout)
        if (changed) {
            selected?.clear()
            refresh()
        }
        return null
    }

    /** Completed semantics or confirmation action. Physical events go through Host.down and Host.up. */
    fun tap(row: Row, downAgeMs: Long, sample: Sample): Exit? {
        val host = selected ?: return null
        if (row !in rows || sample.ageMs < current.ageMs) return null
        advance(sample)?.let { return it }
        val index = rows.indexOf(row)
        if (index < 0 || downAgeMs !in maxOf(boundAt, host.delayMs)..sample.ageMs) return null
        return finish(if (index == options.size) Exit.Timeout else Exit.Choose(index))
    }

    private fun retire() {
        closed = true
        selected = null
        rows = emptyList()
    }

    private fun finish(exit: Exit): Exit {
        retire()
        return exit
    }
}
