package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.director.Pace
import studio.engine.paper.Papers
import studio.engine.query.InteractionView
import studio.engine.query.selectors
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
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
    private val whole = PinId("P02")
    private val number = PinId("P01")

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
    fun everyQuestionLiesOnItsTableAndTakesItsAnswer() = played { assertEquals(FORMS, List(FORMS.size) { answer() }) }

    /** Without the whole page he has only the number to put down. The story takes that and goes on to its end. */
    @Test
    fun whoeverIsWrongEveryTimeStillReachesTheEnd() =
        played {
            repeat(FORMS.size) {
                val frame = director.state.value
                val prompt = assertNotNull(frame.interaction)
                val wrong = option(prompt, ChoiceResult.WRONG)
                assertTrue(director.submitAnswer(frame, Input.Submit(prompt.index, wrong)) {}, prompt.prompt)
                advanceUntilIdle()
            }
            val last = assertNotNull(director.state.value.interaction)
            assertEquals(emptyList(), last.options, "He puts down what he holds, and nothing is offered")
            assertEquals(setOf(number), pins())
            assertEquals(false, puts(last, whole))
            assertEquals(last, director.state.value.interaction, "Nothing has moved")
            assertEquals(true, puts(last, number))
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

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
        time().use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.director.intent(Intent.Unlock())
            time.advanceUntilIdle()
            time.director.intent(Intent.Focus(OpContext.InThread(ThreadId("wren"))))
            time.advanceUntilIdle()
            time.walk()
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

    private fun time() =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, data.title, pack, clock, dispatcher = worker)
            },
            TitleSession::state,
        )

    private companion object {
        val FORMS = listOf("hand", "machine", "light", "layers", "fit", "bars")
        const val SEED = 59L
        const val ENOUGH = 3
    }
}

private typealias Played = VirtualDirector<TitleSession, SessionState>
