package studio.sim

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.director.Pace
import studio.engine.paper.Papers
import studio.engine.query.InteractionView
import studio.engine.query.selectors
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.FileDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PAPERS
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The title of Phase 59: one question of each form, and a pin that only the right half of the torn page gives. */
@Suppress("MagicNumber") // Counted by hand in a small story.
internal class PaperTitleTest {
    private val data =
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p59")).getOrNull())
    private val pack = data.episodes.single()
    private val wren = OpContext.InThread(ThreadId("wren"))
    private val whole = PinId("P02")
    private val slip = PinId("P01")

    @Test
    fun everyRoadEnds() {
        val routes = MiniRoutes(data.title, pack)
        assertEquals(setOf(Stop.ENDED), routes.explore(Carry()).endings.keys)
        assertEquals(setOf(Stop.ENDED), routes.stops)
        assertEquals(setOf(true, false), routes.carries.map { whole in it.inventory.pins }.toSet())
    }

    @Test
    fun onlyTheRightRoadHoldsThePinOfTheFit() {
        fun walk(policy: Policy<Input>) = Bot.play(pack, World.start(data.title, pack), policy, Rng(SEED))
        val right = walk(FirstRight())
        assertEquals(Stop.ENDED to true, right.stop to (whole in right.world.inventory.pins))
        val wrong = walk(WrongFirst())
        assertEquals(Stop.ENDED to false, wrong.stop to (whole in wrong.world.inventory.pins))
    }

    /** Through the same door as the tool on the screen. */
    @Test
    fun everyQuestionLiesOnItsTableAndTakesItsAnswer() =
        played {
            assertEquals(FORMS, List(FORMS.size) { answer() })
            assertTrue(said(ASKED) && !said(OPEN))
        }

    /** The story speaks of a number, of a time, of another ink. What he touches for it has to be that and not its neighbour. */
    @Test
    fun whatIsTouchedIsWhatTheAnswerSpeaksOf() {
        val papers = checkNotNull(PAPERS.of(pack))

        fun found(
            form: String,
            result: ChoiceResult,
        ): String {
            val (paper, id) = targets(form).getValue(result) as Target.Hotspot
            val dents =
                papers
                    .getValue(paper)
                    .relief
                    ?.dents
                    .orEmpty()
                    .map { it.id to it.text }
            val layers =
                papers
                    .getValue(paper)
                    .layers
                    ?.layers
                    .orEmpty()
                    .map { it.id to "${it.kind}" }
            return (dents + layers).toMap().getValue(id)
        }
        val seen = listOf("light", "layers").flatMap { form -> ORDER.map { found(form, it) } }
        assertEquals(listOf("No 3864", "at 18:30", "SECOND_INK", "WATERMARK"), seen)
        assertTrue(words("slip").any { "number 3864" in it }, "The number of the slip and of the pad are one")
    }

    /** A wrong answer takes no paper away. Whoever gave one still sits at every table that comes after it. */
    @Test
    fun everyPaperStillLiesThereForWhoeverIsWrongEveryTime() =
        played {
            val tables =
                List(FORMS.size) {
                    val frame = director.state.value
                    val prompt = assertNotNull(frame.interaction)
                    val table = Papers.question(director, frame, prompt)?.form
                    assertTrue(director.submitAnswer(frame, Input.Submit(prompt.index, wrong(prompt))) {})
                    advanceUntilIdle()
                    table
                }
            assertEquals(FORMS, tables)
        }

    /** Silence after an answer sounds like a phone that has hung itself up. */
    @Test
    fun everyAnswerOfEveryTableIsAnswered() {
        for (result in ORDER) {
            played {
                for (form in FORMS) {
                    val frame = director.state.value
                    val prompt = assertNotNull(frame.interaction)
                    val before = bubbles()
                    val target = targets(form).getValue(result)
                    assertTrue(director.submitAnswer(frame, Input.Submit(prompt.index, target)) {}, form)
                    advanceUntilIdle()
                    assertTrue(bubbles().drop(before.size).any { it.isNotBlank() }, "$form, $result")
                }
            }
        }
    }

