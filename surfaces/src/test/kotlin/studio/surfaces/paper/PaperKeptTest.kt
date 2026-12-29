package studio.surfaces.paper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** A phone is turned, a call comes in, the app is put away. What the player found so far still lies on the table. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperKeptTest {
    @Test
    fun theWordStaysOverItsBar() =
        opened(PaperSample.covered, "Use this bar", Target.Against(ClaimId("norton"), bar("receipt"))) {
            press("Covered, letters: 6")
            pick("Norton")
        }

    @Test
    fun theBarOfTheSecondCopyStaysTheOneOfTheSecondCopy() =
        opened(PaperSample.copies, "Use this bar", bar("second")) { press("Copy of May. Covered, letters: 6") }

    @Test
    fun theLampHangsWhereItHung() =
        opened(PaperSample.pressed, "Use this place", Target.Hotspot(AssetId("pad"), "number")) {
            press("Low lamp on the left")
            press("Pressed into the paper: No 3864")
        }

    /** What came through was read out when it came. It is still there, and nobody has to hear it twice. */
    @Test
    fun theLightBehindStaysAsStrongAsItWas() =
        opened(
            PaperSample.lit,
            "Use this place",
            Target.Hotspot(AssetId("slip"), "line"),
            heard = "wheel with six spokes. In",
        ) {
            slide("Light behind the page", BRIGHT)
            press("Rubbed out: Take it back on Tuesday")
        }

    @Test
    fun theHabitsOfAMachineStayKept() =
        opened(PaperSample.machines, "One machine", same("second", "leading", "after-stop")) {
            keep("Line gap")
            keep("After a full stop")
        }

    @Test
    fun theCutLettersStayWhereTheyWereLaid() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            opened(notes.desk().question, "One hand", same("note-c", "tail", "cross-stroke", "dot")) {
                for (trait in listOf("Tail of the g", "Cross-stroke", "Dot of the i")) {
                    repeat(BOTH) { check(actions().first { trait in it.label }.action()) }
                }
            }
        }

    /** He is ready to answer, the tool goes away and comes back, and he can still say the very same. */
    private fun opened(
        question: Papers.Question,
        answer: String,
        expected: Target,
        heard: String? = null,
        found: PaperPlay.() -> Unit,
    ) = PaperPlay.of(question) {
        found()
        val before = spoken().filter { it.isNotBlank() && (heard == null || heard !in it) }
        reopen()
        assertEquals(before, spoken().filter(String::isNotBlank))
        assertTrue(sent.isEmpty())
        pick(answer)
        assertEquals(listOf(expected), sent)
    }

    private fun bar(paper: String) = Target.Hotspot(AssetId(paper), "bar-1")

    private fun same(
        paper: String,
        vararg places: String,
    ) = Target.Against(ClaimId("same"), SetOf(places.map { Target.Hotspot(AssetId(paper), it) }.toSet()))

    private companion object {
        const val BRIGHT = 100f
        const val BOTH = 2
    }
}
