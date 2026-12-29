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
    /** Retain this opening across screen replacements. Only a real retry gets a new instance. */
    class Question(val id: String) {
        var answered = false
            private set

        fun claim(): Boolean {
            if (answered) return false
            answered = true
            return true
        }
    }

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

    /** Serial owner of one finished take. Keep outside both restorable screens. */
    class Selection(
        occurrence: String,
        entries: List<Entry>,
        private val writtenLengthMs: Long,
        private val openQuestion: () -> Question?,
        private val submit: (Request) -> Unit,
    ) {
        data class Saved(val occurrence: String, val positionMs: Long, val selected: MessageTarget?)

        private val rows = buildList { addAll(entries) }
        private var latest = Saved(occurrence, 0, null)
        private var active: RecordingView? = null
        private var retired = false

        init {
            require(occurrence.isNotBlank())
        }

        private var changing = false

        /** A copy can confirm a checkpoint but cannot provide its rows or transport. */
        fun replace(copy: Saved? = null, clockMs: (() -> Long)? = null): RecordingView? =
            replacePlayback(copy) { Scrubber(writtenLengthMs, rows.filter { it.selectable }.map { it.offsetMs }, clockMs) }

        /** The trusted host supplies an unused, paused transport only after local validation. */
        fun replacePlayback(copy: Saved?, acquire: () -> Playback): RecordingView? {
            if (retired || changing || (copy != null && copy != latest)) return null
            changing = true
            try {
                active?.close()
                active = null
                if (retired) return null
                val player = acquire()
                try {
                    check(!player.playing)
                    val view = RecordingView(rows, writtenLengthMs, openQuestion, submit, player)
                    player.seek(latest.positionMs)
                    if (retired || view.closed) return null
                    check(!player.playing && player.positionMs == latest.positionMs)
                    latest.selected?.let { target -> view.selected = rows.single { it.target == target } }
                    active = view
                    return view
                } finally {
                    if (active == null) player.close()
                }
            } finally {
                changing = false
            }
        }

        fun save(view: RecordingView): Saved? {
            if (changing || view !== active || view.closed) return null
            changing = true
            try {
                // Sample the final interval. Close owns the pause, silence check and release.
                view.scrubber.frame()
                if (view !== active || view.closed) return null
                val position = view.scrubber.positionMs
                val target = view.selected?.takeIf { it.offsetMs == position }?.target
                active = null
                view.close()
                if (retired) return null
                latest = latest.copy(positionMs = position, selected = target)
                return latest
            } finally {
                changing = false
            }
        }

        fun withdraw() {
            retired = true
            active?.close()
            active = null
        }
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
    var selected: Entry? = null
        private set

    init {
        require(player == null || clockMs == null)
        require(scrubber.lengthMs == writtenLengthMs && scrubber.ticksMs == offsets)
        val thread = captions.firstOrNull()?.target?.thread
        val ids = mutableSetOf<String>()
        var previous = 0L
        for (entry in rows) {
            require(entry.offsetMs in previous..writtenLengthMs)
            entry.target?.let { require(it.thread == thread && ids.add(it.messageId)) }
            previous = entry.offsetMs
        }
        scrubber.attach(rows)
    }

    fun tap(index: Int) {
        if (closed) return
        val entry = rows.getOrNull(index) ?: return
        if (!entry.selectable) return
        selected = entry
        scrubber.seek(entry.offsetMs)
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
        val question = openQuestion()?.takeUnless { it.answered }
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
                Action.ANSWER -> if (question != null && openQuestion() === question && !closed && question.claim()) {
                    submit(Request.Answer(question.id, target))
                }
            }
        }
    }
}