    /** Without the whole page nothing he holds could be right. So nobody asks him: he hears why, and the evening ends. */
    @Test
    fun whoeverIsWrongEveryTimeIsNotAskedForWhatHeCannotHave() =
        played {
            repeat(FORMS.size) {
                assertEquals(null, wholePage(), "The wrong strip gives no page")
                val frame = director.state.value
                val prompt = assertNotNull(frame.interaction)
                val wrong = option(prompt, ChoiceResult.WRONG)
                assertTrue(director.submitAnswer(frame, Input.Submit(prompt.index, wrong)) {}, prompt.prompt)
                advanceUntilIdle()
            }
            assertEquals(null, director.state.value.interaction)
            assertTrue(said(OPEN) && said(LATER) && !said(ASKED), "He hears that the page stays in two")
            assertEquals(setOf(slip), pins())
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

    /** The slip is a poor thing to put down, but it is taken, and the story goes on to its other end. */
    @Test
    fun whoPutsDownTheSlipHearsThatANumberCarriesNothing() =
        played {
            repeat(FORMS.size) { answer() }
            val last = assertNotNull(director.state.value.interaction)
            assertEquals(emptyList(), last.options, "He puts down what he holds, and nothing is offered")
            assertEquals(setOf(slip, whole), pins())
            assertEquals(true, puts(last, slip))
            assertTrue(said(LATER))
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

    /** Wren says that the page is in the files. The pin names it, and nobody finds it there too early. */
    @Test
    fun theFitPutsTheWholePageIntoTheFilesForGood() =
        played {
            repeat(FORMS.indexOf("fit")) { answer() }
            assertEquals(null, wholePage())
            assertEquals("fit", answer())
            assertEquals(words("night-page") + words("lower-piece"), words("whole-page"))
            val grant = pack.ops.indexOfFirst { it is Op.Grant && it.pin == whole }
            val source = pack.direction.getValue("pin.$grant").getValue("source")
            assertEquals("file(whole-page)", source.jsonPrimitive.content)
            assertNotNull(wholePage())
            reopen()
            enter()
            assertNotNull(wholePage(), "After he has come back")
        }

    @Test
    fun theClockNeverGoesBackOnAnyRoad() {
        val roads = mutableListOf<World>()
        MiniRoutes(data.title, pack) { world ->
            if (world.status == Status.ENDED) roads += world
            WorldHash.of(world)
        }.explore(Carry())
        val first = pack.ops.firstNotNullOf { it as? Op.Scene }.at
        val lock = pack.ops.firstNotNullOf { it as? Op.Lock }.at
        assertTrue(roads.isNotEmpty())
        for (road in roads) {
            val rows =
                road.threads.values
                    .flatMap { it.items }
                    .sortedBy { it.seq }
            val clock = (listOf(first) + rows.map { it.at } + lock).map(::assertNotNull)
            assertEquals(clock.sorted(), clock)
        }
    }

    private fun Played.wholePage(): FileDef? =
        assertNotNull(director.revealedFiles(director.state.value)).files.find { it.id.value == "whole-page" }

    private fun words(doc: String): List<String> =
        pack.direction
            .getValue("doc.$doc")
            .getValue("pages")
            .jsonArray
            .flatMap { it.jsonPrimitive.content.lines() }

    private fun Played.said(words: String): Boolean = bubbles().any { words in it }

    private fun Played.bubbles(): List<String> =
        runBlocking { director.selectors.timeline(wren).first() }
            .items
            .map { ((it as? Item.Bubble)?.body as? Body.Text)?.text.orEmpty() }

    /** What the question of this form takes, by what it leads to. */
    private fun targets(form: String): Map<ChoiceResult, Target> =
        pack.interactions[FORMS.indexOf(form)].options.associate { it.result to it.targets.single() }

    private fun wrong(question: InteractionView): Target = option(question, ChoiceResult.WRONG)

    /** What stands in his pin folder now. */
    private fun Played.pins(): Set<PinId> = runBlocking { director.selectors.pins.first() }.held

    private fun Played.puts(
        question: InteractionView,
        pin: PinId,
    ): Boolean? {
        var taken: Boolean? = null
        director.playFrom(director.state.value, Input.Present(question.index, pin)) { accepted, _ -> taken = accepted }
        advanceUntilIdle()
        return taken
    }

    private fun option(
        question: InteractionView,
        result: ChoiceResult,
    ): Target =
        pack.interactions[question.index]
            .options
            .single { it.result == result }
            .targets
            .single()

    private fun played(walk: Played.() -> Unit) =
        Played(data.title, pack).use { played ->
            played.director.intent(Intent.SetPace(Pace.INSTANT))
            played.enter()
            played.walk()
        }

    private fun Played.enter() {
        director.intent(Intent.Unlock())
        advanceUntilIdle()
        director.intent(Intent.Focus(wren))
        advanceUntilIdle()
    }

    private fun Played.answer(): String {
        val session = director
        val frame = session.state.value
        val prompt = assertNotNull(frame.interaction)
        val form = assertNotNull(Papers.question(session, frame, prompt), prompt.prompt).form
        val right = option(prompt, ChoiceResult.RIGHT)
        var missed = 0
        val door = { target: Target -> session.submitAnswer(frame, Input.Submit(prompt.index, target)) { missed++ } }
        val proof = (right as? Target.Against)?.target as? SetOf
        if (proof == null) {
            assertTrue(door(right), form)
        } else {
            assertEquals(ENOUGH, proof.enough, form)
            assertTrue(door(right.copy(target = SetOf(proof.items.take(ENOUGH.dec()).toSet()))), form)
            assertEquals(1, missed, "Two places are a miss")
            assertTrue(door(right.copy(target = SetOf(proof.items.drop(proof.items.size - ENOUGH).toSet()))), form)
        }
        assertEquals(if (proof == null) 0 else 1, missed, form)
        advanceUntilIdle()
        return form
    }

    private companion object {
        val FORMS = listOf("hand", "machine", "light", "layers", "fit", "bars")
        val ORDER = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG)
        const val ASKED = "one page that says where"
        const val OPEN = "still in two"
        const val LATER = "ask again in the morning"
        const val SEED = 59L
        const val ENOUGH = 3
    }
}

private typealias Played = SavedTitle
