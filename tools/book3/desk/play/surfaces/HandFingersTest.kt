package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The hand tool under real fingers: they only know what they see on the two notes. */
class HandFingersTest {
    @Test
    fun aTapBetweenTheLinesLiftsNothing() = play {
        val page = page(EARLIER)
        tap(Offset(page.left + 6f, page.top + 6f))
        assertTrue(says("Touch the same letter on both papers"))
    }

    @Test
    fun oneGOverTheOtherAndThreeSuchPairsProveIt() = play { notes ->
        tap(letter(EARLIER, "tail", 0))
        assertTrue(described("$TAIL, only from one paper"))
        // A t does not hold beside a g: it lies in its page again and the strip waits as before.
        tap(letter(LATER, "cross-stroke", 1))
        assertFalse(described(CROSS))
        tap(letter(LATER, "tail", 1))
        val pair = nodes().single { it.description.startsWith(TAIL) }.boundsInRoot.center
        assertFalse("The name stands only over a held pair", says(TAIL))
        fingers { down(pair) }
        advance(500)
        assertTrue(says(TAIL))
        assertTrue("It stays as long as the finger stays", run { advance(4000); says(TAIL) })
        fingers { up() }
        advance(500)
        assertFalse(says(TAIL))
        for (trait in listOf("cross-stroke", "dot")) for (note in listOf(LATER, EARLIER)) tap(letter(note, trait, 0))
        tap(nodes().single { it.label == "One hand" }.boundsInRoot.center)
        assertTrue(notes.answered)
        assertEquals(1, notes.tried)
    }

    @Test
    fun whatLiesUnderTheFingersStaysUnderThemWhenThePageGrows() = play {
        val at = letter(EARLIER, "tail", 2)
        fingers {
            down(0, at + Offset(-30f, 0f)); down(1, at + Offset(30f, 0f))
            repeat(STEPS) { updatePointerBy(0, Offset(-3f, 0f)); updatePointerBy(1, Offset(3f, 0f)); move() }
            up(0); up(1)
        }
        assertFalse("Two fingers lift nothing", described("Take off"))
        fingers { down(at); repeat(STEPS) { moveBy(Offset(1f, 0f)) }; up() }
        assertFalse("A finger that moves the page lifts nothing", described("Take off"))
        // The page slips a little before it follows the finger, so the letter is near, not exactly, where the finger ended.
        tap(at + Offset(12f, 0f))
        assertTrue(described("Take off $TAIL"))
    }

    @Test
    fun oneTapTakesAPairOff() = play {
        for (note in listOf(EARLIER, LATER)) tap(letter(note, "dot", 0))
        tap(nodes().single { "Take off" in it.description }.boundsInRoot.center)
        assertTrue(says("Touch the same letter on both papers"))
        tap(letter(LATER, "dot", 0))
        assertTrue("The letter lies in its page again and can be cut out once more", described("Take off"))
    }

    /** With motion on. The frames lie in build/desk/shots/films: look at them. */
    @Test
    fun theLetterFliesToItsPlaceAndAStrangerGoesHome() = play(still = false) {
        film("lift", letter(EARLIER, "tail", 2))
        film("back", letter(LATER, "cross-stroke", 1))
        assertFalse(described(CROSS))
        film("join", letter(LATER, "tail", 1))
        assertTrue(described("$TAIL. On the first"))
        val pair = nodes().single { it.description.startsWith(TAIL) }.boundsInRoot.center
        fingers { down(pair) }
        frames("over")
        fingers { up() }
        // A short touch still shows the pair for a moment.
        advance(1500)
        assertFalse(says(TAIL))
    }

    /** The other hand, for the eye: only its stem meets, and the loop stands out beside the hook. */
    @Test
    fun theOtherHandLiesBesideIt() = HandNotes("note-a", "note-b", "apart", "tail", "cross-stroke", "dot").use { notes ->
        val desk = notes.desk()
        val traits = desk.question.held.traits.map { it.name }
        spokenScreen({ CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            StudioTheme(dark = true, reduceMotion = true) { desk.paperTool() }
        } }) {
            for ((index, name) in traits.withIndex()) {
                repeat(2) { custom(nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }.first { name in it.label }.label) }
                advance(1000)
                fingers { down(nodes().first { it.description.startsWith(name) }.boundsInRoot.center) }
                advance(300)
                picture("other-$index")
                fingers { up() }
                advance(1500)
            }
        }
    }

    /** From 480 dp on the notes lie side by side. Only a picture, for the eye. */
    @Test
    fun aWideTableHasThemSideBySide() = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
        for (screen in listOf(ShotConfig(800, 360), ShotConfig(600, 960, dark = true))) {
            Shot.capture("paper-hand-wide", screen) { StudioTheme(dark = screen.dark, reduceMotion = true) { notes.desk().paperTool() } }
        }
    }

    private fun SpokenScreen.film(name: String, at: Offset) {
        fingers { click(at) }
        frames(name)
    }

    private fun SpokenScreen.frames(name: String) = repeat(6) {
        picture("$name-$it")
        advance(80)
    }

    private fun play(game: SpokenScreen.(HandNotes) -> Unit) = play(still = true, game)

    private fun play(still: Boolean, game: SpokenScreen.(HandNotes) -> Unit) =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            table = HandTable(notes.desk().question)
            val desk = notes.desk()
            spokenScreen({ CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                StudioTheme(dark = false, reduceMotion = still) { desk.paperTool() }
            } }) { game(notes) }
        }

    private lateinit var table: HandTable

    private fun SpokenScreen.page(note: String) = nodes().single { it.description == note }.boundsInRoot

    /** Where the eye finds the letter: the page is as wide as its window and lies in its middle. */
    private fun SpokenScreen.letter(note: String, trait: String, index: Int): Offset {
        val window = page(note)
        val box = table.spots(note == LATER).filter { it.trait == trait }[index].box
        val tall = window.width / RATIO
        val top = window.top + maxOf(0f, (window.height - tall) / 2)
        return Offset(
            window.left + ((box.x + box.width / 2) * window.width).toFloat(),
            top + ((box.y + box.height / 2) * tall).toFloat(),
        )
    }

    private fun SpokenScreen.tap(at: Offset) {
        fingers { click(at) }
        advance(700)
    }

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private fun SpokenScreen.described(text: String) = nodes().any { text in it.description }

    private companion object {
        const val STEPS = 20
        const val RATIO = 4f / 3f
        const val EARLIER = "Note from March"
        const val LATER = "Note from May"
        const val TAIL = "Tail of the g and the y"
        const val CROSS = "Cross-stroke of the t"
    }
}
