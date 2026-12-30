package studio.surfaces.paper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.TypeHabits

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MachineSurfaceTest {
    private val rows = PaperSample.machines.pages().let { (first, second) -> HabitRow.of(first, second) }

    @Test
    fun rowsComeFromTheDrawnHabitsInTheirOwnOrder() {
        val all = listOf("margin", "leading", "after-stop", "sinks", "worn", "numbers")
        assertEquals(all, rows.map(HabitRow::id))
        // Two pages without a spoiled letter have no such row, and nothing says that one is missing.
        val plain = PaperSample.machines(TypeHabits(), TypeHabits()).pages()
        assertEquals(
            all - listOf("sinks", "worn", "numbers"),
            HabitRow.of(plain.first(), plain.last()).map(HabitRow::id),
        )
    }

    @Test
    fun aRowSaysWhatEachPageDoesAndNeverWhetherTheyAgree() {
        val lex = Words.of("en")
        val pale = rows.single { it.id == TypeHabits.WORN }.says(lex)
        assertTrue(pale, "The letter t prints pale" in pale && "The letter t looks like the others" in pale)
        val verdict = Regex("same|match|differ|agree|right|wrong|both", RegexOption.IGNORE_CASE)
        PaperPlay.of(PaperSample.machines) {
            keep("Line gap")
            keep("Left margin")
            assertEquals(emptyList<String>(), spoken().filter(verdict::containsMatchIn))
        }
    }

    /** Whoever holds a proof knows how it is done, and the line is gone until nothing is held again. */
    @Test
    fun aBeginnerIsToldHowToStartUntilSomethingIsHeldAsProof() =
        PaperPlay.of(PaperSample.machines) {
            val start = "Touch a habit and look at both pages"
            assertTrue(says(start))
            keep("Left margin")
            assertFalse(says(start))
            keep("Left margin")
            assertTrue(says(start))
        }

    @Test
    fun tooLittleIsNoMissAndEnoughIsSentWithItsPlaces() =
        PaperPlay.of(PaperSample.machines) {
            keep("Left margin")
            pick("Two machines")
            assertTrue(says("Too little to be sure yet."))
            assertTrue(sent.isEmpty())
            keep("Counting paragraphs")
            assertFalse(says("Too little to be sure yet."))
            pick("Two machines")
            val places = setOf("margin", "numbers").map { Target.Hotspot(AssetId("second"), it) }
            assertEquals(listOf(Target.Against(ClaimId("apart"), SetOf(places.toSet()))), sent)
        }
}
