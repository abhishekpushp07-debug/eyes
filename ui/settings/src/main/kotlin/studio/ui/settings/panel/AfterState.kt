package studio.ui.settings.panel

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelRecord

/**
 * The episode he may be asked about now. Never while its ending is still in sight: that moment belongs to the story.
 * Only the newest one counts, because nobody remembers what was hard three evenings ago.
 */
public fun episodeToAskAbout(
    page: PanelFile,
    endingInSight: Boolean,
): PanelLine? =
    if (endingInSight) {
        null
    } else {
        page.records
            .filterIsInstance<PanelRecord.Finished>()
            .lastOrNull()
            ?.at
    }

/** Up to three questions, one after the other. Each is written down as soon as it is answered or passed by. */
@Stable
public class AfterState(
    /** What is still to be asked, in this order. */
    open: List<AfterQuestion>,
    private val answered: (AfterQuestion, AfterAnswer?) -> Unit,
    /** His own words, and whether they may leave this phone with his page. */
    private val say: (String, Boolean) -> Unit,
) {
    private val asked = open.size
    private var left by mutableStateOf(open)

    /** The question on the screen, or nothing when he is through. */
    public val question: AfterQuestion? get() = left.firstOrNull()

    /** For every question of this evening whether it is behind him. */
    internal val done: List<Boolean> get() = List(asked) { it < asked - left.size }
    internal val words = TextFieldState()
    internal var ticked by mutableStateOf(false)

    /** A second tap of the same finger falls on the next question and answers nothing. */
    internal fun choose(answer: AfterAnswer) {
        if (answer.to != question) return
        left = left - answer.to
        answered(answer.to, answer)
    }

    /** The last card. Leaving it empty is an answer as good as any other. */
    internal fun finish() {
        if (question != AfterQuestion.REMEMBER) return
        if (words.text.isBlank()) return skip()
        say(words.text.trim().toString(), ticked)
        choose(AfterAnswer.WROTE)
    }

    /** Back is no answer: what is open is asked another time, and what he has written stays on his phone. */
    public fun putOff() {
        if (words.text.isNotBlank()) finish()
    }

    /** One tap and he is out, however many questions were left. None of them comes back. */
    internal fun skip() {
        val passed = left
        left = emptyList()
        for (question in passed) answered(question, null)
    }
}
