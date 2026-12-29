package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Played by what it says, as somebody plays it who does not see the notes. HandFingersTest of the bench plays it with fingers. */
@Suppress("MagicNumber") // How often it was tried and how much is left to cut.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandSurfaceTest {
    @Test
    fun threeLettersThatAgreeProveOneHand() =
        play(disguise()) { notes ->
            for (trait in listOf(TAIL, CROSS, DOT)) both(trait)
            pick("One hand")
            assertTrue(notes.answered)
        }

    @Test
    fun twoPairsAreNoAnswerYetAndNoMiss() =
        play(disguise()) { notes ->
            both(TAIL)
            both(CROSS)
            pick("One hand")
            assertTrue(says("Too little to be sure yet."))
            assertEquals(0, notes.tried)
            assertFalse(notes.answered)
            both(DOT)
            assertFalse(says("Too little to be sure yet."))
        }

    @Test
    fun theDisguisedLetterAmongThreeIsAMissAndTheStripStaysAsItIs() =
        play(disguise()) { notes ->
            for (trait in listOf(TAIL, CROSS, LEAN)) both(trait)
            assertTrue(
                says("They lean to the right. On the second: They lean to the left."),
                "The words describe both cuts",
            )
            pick("One hand")
            assertEquals(1, notes.tried)
            assertFalse(notes.answered)
            take("Take off $LEAN")
            both(DOT)
            pick("One hand")
            assertTrue(notes.answered)
        }

    @Test
    fun theOtherHandIsToldByTheSameLetters() =
        play(HandNotes("note-c", "note-b", "apart", "tail", "cross-stroke", "dot", "lean")) { notes ->
            for (trait in listOf(LEAN, DOT, TAIL)) both(trait, LATER, DEPOT)
            pick("Two hands")
            assertTrue(notes.answered)
        }

    @Test
    fun onlyWhatHoldsOnTheStripCanBeLifted() =
        play(disguise()) {
            assertEquals(4, letters(EARLIER).size)
            lift(EARLIER, TAIL)
            assertEquals(3, letters(EARLIER).size)
            assertEquals(1, letters(LATER).size, "The strip waits for its partner")
            take("Take off $TAIL")
            assertEquals(4, letters(LATER).size)
        }

    @Test
    fun theNotesOnAPhone() {
        val two = listOf("tail", "cross-stroke")
        val small = ShotConfig.PhoneSmall
        val tall = ShotConfig.PhoneTall
        shot("opening", small, emptyList())
        shot("opening", tall.copy(dark = true), emptyList())
        shot("two", small.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT), two)
        shot("two", tall, two)
        shot("missed", small, two + "lean")
        shot("missed", tall.copy(dark = true), two + "lean")
    }

    private fun shot(
        name: String,
        screen: ShotConfig,
        traits: List<String>,
    ) = disguise().use { notes ->
        val desk = notes.desk()
        val table = HandTable(desk.question)
        for (trait in traits) {
            for (second in listOf(false, true)) {
                table.lift(table.spots(second).first { it.trait == trait }, second)
            }
        }
        Shot.capture("paper-hand-$name", screen) {
            StudioTheme(dark = screen.dark, reduceMotion = true) { inHinglish { desk.handSurface(table) } }
        }
    }

    @Composable
    private fun inHinglish(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn"), content)

    private fun disguise() = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot")

    private fun play(
        notes: HandNotes,
        game: SpokenScreen.(HandNotes) -> Unit,
    ) = notes.use {
        val desk = notes.desk()
        spokenScreen(
            { CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { desk.paperTool() } },
        ) { game(notes) }
    }

    private fun SpokenScreen.both(
        trait: String,
        earlier: String = EARLIER,
        later: String = LATER,
    ) {
        lift(earlier, trait)
        lift(later, trait)
    }

    private fun SpokenScreen.lift(
        note: String,
        trait: String,
    ) = check(letters(note).single { "Lift out: $trait," in it.label }.action())

    private fun SpokenScreen.letters(note: String) =
        nodes().single { it.description == note }.config[SemanticsActions.CustomActions]

    private fun SpokenScreen.take(description: String) {
        val button = nodes().single { it.description == description }
        check(
            button.config
                .getOrNull(SemanticsActions.OnClick)
                ?.action
                ?.invoke() == true,
        )
    }

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label || text in it.description }

    private companion object {
        const val EARLIER = "Note from March"
        const val LATER = "Note from May"
        const val DEPOT = "Note from the depot"
        const val TAIL = "Tail of the g and the y"
        const val CROSS = "Cross-stroke of the t"
        const val DOT = "Dot of the i"
        const val LEAN = "Lean of the tall letters"
    }
}
