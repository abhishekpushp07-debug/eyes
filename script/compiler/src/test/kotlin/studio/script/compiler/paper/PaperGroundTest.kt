package studio.script.compiler.paper

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperSheet
import studio.script.model.story.TypeHabits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperGroundTest {
    private val sheets =
        mapOf(
            AssetId("first") to
                hand("tail" to "loop", "bar" to "high", "slant" to "right", "dot" to "ring", "gap" to "wide"),
            AssetId("second") to
                hand("tail" to "loop", "bar" to "high", "slant" to "left", "dot" to "ring", "gap" to "wide"),
            AssetId("other") to PaperSheet(machine = TypeHabits(sinks = "a")),
            AssetId("loose") to PaperSheet(machine = TypeHabits(margin = 14, leading = 150)),
            AssetId("worn") to PaperSheet(machine = TypeHabits(margin = 14, sinks = "e")),
            AssetId("copy") to PaperSheet(machine = TypeHabits(margin = 14, sinks = "e")),
        )

    @Test
    fun theSheetsSayWhichPlacesProveIt() {
        val hand = proof("same", 3, on("second", "tail", "bar", "dot", "gap"))
        assertEquals(hand, ground("first", "second", "same", "first, second, 3").getOrNull())
        assertEquals(hand, ground("first", "second", "same", "second,first,3").getOrNull(), "In any order")
        val machine = proof("apart", 2, on("worn", "margin", "sinks"))
        assertEquals(machine, ground("other", "worn", "apart", "other, worn, 2").getOrNull())
    }

    @Test
    fun whatCannotBeProvedIsRefused() {
        for ((argument, word) in listOf(
            "first, second, 5" to "tail",
            "first, second, 1" to "2",
            "first, second, -1" to "2",
        )) {
            assertRefused(ground("first", "second", "same", argument), ProblemCode.STORY_PAPER_NO_GROUND, word)
        }
        assertRefused(
            ground("first", "second", "apart", "first, second, 2"),
            ProblemCode.STORY_PAPER_NO_GROUND,
            "slant",
        )
    }

    /** Two offices with the usual margin are not one office. */
    @Test
    fun ordinaryHabitsAloneProveNoMachine() {
        val told = "after-stop"
        assertRefused(ground("worn", "copy", "same", "worn, copy, 2"), ProblemCode.STORY_PAPER_NO_GROUND, told)
        val apart = ground("loose", "other", "apart", "loose, other, 2").getOrNull()
        assertEquals(
            on("other", "margin", "leading"),
            (apart?.target as? SetOf)?.items,
            "An ordinary habit tells it from another machine",
        )
        val ground = ground("worn", "copy", "same", "worn, copy, 3").getOrNull()
        assertEquals(on("copy", "margin", "leading", "after-stop", "sinks"), (ground?.target as? SetOf)?.items)
    }

    @Test
    fun anAnswerSpeaksOfThePapersOfItsQuestion() {
        for (argument in listOf("first, copy, 3", "first, 3", "3", "", "first, second", "first, first, 3")) {
            val ground = ground("first", "second", "same", argument)
            assertRefused(ground, ProblemCode.BIND_PAPER_UNKNOWN, "same($argument)")
        }
        assertRefused(ground("first", "lost", "same", "first, lost, 2"), ProblemCode.BIND_PAPER_UNKNOWN, "lost")
        assertRefused(ground("first", "first", "same", "first, first, 2"), ProblemCode.BIND_PAPER_UNKNOWN, "first")
    }

    private fun assertRefused(
        ground: Outcome<Target.Against>,
        code: ProblemCode,
        word: String,
    ) {
        val problem = ground.problemsOrEmpty().single()
        assertEquals(code to 7, problem.code to problem.ref?.line)
        assertTrue(word in problem.message, problem.message)
    }

    private fun ground(
        earlier: String,
        later: String,
        head: String,
        argument: String,
    ): Outcome<Target.Against> {
        val question = JsonObject(mapOf("earlier" to JsonPrimitive(earlier), "later" to JsonPrimitive(later)))
        return BindingBlock(question, SourceRef("episode.toml", 7)).paperGround(head, argument, sheets)
    }

    private fun proof(
        claim: String,
        enough: Int,
        places: Set<Target>,
    ) = Target.Against(ClaimId(claim), SetOf(places, enough))

    private fun on(
        paper: String,
        vararg places: String,
    ) = places.map { Target.Hotspot(AssetId(paper), it) }.toSet()

    private fun hand(vararg traits: Pair<String, String>) =
        PaperSheet(
            features =
                traits.map { (id, value) ->
                    PaperFeature(id, "The $id", "It looks $value", value, listOf(PaperBox(0.1, 0.2, 0.3, 0.1)))
                },
        )
}
