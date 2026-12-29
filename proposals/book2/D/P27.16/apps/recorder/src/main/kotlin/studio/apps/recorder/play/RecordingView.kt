package studio.apps.recorder.play

import studio.engine.query.RecordingRow
import studio.kernel.ThreadId

/**
 * View state for one finished recording with a silent cursor by default.
 * The host pairs each caption with its actual message identity. RecordingRow alone
 * cannot identify a message, and multiple lines may have the same offset.
 */
internal class RecordingView(
    entries: List<Entry>,
    writtenLengthMs: Long,
    private val openQuestion: () -> Question?,
    private val submit: (Request) -> Unit,
    player: Playback? = null,
    clockMs: (() -> Long)? = null,
) {
    /** The host supplies a fresh instance for each opening, including same-ID retries. */
    class Question(val id: String)

    data class MessageTarget(val thread: ThreadId, val messageId: String) {
        init {
            require(messageId.isNotBlank())
        }
    }

    class Entry(val row: RecordingRow, val target: MessageTarget?) {
        init {
            require(row.isNotification == (target == null))
        }

        val text = if (row.isNotification) "a notification arrived" else row.text
        val offsetMs = row.offsetMs
        val selectable = target != null
    }

    sealed interface Request {
        data class Save(val target: MessageTarget) : Request
        data class Answer(val questionId: String, val target: MessageTarget) : Request
    }

    enum class Action(val label: String) {
        SAVE("Save as evidence"),
        ANSWER("Use as answer"),
    }

    val rows = buildList { addAll(entries) }
    private val captions = rows.filter { it.selectable }
    private val offsets = captions.map { it.offsetMs }
    val scrubber: Playback = player ?: Scrubber(writtenLengthMs, offsets, clockMs)
    val audioNote = if (scrubber.hasSound) null else "no audio kept"
    private var disposed = false
    private val closed get() = disposed || scrubber.isClosed
    val highlighted: Entry?
        get() = scrubber.activeTick?.let { captions[it] }

    init {
        require(player == null || clockMs == null)
        require(scrubber.lengthMs == writtenLengthMs && scrubber.ticksMs == offsets)
        var previous = 0L
        for (entry in rows) {
            require(entry.offsetMs in previous..writtenLengthMs)
            previous = entry.offsetMs
        }
        scrubber.attach(rows)
    }

    fun tap(index: Int) {
        if (closed) return
        val entry = rows.getOrNull(index) ?: return
        if (entry.selectable) scrubber.seek(entry.offsetMs)
    }

    private var menu: Menu? = null

    fun close() {
        if (disposed) return
        disposed = true
        menu = null
        scrubber.close()
    }

    fun longPress(index: Int): Menu? {
        if (closed) return null
        menu = null
        val target = rows.getOrNull(index)?.target ?: return null
        val question = openQuestion()
        if (closed || menu != null) return null
        menu = Menu(target, question)
        return menu
    }

    inner class Menu(
        private val target: MessageTarget,
        private val question: Question?,
    ) {
        val actions = buildList {
            add(Action.SAVE)
            if (question != null) add(Action.ANSWER)
        }

        fun choose(action: Action) {
            if (closed || menu !== this || action !in actions) return
            menu = null
            when (action) {
                Action.SAVE -> submit(Request.Save(target))
                Action.ANSWER -> if (question != null && openQuestion() === question && !closed) {
                    submit(Request.Answer(question.id, target))
                }
            }
        }
    }
}
