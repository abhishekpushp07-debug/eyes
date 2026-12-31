package studio.sim

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.query.submitAnswer
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.sim.PaperEvening.ASKED
import studio.sim.PaperEvening.BARS
import studio.sim.PaperEvening.COUNTER
import studio.sim.PaperEvening.FORMS
import studio.sim.PaperEvening.LATER
import studio.sim.PaperEvening.OPEN
import studio.sim.PaperEvening.ORDER
import studio.sim.PaperEvening.OWNED
import studio.sim.PaperEvening.QUESTIONS
import studio.sim.PaperEvening.SEED
import studio.sim.PaperEvening.answer
import studio.sim.PaperEvening.book
import studio.sim.PaperEvening.bubbles
import studio.sim.PaperEvening.enter
import studio.sim.PaperEvening.option
import studio.sim.PaperEvening.pack
import studio.sim.PaperEvening.pins
import studio.sim.PaperEvening.played
import studio.sim.PaperEvening.puts
import studio.sim.PaperEvening.said
import studio.sim.PaperEvening.slip
import studio.sim.PaperEvening.targets
import studio.sim.PaperEvening.title
import studio.sim.PaperEvening.whole
import studio.sim.PaperEvening.wholePage
import studio.sim.PaperEvening.words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The title of Phase 59: one question of each form, and a pin that only the right half of the torn page gives. */
@Suppress("MagicNumber") // Counted by hand in a small story.
internal class PaperTitleTest {
    @Test
    fun everyRoadEnds() {
        val routes = MiniRoutes(title, pack)
        assertEquals(setOf(Stop.ENDED), routes.explore(Carry()).endings.keys)
        assertEquals(setOf(Stop.ENDED), routes.stops)
        assertEquals(setOf(true, false), routes.carries.map { whole in it.inventory.pins }.toSet())
    }

    @Test
    fun onlyTheRightRoadHoldsThePinOfTheFit() {
        fun walk(policy: Policy<Input>) = Bot.play(pack, World.start(title, pack), policy, Rng(SEED))
        val right = walk(FirstRight())
        assertEquals(Stop.ENDED to true, right.stop to (whole in right.world.inventory.pins))
        val wrong = walk(WrongFirst())
        assertEquals(Stop.ENDED to false, wrong.stop to (whole in wrong.world.inventory.pins))
    }

    /** Through the same door as the tool on the screen. */
    @Test
    fun everyQuestionLiesOnItsTableAndTakesItsAnswer() =
        played {
            assertEquals(FORMS - BARS, List(FORMS.size.dec()) { answer() })
            assertTrue(said(ASKED) && !said(OPEN))
            assertEquals(true, puts(assertNotNull(director.state.value.interaction), whole))
            assertTrue(
                said("18:30"),
                "The time in the pad and the words of the page belong together, and somebody says so",
            )
            assertTrue(!said(OWNED), "Until the last question nobody has owned to it")
            assertEquals(BARS, answer())
            assertTrue(said(OWNED) && !said(LATER))
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

    /** Silence after an answer sounds like a phone that has hung itself up. */
    @Test
    fun everyAnswerOfEveryTableIsAnswered() {
        for (result in ORDER) {
            played {
                for (form in FORMS) {
                    val counter =
                        director.state.value.interaction
                            ?.takeIf { it.index == QUESTIONS.indexOf(COUNTER) }
                    if (counter != null) assertEquals(true, puts(counter, whole))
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

    /** The slip is a poor thing to put down, but it is taken, and the last question stands open all the same. */
    @Test
    fun whoPutsDownTheSlipHearsThatANumberCarriesNothing() =
        played {
            repeat(FORMS.size.dec()) { answer() }
            val last = assertNotNull(director.state.value.interaction)
            assertEquals(emptyList(), last.options, "He puts down what he holds, and nothing is offered")
            assertEquals(setOf(slip, whole, book), pins())
            assertEquals(true, puts(last, slip))
            assertTrue(said("does not carry a parcel"))
            assertEquals(BARS, answer())
            assertTrue(said(OWNED))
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
        MiniRoutes(title, pack) { world ->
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
}
