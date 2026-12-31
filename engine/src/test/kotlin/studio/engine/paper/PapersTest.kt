package studio.engine.paper

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperBar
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
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PapersTest {
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val teeth = List(9) { it % 2 * 0.1 }
    private val stills = PaperLight.entries.associateWith { AssetId("lit") }
    private val relief = PaperRelief(AssetId("dents"), stills, listOf(PaperDent("sum", "Forty", box)))
    private val ink = PaperLayer("ink", PaperLayer.Kind.BACK, AssetId("inside"), "Paid", box)
    private val desk =
        PaperDesk(
            mapOf(
                "first" to hand(VALUE),
                "second" to hand("$VALUE-other"),
                "typed" to PaperSheet(machine = TypeHabits(margin = 14)),
                "copied" to PaperSheet(machine = TypeHabits(margin = 14)),
                "dented" to PaperSheet(relief = relief),
                "inked" to PaperSheet(layers = PaperLayers(listOf(ink))),
                "upper" to PaperSheet(torn = TornEdge(TornEdge.Side.BOTTOM, teeth)),
                "lower" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth)),
                "stranger" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth.map { -it })),
                "aside" to PaperSheet(torn = TornEdge(TornEdge.Side.LEFT, teeth)),
                "letter" to PaperSheet(folds = PaperFolds(listOf(0.5))),
                "envelope" to PaperSheet(envelope = true),
                "folded-envelope" to PaperSheet(folds = PaperFolds(listOf(0.5)), envelope = true),
                "hidden" to hand(VALUE),
                "hidden-lower" to PaperSheet(torn = TornEdge(TornEdge.Side.TOP, teeth)),
                "hidden-envelope" to PaperSheet(envelope = true),
            ),
            pages =
                mapOf(
                    "plain" to listOf("Paid to ███ today", "Signed"),
                    "clean" to listOf("Signed"),
                    "old" to listOf("Signed"),
                ),
        )

    @Test
    fun aPaperIsThereOnceItIsRevealedAndNeverSaysThatItIsEmpty() =
        desk.ask { frame ->
            assertEquals("tail", sheet(frame, "first")?.traits?.single()?.id)
            for (name in listOf("hidden", "unknown", "view")) assertNull(sheet(frame, name), name)
            assertNull(sheet(frame.copy(), "first"), "An old frame knows nothing")
            assertNull(sheet(frame, "old"), "A page of another episode has its words there")
            val plain = assertNotNull(sheet(frame, "plain"), "A page without a record can be lifted like any other")
            assertEquals(listOf(PaperBar("bar-1", 1, 8, 3)), plain.bars)
            assertEquals(PaperSheet().size, plain.size)
        }

    @Test
    fun anEpisodeWithoutPapersHasNoneAndABrokenRecordCostsOnlyItself() {
        desk.ask("form" to "bars", "earlier" to "plain", table = JsonObject(emptyMap())) { frame ->
            assertNull(sheet(frame, "plain"))
            assertNull(question(frame))
        }
        val broken = JsonObject(mapOf("plain" to JsonPrimitive(7), "first" to JsonObject(emptyMap())))
        desk.ask(table = broken) { frame ->
            assertNotNull(sheet(frame, "first"))
            assertNotNull(sheet(frame, "plain"))
        }
    }

    @Test
    fun eachFormBringsItsPapers() {
        val questions =
            mapOf(
                "hand first second" to listOf("first", "second"),
                "machine typed copied" to listOf("typed", "copied"),
                "light dented" to listOf("dented"),
                "layers inked" to listOf("inked"),
                "fit upper" to listOf("upper", "lower", "stranger"),
                "fit letter" to listOf("letter", "envelope", "folded-envelope"),
                "fit folded-envelope" to listOf("folded-envelope", "envelope"),
                "bars plain" to listOf("plain"),
                "bars plain clean" to listOf("plain", "clean"),
                "bars clean plain" to listOf("clean", "plain"),
            )
        for ((form, papers) in questions) {
            val shown = asked(form) { question(it)?.run { listOf(held) + others } }
            assertEquals(papers, shown?.map { it.file.value }, form)
        }
        assertEquals(PaperTable.FORMS, questions.keys.map { it.substringBefore(' ') }.toSet(), "And no other form")
    }

    @Test
    fun whatCannotBeAskedGoesToItsCard() {
        for (
        form in
        listOf(
            "hand first",
            "hand first hidden",
            "hand hidden first",
            "hand first typed",
            "machine typed first",
            "light first",
            "layers dented",
            "fit first",
            "fit aside",
            "bars clean",
            "bars plain hidden",
            "smell first",
            "HAND first second",
        )
        ) {
            asked(form) { assertNull(question(it), form) }
        }
        asked("hand first second") { frame ->
            val prompt = assertNotNull(frame.interaction)
            assertNull(Papers.question(this, frame.copy(), prompt))
            assertNull(Papers.question(this, frame, prompt.copy(tool = "cross")))
        }
    }

    @Test
    fun aFitWaitsUntilItsRightPieceHasCome() {
        fun pieces(right: String): List<String>? {
            val sheets =
                listOf(
                    "upper" to TornEdge.Side.BOTTOM,
                    "lower" to TornEdge.Side.TOP,
                    "stranger" to TornEdge.Side.TOP,
                )
            val table = sheets.associate { (id, side) -> id to PaperSheet(torn = TornEdge(side, teeth)) }
            val lower = "hidden-lower" to table.getValue("lower")
            val (yes, no) = listOf(right, "stranger").map { listOf(Target.File(AssetId(it))) }
            val asking = PaperDesk(table + lower, yes, wrong = no)
            return asking.ask("form" to "fit", "earlier" to "upper") {
                question(it)?.others?.map { piece ->
                    piece.file.value
                }
            }
        }
        assertEquals(listOf("lower", "stranger"), pieces(right = "lower"))
        assertNull(pieces(right = "hidden-lower"), "Every piece on the table is wrong")
    }

    @Test
    fun theValueOfATraitCannotBeReachedFromAQuestion() =
        asked("hand first second") { frame ->
            val question = assertNotNull(question(frame))
            val reached = mutableSetOf<String>()
            reach(question, reached)
            assertTrue(
                reached.containsAll(listOf("It looks", "$box", "$question")),
                "The walk goes all the way: $reached",
            )
            assertEquals(emptyList(), reached.filter { VALUE in it })
        }

    @Test
    fun eachVerdictOwesItsOwnNumberOfPlaces() {
        val places = listOf("tail", "bar", "dot", "gap").map { Target.Hotspot(AssetId("second"), it) }.toSet()
        val answers =
            listOf(Target.Against(ClaimId("same"), SetOf(places, 3)), Target.Against(ClaimId("apart"), SetOf(places)))
        val asking = PaperDesk(mapOf("first" to hand("a"), "second" to hand("b")), answers)
        asking.ask("form" to "hand", "earlier" to "first", "later" to "second") { frame ->
            val question = assertNotNull(question(frame))
            assertEquals(listOf(3, 4, 3), listOf("same", "apart", "unwritten").map { question.owed(ClaimId(it)) })
        }
        asked("light dented") { assertEquals(1, assertNotNull(question(it)).owed(null)) }
    }

    /** Two ways to be right with the same word: the shorter one is enough, whichever the writer wrote first. */
    @Test
    fun aVerdictWithTwoProofsOwesTheShorterOne() {
        fun proof(
            word: String,
            enough: Int,
            vararg places: String,
        ) = Target.Against(ClaimId(word), SetOf(places.map { Target.Hotspot(AssetId("second"), it) }.toSet(), enough))
        val ways = listOf(proof("same", 3, "tail", "bar", "dot"), proof("same", 2, "gap", "lean"))
        for (order in listOf(ways, ways.reversed())) {
            val asking =
                PaperDesk(
                    mapOf("first" to hand("a"), "second" to hand("b")),
                    order + proof("apart", 4, "a", "b", "c", "d"),
                )
            asking.ask("form" to "hand", "earlier" to "first", "later" to "second") { frame ->
                val question = assertNotNull(question(frame))
                assertEquals(listOf(2, 4), listOf("same", "apart").map { question.owed(ClaimId(it)) }, "$order")
            }
        }
    }

    @Test
    fun theWordsOfAQuestionAreQuoted() {
        val claims = JsonArray(listOf(PaperDesk.claim("one", "Seven"), PaperDesk.claim(" ", "Lost"), JsonPrimitive(1)))
        desk.ask("form" to "bars", "earlier" to "plain", "claim" to claims) { frame ->
            assertEquals(listOf(ClaimId("one") to "Seven"), assertNotNull(question(frame)).words)
        }
    }

    private fun <T> asked(
        form: String,
        check: TitleSession.(SessionState) -> T,
    ): T {
        val (name, papers) = form.split(' ').let { it.first() to it.drop(1) }
        val fields: List<Pair<String, Any>> = listOf("form" to name) + listOf("earlier", "later").zip(papers)
        return desk.ask(*fields.toTypedArray(), check = check)
    }

    private fun TitleSession.sheet(
        frame: SessionState,
        file: String,
    ) = Papers.sheet(this, frame, AssetId(file))

    private fun TitleSession.question(frame: SessionState) =
        Papers.question(this, frame, assertNotNull(frame.interaction))

    /** Everything another module can get at, by whatever name: every public getter, all the way down. */
    private fun reach(
        from: Any?,
        into: MutableSet<String>,
    ) {
        if (from == null || !into.add("$from")) return
        if (from is Iterable<*>) return from.forEach { reach(it, into) }
        if (from.javaClass.name.startsWith("studio.")) {
            from.javaClass.methods
                .filter(::getter)
                .forEach { reach(it.invoke(from), into) }
        }
    }

    private fun getter(method: Method) =
        method.parameterCount == 0 && !Modifier.isStatic(method.modifiers) && method.declaringClass != Any::class.java

    private fun hand(value: String) =
        PaperSheet(features = listOf(PaperFeature("tail", "The tail", "It looks", value, listOf(box))))

    private companion object {
        const val VALUE = "closed-loop"
    }
}
