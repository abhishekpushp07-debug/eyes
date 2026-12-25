package studio.app.playtest

import studio.engine.director.DirectorMode
import studio.engine.query.recordedToolMisses
import studio.engine.session.SessionState

/** Numeric positions and elapsed time only. Dialogue, target labels and identifiers cannot enter a row. */
internal class PlaytestLog(
    private val clock: () -> Long,
    private val write: (String) -> Unit,
) {
    private var last: Sample? = null
    private var waiting = ZERO
    private var question = ZERO
    private var left: Long? = null

    @Synchronized
    fun observe(next: Sample) {
        if (left != null) return
        val now = clock()
        val old = last
        if (old == null || old.position.playback != next.position.playback) {
            end()
            emit("start", next)
            question = now
            waiting = now
        } else {
            if (old.wait != next.wait || old.position.row != next.position.row) {
                waitEnded(old, now)
                waiting = now
            }
            if (old.prompt != null) answer(old, next, now)
        }
        if (next.startsPrompt(old)) {
            question = now
            emit("prompt", next)
        }
        last = next
    }

    private fun Sample.startsPrompt(old: Sample?): Boolean {
        if (prompt == null) return false
        if (old?.prompt?.index != prompt.index || old.position.playback != position.playback) return true
        return prompt.index == SEND && commits > old.commits
    }

    private fun answer(
        previous: Sample,
        next: Sample,
        now: Long,
    ) {
        val before = checkNotNull(previous.prompt)
        val after = next.prompt?.takeIf { it.index == before.index }
        if (next.commits <= previous.commits) return
        when {
            after == null || before.index == SEND -> {
                emit("answer", previous, now - question)
            }

            after.hints > before.hints -> {
                repeat(after.hints - before.hints) { emit("hint", previous) }
            }

            after.misses > before.misses -> {
                repeat(after.misses - before.misses) { emit("miss", previous, now - question) }
                question = now
            }
        }
    }

    @Synchronized
    fun hurry() {
        if (left == null) last?.let { emit("hurry", it) }
    }

    @Synchronized
    fun rejectedProof() {
        if (left == null) last?.let { emit("proof_miss", it) }
    }

    @Synchronized
    fun leave() {
        val old = last ?: return
        if (left != null) return
        val now = clock()
        waitEnded(old, now)
        emit("leave", old)
        left = now
    }

    @Synchronized
    fun resume() {
        val paused = left ?: return
        val now = clock()
        question += now - paused
        waiting = now
        left = null
        last?.let { emit("return", it, now - paused) }
    }

    @Synchronized
    fun end() {
        last?.let {
            if (left == null) waitEnded(it, clock())
            emit("end", it)
        }
        last = null
        left = null
    }

    private fun waitEnded(
        old: Sample,
        now: Long,
    ) {
        if (old.wait != null && now > waiting) emit(old.wait.name, old, now - waiting)
    }

    private fun emit(
        kind: String,
        sample: Sample,
        duration: Long = ZERO,
    ) {
        write("$kind,${sample.position.episode},${sample.position.row},${sample.prompt?.index ?: ""},$duration\n")
    }
}

internal enum class Delay { SILENCE, HOLD, TYPING, COMPOSING, REVEAL, FOCUS }

internal data class Prompt(
    val index: Int,
    val hints: Int = 0,
    val misses: Int = 0,
)

internal data class Position(
    val episode: Int,
    val playback: Long,
    val row: Int,
)

internal data class Sample(
    val position: Position,
    val commits: Int,
    val wait: Delay? = null,
    val prompt: Prompt? = null,
)

internal fun SessionState.sample(): Sample {
    val step = director
    val wait =
        when {
            step.mode == DirectorMode.WAITING_FOCUS -> Delay.FOCUS
            step.silence != null -> Delay.SILENCE
            step.typing.isNotEmpty() -> Delay.TYPING
            step.composing != null -> Delay.COMPOSING
            step.mode == DirectorMode.HOLDING -> Delay.HOLD
            step.mode == DirectorMode.REVEALING -> Delay.REVEAL
            else -> null
        }
    return Sample(Position(episode.episode, playback, step.revealed), committedInputs, wait, prompt())
}

private fun SessionState.prompt(): Prompt? {
    if (director.ready != null) return Prompt(SEND)
    if (decisionContext == null) return null
    val question = interaction ?: return null
    val misses = recordedToolMisses()[question.index] ?: NONE
    return Prompt(question.index, question.hints, question.options.count { it.tried } + misses)
}

private const val SEND = -1
private const val NONE = 0
private const val ZERO = 0L
