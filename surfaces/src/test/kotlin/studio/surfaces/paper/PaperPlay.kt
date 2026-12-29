package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** One question about paper, played as somebody plays it who does not see the screen: by what it says and by single taps. */
internal class PaperPlay(
    private val screen: SpokenScreen,
    val sent: List<Target>,
) {
    fun says(text: String): Boolean = screen.nodes().any { text in it.label || text in it.description }

    /** The same for the eye: what lies outside its paper is cut off and nobody can read it. */
    fun shows(text: String): Boolean = screen.nodes().any { text in it.label && !it.boundsInRoot.isEmpty }

    /** Everything a reader could be told, one entry for each thing on the screen. */
    fun spoken(): List<String> = screen.nodes().map { "${it.label} ${it.description} ${it.state()}" }

    fun state(): String = screen.nodes().joinToString { it.state() }

    /** A word on a button, then the time a hand needs. */
    fun pick(label: String) {
        screen.pick(label)
        screen.advance(SETTLE)
    }

    /** Something that is described and not written. */
    fun press(description: String) {
        val here = screen.nodes().filter { description in it.description && it.click() != null }
        check(here.last().click()?.invoke() == true)
    }

    /** The tick box that belongs to a described row. */
    fun keep(row: String) {
        val nodes = screen.nodes()
        val at = nodes.indexOfFirst { row in it.description && it.click() != null }
        val box = nodes.drop(at).first { it.config.getOrNull(SemanticsProperties.ToggleableState) != null }
        check(box.click()?.invoke() == true)
    }

    /** What a reader does with a slider. */
    fun slide(
        name: String,
        to: Float,
    ) {
        val rail = screen.nodes().single { name in it.description && it.set() != null }
        check(rail.set()?.invoke(to) == true)
    }

    fun actions(): List<CustomAccessibilityAction> =
        screen.nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }

    private fun SemanticsNode.click() = config.getOrNull(SemanticsActions.OnClick)?.action

    private fun SemanticsNode.set() = config.getOrNull(SemanticsActions.SetProgress)?.action

    private fun SemanticsNode.state() = config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    companion object {
        private const val SETTLE = 400L

        fun of(
            question: Papers.Question,
            game: PaperPlay.() -> Unit,
        ) {
            val sent = mutableListOf<Target>()
            spokenScreen(
                {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        PaperSample.desk(question) { sent += it }.paperTool()
                    }
                },
            ) { PaperPlay(this, sent).game() }
        }
    }
}
