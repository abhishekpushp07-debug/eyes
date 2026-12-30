package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
    private val door: PaperDoor = PaperDoor(),
) {
    /** The tool is closed and opened again, as when the phone is turned or the app was put away. */
    fun reopen() {
        door.close()
        check(screen.nodes().none { it.label.isNotBlank() }) { "The table is still there" }
        door.open = true
        screen.advance(SETTLE)
    }

    /** What is on the screen has to reach the phone's own reader too: a thing that lies under a button is drawn and never told. */
    fun says(text: String): Boolean {
        val there = screen.nodes().any { text in it.label || text in it.description }
        check(!there || screen.readAloud().any { text in it }) { "A reader is not told: $text" }
        return there
    }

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

    /** His finger is on the word already. What it does is done later, whatever has happened meanwhile. */
    fun ready(label: String): () -> Unit {
        val press = checkNotNull(screen.nodes().single { it.label == label }.click())
        return { check(press()) }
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

    /** Where a thing that says [words] is seen. */
    fun seen(words: String): Rect = bounds(words) { words in it.description || words in it.label }

    /** Of two that bear one name the one on the table: it says how it lies, the small one in the tray says nothing. */
    fun lying(words: String): Rect = bounds(words) { words in it.description && it.state().isNotEmpty() }

    private fun bounds(
        words: String,
        what: (SemanticsNode) -> Boolean,
    ): Rect =
        screen.nodes().lastOrNull { what(it) && !it.boundsInRoot.isEmpty }?.boundsInRoot
            ?: error("Nowhere to be seen: $words. Here is: ${spoken()}")

    /** A fingertip in the middle of the thing itself. A line that only speaks of it is not to be pressed. */
    fun tap(words: String) =
        touch(listOf(bounds(words) { it.click() != null && (words in it.description || words in it.label) }.center))

    /** A finger comes down on the first point and lifts at the last. */
    fun touch(way: List<Offset>) {
        screen.touch(way)
        screen.advance(SETTLE)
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
            val door = PaperDoor()
            spokenScreen(
                {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        door.Room { PaperSample.desk(question) { sent += it }.paperTool() }
                    }
                },
            ) { PaperPlay(this, sent, door).game() }
        }
    }
}

/** What stands behind it is there while it is [open], and of an earlier time it knows only what was saved. */
internal class PaperDoor {
    private var kept = SaveableStateRegistry(null) { true }
    var open by mutableStateOf(true)

    fun close() {
        kept = SaveableStateRegistry(kept.performSave()) { true }
        open = false
    }

    @Composable
    fun Room(content: @Composable () -> Unit) {
        if (open) CompositionLocalProvider(LocalSaveableStateRegistry provides kept, content)
    }
}
