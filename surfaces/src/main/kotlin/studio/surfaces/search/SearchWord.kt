package studio.surfaces.search

import androidx.compose.runtime.Stable
import studio.engine.query.fileAnswers
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Fold
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

/** The answer to a question that wants a word and not a message: what stands in the search field, handed in as it is. */
@Stable
internal class SearchWord(
    private val session: TitleSession,
    private val host: SurfaceHost<Target>,
    private val missed: (SessionState) -> Unit,
) {
    fun handsIn(
        frame: SessionState,
        typed: String,
    ): (() -> Unit)? {
        val question = frame.interaction ?: return null
        val word = Fold.normalize(typed)
        if (word.isBlank() || session.fileAnswers(frame)?.text != true) return null
        val answer = Input.Submit(question.index, Target.Text(word))
        return { session.routeAnswer(frame, answer, missed) { host.submit(it.target) } }
    }
}
