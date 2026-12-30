package studio.surfaces.paper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.coach.coached
import studio.surfaces.compare.asked

/** Every paper tool to its right answer without a drag and without eyes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperReaderTest {
    @Test
    fun aPieceIsLaidAgainstTheTearAndSaysWhereTheLightIs() =
        PaperPlay.of(PaperSample.torn) {
            assertFalse(says("Lay it against the tear"))
            press("Half from the bin")
            assertFalse(says("Use this piece"))
            pick("Lay it against the tear")
            assertFalse(state(), "The edges meet" in state())
            pick("Use this piece")
            assertEquals(listOf(Target.File(AssetId("far"))), sent)

            press("Half from the coat")
            pick("Lay it against the tear")
            assertTrue(state(), "The edges meet" in state())
            pick("Use this piece")
            assertEquals(Target.File(AssetId("near")), sent.last())
        }

    @Test
    fun aLetterIsFoldedAndPushedIntoBothEnvelopes() =
        PaperPlay.of(PaperSample.folded) {
            actions().forEach { check(it.action()) }
            press("Small envelope")
            pick("Slide it in")
            assertTrue(says("Too wide by 50 mm"))
            press("Long envelope")
            pick("Slide it in")
            assertTrue(says("It goes in"))
            pick("Use this envelope")
            assertEquals(listOf(Target.File(AssetId("long"))), sent)
        }

    @Test
    fun aWordIsLaidOverABar() =
        PaperPlay.of(PaperSample.covered) {
            press("Covered, letters: 6")
            pick("Norton")
            pick("Use this bar")
            val bar = Target.Hotspot(AssetId("receipt"), "bar-1")
            assertEquals(listOf(Target.Against(ClaimId("norton"), bar)), sent)
        }

    @Test
    fun habitsAreKeptAndTheMachineIsNamed() =
        PaperPlay.of(PaperSample.machines) {
            keep("Line gap")
            keep("After a full stop")
            pick("One machine")
            val places = setOf("leading", "after-stop").map { Target.Hotspot(AssetId("second"), it) }
            assertEquals(listOf(Target.Against(ClaimId("same"), SetOf(places.toSet()))), sent)
        }

    @Test
    fun charactersOfTwoNotesAreCutOutAndSaidToBeOneHand() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            PaperPlay.of(notes.desk().question) {
                val cut = { trait: String -> check(actions().first { trait in it.label }.action()) }
                assertTrue(says("Touch the same letter on both papers"))
                for (trait in listOf("Tail of the g", "Cross-stroke", "Dot of the i")) {
                    cut(trait)
                    cut(trait)
                }
                pick("One hand")
                val places = setOf("tail", "cross-stroke", "dot").map { Target.Hotspot(AssetId("note-c"), it) }
                assertEquals(listOf(Target.Against(ClaimId("same"), SetOf(places.toSet()))), sent)
            }
        }

    @Test
    fun aLowLampNamesWhatWasPressedIntoThePage() =
        PaperPlay.of(PaperSample.pressed) {
            assertTrue(says("Draw a finger across the page"))
            assertFalse(says("3864"))
            press("Low lamp on the left")
            assertFalse(says("Draw a finger across the page"))
            press("Pressed into the paper: No 3864")
            pick("Use this place")
            assertEquals(listOf(Target.Hotspot(AssetId("pad"), "number")), sent)
        }

    @Test
    fun theLightBehindNamesWhatLiesInThePaper() =
        PaperPlay.of(PaperSample.lit) {
            assertTrue(says("Turn up the light"))
            assertFalse(says("Tuesday"))
            slide("Light behind the page", BRIGHT)
            assertFalse(says("Turn up the light"))
            press("Rubbed out: Take it back on Tuesday")
            pick("Use this place")
            assertEquals(listOf(Target.Hotspot(AssetId("slip"), "line")), sent)
        }

    /**
     * The tool as the app installs it, with its coach, and the engine that weighs what it is told. The finger that pulls a divider
     * belongs to two pictures. Over a sheet it would show a hand that does nothing.
     */
    @Test
    fun allSixFormsAreAnsweredInARowAndTheCoachStaysSilent() {
        val divider = Lexicons.defaults.text(LexKeys.GUIDE_DIVIDER)
        assertTrue("Two pictures", divider in asked("overlay") { owner, card -> card.coached(owner) })
        assertEquals(paperForms, PaperRound.roads.map { it.first }.toSet())
        PaperRound().use { round ->
            for ((form, road) in PaperRound.roads) {
                val question = round.prompt?.index
                round.read {
                    assertFalse(form, says(divider))
                    road()
                }
                assertNotEquals("$form is answered", question, round.prompt?.index)
            }
            assertNull(round.prompt)
            assertEquals(emptyList<String>(), round.coached)
        }
    }

    @Test
    fun aVerdictThatNothingProvesLeavesTheMarksOnTheTable() =
        PaperRound().use { round ->
            round.read {
                PaperRound.marks(this)
                val laid = actions().map { it.label }
                pick("Two hands")
                assertEquals(listOf("missed"), round.heard)
                assertEquals(laid, actions().map { it.label })
                pick("One hand")
                assertEquals(listOf("missed", "sent"), round.heard)
            }
        }

    /** His finger is on the word, and in that moment the story shows something new. Decision 124: his yes still counts. */
    @Test
    fun whatHeSaysWhileTheStoryPublishesIsHeard() =
        PaperRound().use { round ->
            round.read {
                PaperRound.marks(this)
                val yes = ready("One hand")
                round.publish()
                yes()
                assertEquals(listOf("sent"), round.heard)
            }
        }

    /** The halves are wider than high. A page in the shape of a whole sheet has its first lines above their edge. */
    @Test
    fun aTornPageShowsItsWritingFromTheTopOn() =
        PaperRound().use { round ->
            for ((_, road) in PaperRound.roads.takeWhile { it.first != "fit" }) round.read(road)
            round.read { assertTrue(shows("To the depot, night desk.")) }
        }

    private companion object {
        const val BRIGHT = 100f
    }
}
