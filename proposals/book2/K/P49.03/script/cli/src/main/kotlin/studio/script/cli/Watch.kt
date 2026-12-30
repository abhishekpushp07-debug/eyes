package studio.script.cli

/** One serialized owner. Only saved() and grantChanged() may interrupt callbacks. No disk, dispatch or publication. */
internal class WatchDraft(
    private val authority: () -> Grant?,
    private val debounceMs: Long = 150,
) {
    init { require(debounceMs > 0) }

    enum class Event { SAVE, QUIET, CLOSED }
    sealed interface Result
    data class Built(
        val packs: Map<String, ByteArray>, val rebuilt: List<String>,
        // Only frozen inputs may omit the recheck. Capture this result's plan, never the latest plan.
        val matchesPlan: (() -> Boolean)? = null,
    ) : Result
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

    class Generation private constructor(val number: Long, private val bytes: Map<String, ByteArray>) {
        val ids get() = bytes.keys.toList()
        fun pack(id: String) = bytes.getValue(id).copyOf()

        companion object {
            fun capture(number: Long, packs: Map<String, ByteArray>, current: () -> Boolean): Generation? {
                val entries = packs.entries
                if (!current()) return null
                val iterator = entries.iterator()
                if (!current()) return null
                val bytes = linkedMapOf<String, ByteArray>()
                // Iterator and entry accessors can each yield to a save or grant change.
                while (iterator.hasNext()) {
                    if (!current()) return null
                    val entry = iterator.next()
                    if (!current()) return null
                    val id = entry.key
                    if (!current()) return null
                    val pack = entry.value
                    if (!current()) return null
                    bytes[id] = pack.copyOf()
                }
                return if (current()) Generation(number, bytes) else null
            }
        }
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
    private var withdrawn = false
    private class Selection(val grant: Grant, val matchesPlan: (() -> Boolean)?)
    private var selected: Selection? = null
    private var pendingSave: Any? = null
    private var running = false

    private fun live(): Grant? {
        val before = highest
        val observed = authority()
        val delivered = highest
        // A read overtaken by a newer grant cannot authorize work or revoke the newer save.
        if (delivered !== before && delivered != null && (observed == null || observed.epoch < delivered.epoch)) {
            return null
        }
        return observe(observed)
    }

    // Record every delivered transition, including a loss while idle before the first prepare.
    fun grantChanged(observed: Grant?) {
        observe(observed)
    }

    private fun observe(observed: Grant?): Grant? {
        val prior = highest
        if (observed != null && (prior == null || observed.epoch > prior.epoch)) {
            highest = observed
            retired = false
            withdrawn = false
            selected = null
        } else if (observed == null || observed != prior) {
            retired = true
            if (observed == null) withdrawn = true
            selected = null
            // Withdrawal retires a queued save even when the next grant restores identical input.
            pendingSave = null
        }
        return observed.takeUnless { retired }
    }

    fun saved() {
        // A save during confirmed absence cannot belong to a future grant.
        if (withdrawn) return
        pendingSave = Any()
        selected = null
    }

    private fun ready(grant: Grant, attempt: Prepare? = null): Boolean {
        val choice = selected ?: return false
        if (choice.grant != grant || pending !== attempt) return false
        val matches = choice.matchesPlan ?: return true
        if (!matches()) {
            // Restoring the selector must not revive a rejected occurrence.
            if (selected === choice) selected = null
            return false
        }
        // The plan read can itself yield to a new save or grant.
        return selected === choice && pending === attempt
    }

    fun prepare(): Prepare? {
        val grant = live() ?: return null
        if (!ready(grant)) return null
        return Prepare(checkNotNull(lastGood).number, grant.epoch).also { pending = it }
    }

    fun isCurrent(attempt: Prepare): Boolean {
        val grant = live() ?: return false
        return lastGood?.number == attempt.generation && ready(grant, attempt)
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
                val waitingFor = pendingSave
                when (await(if (waitingFor != null) debounceMs else null)) {
                    Event.CLOSED -> return
                    Event.SAVE -> saved()
                    Event.QUIET -> {
                        // A save inside await supersedes even an already queued timeout.
                        if (pendingSave !== waitingFor) continue
                        checkNotNull(waitingFor)
                        val before = live()
                        // The authority callback can itself withdraw or replace this exact save.
                        if (pendingSave !== waitingFor) continue
                        pendingSave = null
                        if (before == null) continue
                        fun stillCurrent() = live() == before && pendingSave == null
                        val start = nanoTime()
                        // The clock can yield before the compiler's first read, including override selection.
                        if (!stillCurrent()) continue
                        val result = compileIncrementally()
                        // Do not traverse deferred packs or diagnostics after their grant has ended.
                        if (!stillCurrent()) continue
                        val next = if (result is Built) {
                            val number = Math.incrementExact(lastGood?.number ?: 0L)
                            Generation.capture(number, result.packs, ::stillCurrent) ?: continue
                        } else null
                        val lines = when (result) {
                            is Failed -> {
                                val errors = result.diagnostics.capture(::stillCurrent) ?: continue
                                errors.map { it.render() }
                            }
                            is Built -> {
                                val ids = result.rebuilt.capture(::stillCurrent) ?: continue
                                require(checkNotNull(next).ids.containsAll(ids))
                                val elapsed = (nanoTime() - start) / 1_000_000
                                listOf("Rebuilt ${ids.joinToString().ifEmpty { "nothing" }} in $elapsed ms")
                            }
                        }
                        if (!stillCurrent()) continue
                        if (result is Built) {
                            val matches = result.matchesPlan
                            if (matches != null && !matches()) continue
                            // Use delivered transitions. Another authority call could change the plan again.
                            if (retired || highest != before || pendingSave != null) continue
                            lastGood = checkNotNull(next)
                            selected = Selection(before, matches)
                        }
                        for ((index, line) in lines.withIndex()) {
                            // Printing a diagnostic can yield to another save or retire this grant.
                            if (index > 0 && !stillCurrent()) break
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

private fun <T> List<T>.capture(current: () -> Boolean): List<T>? {
    val count = size
    if (!current()) return null
    val copy = mutableListOf<T>()
    for (index in 0 until count) {
        val item = get(index)
        if (!current()) return null
        copy += item
    }
    return copy
}

private fun String.acceptsCaret(column: Int): Boolean =
    column in 1..length + 1 &&
        !(column in 2..length && this[column - 2].isHighSurrogate() && this[column - 1].isLowSurrogate())
