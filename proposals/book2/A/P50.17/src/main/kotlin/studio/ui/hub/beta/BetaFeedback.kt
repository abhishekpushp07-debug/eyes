package studio.ui.hub.beta

import java.io.IOException
import java.io.InterruptedIOException

/** One beta hub visit. The UI serializes edits, preview and confirmation. */
class BetaFeedback private constructor() {
    companion object {
        const val MAX_ITEMS = 4096
        fun entry(isBeta: Boolean): BetaFeedback? = if (isBeta) BetaFeedback() else null
    }

    val disclosure = "The file shows how you played and contains no personal details."
    val tickLabel = "Include my playtest log and current route as numbers"

    enum class Question(val prompt: String) {
        Start("Was it clear how to start?"),
        Read("Was the text easy to read?"),
        Controls("Did taps do what you expected?"),
        Pace("Did the pace feel right?"),
        Hints("Were hints easy to find?"),
        Waits("Did you enjoy the waits?"),
        Resume("Could you pick up where you left off?"),
        Sound("Was the sound clear?"),
        Trouble("Did anything stop you playing?"),
        Recommend("Would you recommend playing?")
    }

    enum class Answer { Yes, No, Skip }

    /** A fresh identity for each current profile, save revision and log snapshot. Never serialized. */
    class Revision
    data class Play(val revision: Revision, val log: List<Event>, val route: List<Int>)

    sealed interface Event {
        data class Arrival(val delayMs: Long) : Event
        data class Wait(val elapsedMs: Long, val endedEarly: Boolean) : Event
        data class Hint(val step: Int) : Event
        data class Timeout(val clock: Int) : Event
        data class Away(val place: Int, val elapsedMs: Long) : Event
        data class Coach(val instrument: Int) : Event
    }

    class Preview internal constructor(val text: String)
    class ShareFile internal constructor(val text: String) {
        val name = "feedback.txt"
    }

    private val answers = mutableMapOf<Question, Answer>()
    private var selected: Revision? = null
    private var pending: Preview? = null
    private var edit = Any()
    private var retired = false

    private fun invalidate() {
        edit = Any()
        pending = null
    }

    fun answer(question: Question, answer: Answer) {
        if (retired) return
        invalidate()
        answers[question] = answer
    }

    fun retire() {
        invalidate()
        retired = true
        answers.clear()
        selected = null
    }

    /** Pass null on untick or a change of the active save. */
    fun tick(revision: Revision?) {
        if (retired) return
        invalidate()
        selected = revision
    }

    val checked: Boolean get() = selected != null

    fun preview(readCurrent: () -> Play?): Preview? {
        invalidate()
        if (answers.size != Question.entries.size) return null
        val request = edit
        val text = StringBuilder()
        for (question in Question.entries) {
            text.appendLine("${question.prompt} ${answers.getValue(question)}")
        }
        val revision = selected
        if (revision != null) {
            val play = try {
                readCurrent()
            } catch (failure: Exception) {
                if (request === edit) tick(null)
                if (failure is InterruptedIOException || failure !is IOException && failure !is SecurityException) {
                    throw failure
                }
                return null
            }
            if (request !== edit) return null
            if (play?.revision !== revision || !text.appendPlay(play)) {
                tick(null)
                return null
            }
        }
        if (request !== edit) return null
        return Preview(text.toString()).also { pending = it }
    }

    /** The caller must show this exact preview and obtain a separate share action. */
    fun confirm(shown: Preview, current: Revision? = null): ShareFile? {
        if (shown !== pending) return null
        val valid = !checked || selected === current
        tick(null)
        return if (valid) ShareFile(shown.text) else null
    }
}

private fun StringBuilder.appendPlay(play: BetaFeedback.Play): Boolean {
    val count = play.route.size
    if (count !in 0..BetaFeedback.MAX_ITEMS) return false
    append(playtestRows(play.log) ?: return false)
    appendLine("route")
    for (index in 0 until count) {
        val number = play.route[index]
        if (number < 0) return false
        appendLine(number)
    }
    return true
}

fun playtestRows(log: List<BetaFeedback.Event>): String? {
    val count = log.size
    if (count !in 0..BetaFeedback.MAX_ITEMS) return null
    val text = StringBuilder("log\n")
    for (index in 0 until count) {
        val event = log[index]
        val row = when (event) {
            is BetaFeedback.Event.Arrival -> longArrayOf(1, event.delayMs)
            is BetaFeedback.Event.Wait -> longArrayOf(2, event.elapsedMs, if (event.endedEarly) 1 else 0)
            is BetaFeedback.Event.Hint -> longArrayOf(3, event.step.toLong())
            is BetaFeedback.Event.Timeout -> longArrayOf(4, event.clock.toLong())
            is BetaFeedback.Event.Away -> longArrayOf(5, event.place.toLong(), event.elapsedMs)
            is BetaFeedback.Event.Coach -> longArrayOf(6, event.instrument.toLong())
        }
        if (row.any { it < 0 }) return null
        text.appendLine(row.joinToString(" "))
    }
    return text.toString()
}
