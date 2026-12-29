package studio.script.cli

/** One serialized owner. Only saved() and grantChanged() may interrupt callbacks. No disk, dispatch or publication. */
internal class WatchDraft(
    private val authority: () -> Grant?,
    private val debounceMs: Long = 150,
) {
    init { require(debounceMs > 0) }

    enum class Event { SAVE, QUIET, CLOSED }
    sealed interface Result
    data class Built(val packs: Map<String, ByteArray>, val rebuilt: List<String>) : Result
    data class Failed(val diagnostics: List<Diagnostic>) : Result {
        init { require(diagnostics.isNotEmpty()) }
    }

    /** Bind one compiler input to its writer path for this build, even after another save. */
    class CapturedSource(private val compilerFile: String, private val writerFile: String, text: String) {
        private val lines = text.lines()

        fun diagnostic(file: String, line: Int, column: Int?, problem: String, advice: String): Diagnostic? {
            if (file != compilerFile || line !in 1..lines.size) return null
            val source = lines[line - 1]
            val caret = column ?: (source.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: 0) + 1
            if (!source.acceptsCaret(caret)) return null
            return Diagnostic(writerFile, line, caret, source, problem, advice)
        }
    }

    data class Diagnostic(
        val file: String, val line: Int, val column: Int,
        val sourceLine: String, val problem: String, val advice: String,
    ) {
        init {
            require(line > 0 && sourceLine.acceptsCaret(column))
            require(advice.isNotBlank())
        }

        fun render(): String {
            // Editor columns count UTF-16 units. Nonspacing marks add no terminal padding.
            val indent = buildString {
                var index = 0
                while (index < column - 1) {
                    val point = sourceLine.codePointAt(index)
                    val units = Character.charCount(point)
                    index += units
                    when (Character.getType(point)) {
                        Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> continue
                        else -> if (point == '\t'.code) append('\t') else repeat(units) { append(' ') }
                    }
                }
            }
            return "$file:$line:$column: $problem\n$sourceLine\n$indent^\n$advice"
        }
    }

    class Generation(val number: Long, packs: Map<String, ByteArray>) {
        private val bytes = packs.mapValues { it.value.copyOf() }
        val ids get() = bytes.keys.toList()
        fun pack(id: String) = bytes.getValue(id).copyOf()
    }

    // An occurrence is an identity, independent of bytes and the generation number.
    class Prepare(val generation: Long, val epoch: Long)
    data class Grant(val epoch: Long, val voided: Prepare? = null)

    var lastGood: Generation? = null
        private set
    var pending: Prepare? = null
        private set
    private var highest: Grant? = null
    private var retired = false
    private var selected: Grant? = null
    private var dirty = false
    private var running = false

    // Only a strictly later independent epoch can recover from a lost or contradictory grant.
    private fun live(): Grant? = observe(authority())

    // Record every delivered transition, including a loss while idle before the first prepare.
    fun grantChanged(observed: Grant?) {
        observe(observed)
    }

    private fun observe(observed: Grant?): Grant? {
        val prior = highest
        if (observed != null && (prior == null || observed.epoch > prior.epoch)) {
            highest = observed
            retired = false
            selected = null
        } else if (observed == null || observed != prior) {
            retired = true
            selected = null
        }
        return observed.takeUnless { retired }
    }

    fun saved() {
        dirty = true
        selected = null
    }

    fun prepare(): Prepare? {
        val grant = live() ?: return null
        if (selected != grant || pending != null) return null
        return Prepare(checkNotNull(lastGood).number, grant.epoch).also { pending = it }
    }

    fun isCurrent(attempt: Prepare): Boolean {
        val grant = live() ?: return false
        return pending === attempt && selected == grant && lastGood?.number == attempt.generation
    }

    fun voidUndispatched(answer: Grant): Boolean {
        val attempt = pending ?: return false
        if (live() != answer || answer.voided !== attempt || answer.epoch <= attempt.epoch) return false
        pending = null
        return true
    }

    /** Null means block indefinitely. Each save restarts the quiet interval. */
    fun run(
        await: (Long?) -> Event,
        compileIncrementally: () -> Result,
        printLine: (String) -> Unit,
        nanoTime: () -> Long,
    ) {
        check(!running)
        running = true
        try {
            while (true) {
                when (await(if (dirty) debounceMs else null)) {
                    Event.CLOSED -> return
                    Event.SAVE -> saved()
                    Event.QUIET -> {
                        check(dirty)
                        dirty = false
                        val before = live() ?: continue
                        if (dirty) continue
                        val start = nanoTime()
                        val result = compileIncrementally()
                        val next = if (result is Built) {
                            Generation(Math.incrementExact(lastGood?.number ?: 0L), result.packs)
                        } else null
                        val lines = when (result) {
                            is Failed -> result.diagnostics.map { it.render() }
                            is Built -> {
                                val ids = result.rebuilt.toList()
                                require(checkNotNull(next).ids.containsAll(ids))
                                val elapsed = (nanoTime() - start) / 1_000_000
                                listOf("Rebuilt ${ids.joinToString().ifEmpty { "nothing" }} in $elapsed ms")
                            }
                        }
                        if (live() != before || dirty) continue
                        if (next != null) {
                            lastGood = next
                            selected = before
                        }
                        for ((index, line) in lines.withIndex()) {
                            // Printing a diagnostic can yield to another save or retire this grant.
                            if (index > 0 && (live() != before || dirty)) break
                            printLine(line)
                        }
                    }
                }
            }
        } finally {
            running = false
        }
    }
}

private fun String.acceptsCaret(column: Int): Boolean =
    column in 1..length + 1 &&
        !(column in 2..length && this[column - 2].isHighSurrogate() && this[column - 1].isLowSurrogate())
