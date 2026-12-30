package studio.surfaces.search

import androidx.compose.runtime.Stable
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.Fold
import studio.script.model.ir.Target
import studio.ui.phone.shell.ToolAnswer

/** The answer to a question that wants a word and not a message: what stands in the search field, handed in as it is. */
@Stable
internal class SearchWord(
    private val give: ToolAnswer,
    private val missed: (SessionState) -> Unit,
) {
    fun handsIn(
        question: Int,
        typed: String,
    ): (() -> Unit)? {
        val word = Fold.normalize(typed)
        if (word.isBlank()) return null
        return { give(Input.Submit(question, Target.Text(word)), missed) }
    }
}
