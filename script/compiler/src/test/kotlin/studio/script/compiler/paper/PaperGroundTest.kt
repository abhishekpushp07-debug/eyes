package studio.script.compiler.paper

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperTable
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperGroundTest {
    private val here = SourceRef("episode.toml", 7)
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val teeth = List(9) { 0.0 }
    private val sheets =
        mapOf(
            "first" to hand("tail" to "loop", "bar" to "high", "slant" to "right", "dot" to "ring", "gap" to "wide"),
            "second" to hand("tail" to "loop", "bar" to "high", "slant" to "left", "dot" to "ring", "gap" to "wide"),
            "other" to PaperSheet(machine = TypeHabits(sinks = "a")),
            "loose" to PaperSheet(machine = TypeHabits(margin = 14, leading = 150)),
            "worn" to PaperSheet(machine = TypeHabits(margin = 14, sinks = "e")),
            "copy" to PaperSheet(machine = TypeHabits(margin = 14, sinks = "e")),
            "dented" to
                PaperSheet(
                    relief =
                        PaperRelief(
                            AssetId("map"),
                            PaperLight.entries.associateWith { AssetId("lit") },
                            listOf(PaperDent("sum", "Forty", box)),
                        ),
                ),
            "inked" to
                PaperSheet(
                    layers = PaperLayers(listOf(PaperLayer("ink", PaperLayer.Kind.BACK, AssetId("in"), "Paid", box))),
                ),
            "upper" to PaperSheet(torn = TornEdge(TornEdge.Side.BOTTOM, teeth)),
            "lower" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth)),
            "aside" to PaperSheet(torn = TornEdge(TornEdge.Side.LEFT, teeth)),
            "letter" to PaperSheet(folds = PaperFolds(listOf(0.5))),
            "cover" to PaperSheet(envelope = true),
            "black" to PaperSheet(),
        ).mapKeys { AssetId(it.key) }

    @Test
    fun theSheetsSayWhichPlacesProveIt() {
        assertEquals(proof("same", 3, "second", "tail", "bar", "dot", "gap"), answer("same", "first", "second", 3))
        assertEquals(proof("apart", 2, "worn", "margin", "sinks"), answer("apart", "other", "worn", 2))
        assertEquals(null, fault("hand", "first", "second", answer("same", "first", "second", 3)))
        assertEquals(null, fault("machine", "other", "worn", answer("apart", "other", "worn", 2)))
        assertEquals(
            null,
            fault("machine", "loose", "other", answer("apart", "loose", "other", 2)),
            "Two ordinary habits",
        )
    }

    @Test
    fun whatCannotBeProvedIsRefused() {
        assertNoGround("hand", answer("same", "first", "second", 5), "4 such places")
        assertNoGround("hand", answer("same", "first", "second", 1), "Fewer than 2")
        assertNoGround("hand", answer("same", "first", "second", 0), "4 such places")
        assertNoGround("hand", answer("apart", "first", "second", 2), "slant")
        assertNoGround("hand", answer("same", "second", "first", 3), "other papers")
        assertNoGround("hand", Target.File(AssetId("second")), "same(..)")
        assertNoGround("hand", answer("same", "first", "second", 3).copy(claim = ClaimId("alike")), "same(..)")
        val lost = assertNotNull(fault("hand", "first", "lost", answer("same", "first", "second", 3)))
        assertTrue("two papers" in lost.message)
        val itself = assertNotNull(fault("hand", "first", "first", answer("same", "first", "first", 3)))
        assertTrue("two papers" in itself.message, "Every sheet agrees with itself")
    }

    /** Two offices with the usual line spacing are not one office. */
    @Test
    fun ordinaryHabitsAloneProveNoMachine() {
        fun one(owed: Int) = fault("machine", "worn", "copy", answer("same", "worn", "copy", owed))
        val refused = assertNotNull(one(2))
        assertEquals(ProblemCode.STORY_PAPER_NO_GROUND to here, refused.code to refused.ref)
        assertTrue("after-stop" in refused.message, refused.message)
        assertEquals(null, one(3))
    }

    /** Where a letter is missing, nobody can see that this machine prints it well. */
    @Test
    fun aLetterThatGivesAMachineAwayStandsOnBothPages() {
        val answer = answer("apart", "other", "worn", 2)
        for ((pages, letter) in listOf(listOf("a e", "a") to "[e]", listOf("e", "a e") to "[a]")) {
            val refused = assertNotNull(fault("machine", "other", "worn", answer, pages))
            assertEquals(ProblemCode.STORY_PAPER_NO_GROUND, refused.code)
            assertTrue(letter in refused.message, refused.message)
        }
    }

    /** A wrong piece opens no table. With a hand every paper that is named has to be there. */
    @Test
    fun aQuestionNeedsItsPapersAndOneRightPiece() {
        fun option(
            file: String,
            result: ChoiceResult,
        ) = OptionDef(file, result = result, targets = listOf(Target.File(AssetId(file))))
        val options = listOf(option("aside", ChoiceResult.WRONG), option("lower", ChoiceResult.RIGHT))
        val desk = PaperQuestions(sheets.mapValues { (file, sheet) -> PaperRecord(file, sheet, "", here) })

        fun needs(
            form: String,
            later: String?,
        ) = desk.needs(question(form, "upper", later), options).map { some -> some.map { it.id.value } }
        assertEquals(listOf(listOf("upper"), listOf("lower")), needs("fit", null))
        assertEquals(listOf(listOf("upper"), listOf("aside")), needs("hand", "aside"))
        assertEquals(emptyList(), needs("overlay", "aside"))
    }

    @Test
    fun anAnswerLiesOnTheTableOfItsQuestion() {
        val word = Target.Against(ClaimId("one"), place("black", "bar-1"))
        val good =
            listOf(
                Triple("light", "dented", place("dented", "sum")),
                Triple("layers", "inked", place("inked", "ink")),
                Triple("fit", "upper", Target.File(AssetId("lower"))),
                Triple("fit", "letter", Target.File(AssetId("cover"))),
                Triple("bars", "black", place("black", "bar-2")),
                Triple("bars", "black", word),
            )
        for ((form, paper, answer) in good) {
            assertEquals(null, fault(form, paper, null, answer), "$form $answer")
        }
        val copies = listOf("a e", "a ██")
        assertEquals(null, fault("bars", "inked", "black", place("black", "bar-1"), copies), "On the second copy")
        assertEquals(PaperTable.FORMS, good.map { it.first }.toSet() + "hand" + "machine", "Each form has its answer")
        for ((form, paper, answer) in listOf(
            Triple("light", "dented", place("dented", "ink")),
            Triple("light", "inked", place("inked", "ink")),
            Triple("layers", "inked", place("dented", "sum")),
            Triple("fit", "upper", Target.File(AssetId("aside"))),
            Triple("fit", "letter", Target.File(AssetId("lower"))),
            Triple("bars", "black", place("black", "bar-3")),
            Triple("bars", "black", word.copy(claim = ClaimId("two"))),
        )) {
            assertEquals(ProblemCode.BIND_PAPER_UNKNOWN, fault(form, paper, null, answer)?.code, "$form $answer")
        }
        assertEquals(null, fault("overlay", "first", null, place("first", "tail")), "Not about papers")
    }

    private fun assertNoGround(
        form: String,
        answer: Target,
        word: String,
    ) {
        val problem = assertNotNull(fault(form, "first", "second", answer), "$answer")
        assertEquals(ProblemCode.STORY_PAPER_NO_GROUND to here, problem.code to problem.ref)
        assertTrue(word in problem.message, problem.message)
    }

    private fun fault(
        form: String,
        earlier: String,
        later: String?,
        answer: Target,
        pages: List<String> = listOf("a e ██ ███", "a e"),
    ) = PaperQuestions(
        sheets.mapValues { (file, sheet) ->
            PaperRecord(file, sheet, if (file.value == later) pages.last() else pages.first(), here)
        },
    ).fault(
        question(form, earlier, later),
        answer,
    )

    private fun answer(
        claim: String,
        earlier: String,
        later: String,
        owed: Int,
    ): Target.Against {
        val ground =
            PaperGround.of(ClaimId(claim), sheets.getValue(AssetId(earlier)), sheets.getValue(AssetId(later)))
        return ground.answer(ClaimId(claim), AssetId(later), owed)
    }

    private fun proof(
        claim: String,
        enough: Int,
        paper: String,
        vararg places: String,
    ) = Target.Against(ClaimId(claim), SetOf(places.map { place(paper, it) }.toSet(), enough))

    private fun place(
        paper: String,
        id: String,
    ) = Target.Hotspot(AssetId(paper), id)

    private fun hand(vararg traits: Pair<String, String>) =
        PaperSheet(
            features =
                traits.map { (id, value) ->
                    PaperFeature(id, "The $id", "It looks $value", value, listOf(box))
                },
        )

    private fun question(
        form: String,
        earlier: String,
        later: String?,
    ) = BindingBlock(
        JsonObject(
            mapOf("form" to JsonPrimitive(form), "earlier" to JsonPrimitive(earlier)) +
                listOfNotNull(later).associate { "later" to JsonPrimitive(it) } +
                ("claim" to JsonArray(listOf(JsonObject(mapOf("id" to JsonPrimitive("one")))))),
        ),
        here,
    )
}
