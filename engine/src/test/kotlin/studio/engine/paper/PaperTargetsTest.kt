package studio.engine.paper

import kotlinx.serialization.json.JsonArray
import studio.engine.query.localToolOptions
import studio.engine.query.visiblePaperTarget
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperTargetsTest {
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val teeth = List(9) { it % 2 * 0.1 }
    private val stills = PaperLight.entries.associateWith { AssetId("lit") }
    private val relief = PaperRelief(AssetId("dents"), stills, listOf(PaperDent("sum", "Forty", box)))
    private val ink = PaperLayer("ink", PaperLayer.Kind.BACK, AssetId("inside"), "Paid", box)
    private val sheets =
        mapOf(
            "first" to hand("tail", "bar", "dot", "gap"),
            "second" to hand("tail", "bar", "dot", "slant"),
            "aside" to PaperSheet(torn = TornEdge(TornEdge.Side.LEFT, teeth)),
            "typed" to PaperSheet(machine = TypeHabits(sinks = "e")),
            "copied" to PaperSheet(machine = TypeHabits(sinks = "a")),
            "dented" to PaperSheet(relief = relief),
            "inked" to PaperSheet(layers = PaperLayers(listOf(ink))),
            "upper" to PaperSheet(torn = TornEdge(TornEdge.Side.BOTTOM, teeth)),
            "lower" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth)),
            "hidden" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth)),
        )
    private val pages = mapOf("sheet" to listOf("Paid to ███ and ██"), "copy" to listOf("Paid to ███ and me"))
    private val same = proof("same", "second", "tail", "bar")

    @Test
    fun aProofLiesOnTheLaterPaperAndNamesOnlyWhatBothShow() {
        val asked = listOf("hand", "first", "second")
        assertSeen(asked, same, proof("apart", "second", "tail", "bar", "dot"))
        assertRefused(
            asked,
            proof("same", "second", "tail"),
            proof("alike", "second", "tail", "bar"),
            proof("same", "first", "tail", "bar"),
            proof("same", "second", "tail", "gap"),
            proof("same", "second", "tail", "slant"),
            same.target,
            Target.Against(ClaimId("same"), place("second", "tail")),
            Target.Against(ClaimId("same"), SetOf(setOf(place("first", "tail"), place("second", "tail")))),
        )
        assertSeen(listOf("machine", "typed", "copied"), proof("apart", "copied", "sinks", "margin"))
        assertRefused(listOf("machine", "typed", "copied"), proof("apart", "copied", "sinks", "worn"), same)
    }

    /** He lays down all that he saw. What speaks against his word is no fault of his, and it proves nothing either. */
    @Test
    fun whatSpeaksAgainstAVerdictNeverRefusesIt() {
        val alike = SetOf(setOf(place("second", "tail"), place("second", "bar"), place("second", "dot")), 2)
        val one = Target.Against(ClaimId("same"), alike)
        assertTrue(one.matches(proof("same", "second", "tail", "bar", "lean", "gap")))
        assertTrue(one.matches(proof("same", "second", "tail", "bar", "dot", "lean", "gap", "joins")))
        assertFalse(one.matches(proof("same", "second", "tail", "lean", "gap")), "One place that says it is too few")
        assertFalse(one.matches(proof("apart", "second", "tail", "bar", "dot")), "The other word")
        assertFalse(one.matches(Target.Against(ClaimId("same"), place("second", "tail"))))
        val pins = SetOf(setOf(Target.Pin(PinId("P01")), Target.Pin(PinId("P02"))), 1)
        val more = pins.copy(items = pins.items + Target.Pin(PinId("P03")))
        assertFalse(Target.Against(ClaimId("wren"), pins).matches(Target.Against(ClaimId("wren"), more)), "No paper")
    }

    /** Whoever lays down every mark and is right is right, and that holds for both words. */
    @Test
    fun bothVerdictsBearAllThatHeSaw() {
        val owed = SetOf(setOf(place("second", "tail"), place("second", "bar"), place("second", "dot")), 2)
        for (word in listOf("same", "apart")) {
            val asked = Target.Against(ClaimId(word), owed)
            assertTrue(asked.matches(proof(word, "second", "tail", "bar", "dot", "lean", "gap", "joins")), word)
            assertFalse(asked.matches(proof(word, "second", "tail", "lean", "gap", "joins")), word)
        }
    }

    /** Only the two words about two papers bear more than they owe, and only with places on a paper. Each of the two rules alone. */
    @Test
    fun nothingElseBearsMoreThanItOwes() {
        val places = SetOf(setOf(place("second", "tail"), place("second", "bar")), 1)
        val seen = places.copy(items = places.items + place("second", "gap"))
        assertTrue(Target.Against(ClaimId("same"), places).matches(Target.Against(ClaimId("same"), seen)))
        assertFalse(Target.Against(ClaimId("wren"), places).matches(Target.Against(ClaimId("wren"), seen)), "A name")
        val pins = SetOf(setOf(Target.Pin(PinId("P01")), Target.Pin(PinId("P02"))), 1)
        val more = pins.copy(items = pins.items + Target.Pin(PinId("P03")))
        assertFalse(Target.Against(ClaimId("same"), pins).matches(Target.Against(ClaimId("same"), more)), "Pages")
    }

    /** To say that they are two can take more than to say that they are one. The word he says counts, not the cheaper one. */
    @Test
    fun eachWordTakesItsOwnNumberOfPlaces() {
        val apart = listOf(listOf("tail", "bar"), listOf("tail", "bar", "dot"))
        val (few, enough) = apart.map { proof("apart", "second", *it.toTypedArray()) }
        val asking = PaperDesk(sheets, listOf(same), wrong = listOf(enough))
        asking.ask("form" to "hand", "earlier" to "first", "later" to "second") { frame ->
            val prompt = assertNotNull(frame.interaction)
            val seen = listOf(same, few, enough).map { visiblePaperTarget(frame, prompt, it) }
            assertEquals(listOf(true, false, true), seen, "Two places say one hand, three say two")
        }
    }

    @Test
    fun aSingleThingLiesOnThePaperOfTheQuestion() {
        assertSeen(listOf("light", "dented"), place("dented", "sum"))
        assertRefused(
            listOf("light", "dented"),
            place("dented", "ink"),
            place("inked", "sum"),
            Target.File(AssetId("dented")),
        )
        assertSeen(listOf("layers", "inked"), place("inked", "ink"))
        assertRefused(listOf("layers", "inked"), place("inked", "sum"), SetOf(setOf(place("inked", "ink"))))
        assertSeen(listOf("fit", "upper"), Target.File(AssetId("lower")))
        val wrong = listOf("upper", "aside", "hidden", "sheet").map { Target.File(AssetId(it)) }
        assertRefused(listOf("fit", "upper"), *wrong.toTypedArray())
    }

    @Test
    fun aBarIsPointedAtOrCoveredWithAWordOfTheQuestion() {
        val word = Target.Against(ClaimId("one"), place("sheet", "bar-2"))
        val copies = listOf("bars", "sheet", "copy")
        assertSeen(copies, place("sheet", "bar-2"), place("copy", "bar-1"), word)
        val unknown = word.copy(claim = ClaimId("two"))
        assertRefused(copies, place("copy", "bar-2"), unknown, word.copy(target = place("copy", "bar-2")))
        assertRefused(listOf("bars", "sheet"), place("copy", "bar-1"))
    }

    @Test
    fun aQuestionThatIsNotAboutPaperOrNotOpenSeesNothing() {
        assertRefused(listOf("smell", "first", "second"), same)
        asked(listOf("hand", "first", "second")) { _, old -> assertEquals(false, old(same)) }
    }

    /** The list hands in the places he could have found himself, and never one that is not on the paper. */
    @Test
    fun theLateListOffersWhatLiesOnTheTable() {
        val stray = Target.Against(ClaimId("apart"), SetOf(setOf(place("second", "nowhere")), 1))
        val asking = PaperDesk(sheets, listOf(same), pages, wrong = listOf(stray))
        val fields = listOf("form" to "hand", "earlier" to "first", "later" to "second", "optionDelayMs" to 5)
        val offered = asking.ask(*fields.toTypedArray()) { frame -> localToolOptions(frame, 0, 5L).map { it.label } }
        assertEquals(listOf("A"), offered)
    }

    private fun assertSeen(
        question: List<String>,
        vararg answers: Target,
    ) = asked(question) { seen, _ -> for (answer in answers) assertEquals(true, seen(answer), "$question $answer") }

    private fun assertRefused(
        question: List<String>,
        vararg answers: Target,
    ) = asked(question) { seen, _ -> for (answer in answers) assertEquals(false, seen(answer), "$question $answer") }

    /** Hands over the check in the live frame and in one that is no longer shown. */
    private fun asked(
        question: List<String>,
        check: ((Target) -> Boolean, (Target) -> Boolean) -> Unit,
    ) {
        val words = JsonArray(listOf(PaperDesk.claim("one", "Seven")))
        val fields: List<Pair<String, Any>> = listOf("form", "earlier", "later").zip(question) + ("claim" to words)
        val answer =
            when (question.first()) {
                "hand", "machine" -> same
                "fit" -> Target.File(AssetId("lower"))
                else -> place("any", "place")
            }
        PaperDesk(sheets, listOf(answer), pages).ask(*fields.toTypedArray()) { frame ->
            val prompt = assertNotNull(frame.interaction)
            check({ visiblePaperTarget(frame, prompt, it) }, { visiblePaperTarget(frame.copy(), prompt, it) })
        }
    }

    private fun place(
        paper: String,
        id: String,
    ) = Target.Hotspot(AssetId(paper), id)

    private fun proof(
        claim: String,
        paper: String,
        vararg places: String,
    ) = Target.Against(ClaimId(claim), SetOf(places.map { place(paper, it) }.toSet()))

    private fun hand(vararg traits: String) =
        PaperSheet(features = traits.map { PaperFeature(it, "The $it", "It looks", "plain", listOf(box)) })
}
