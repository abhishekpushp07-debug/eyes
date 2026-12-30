package studio.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class TitleSessionTest {
    private val title = sample().first
    private val option = OptionDef("Match", targets = listOf(Target.Text("expected")))
    private val tool = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Pick", null, listOf(option))
    private val pack =
        EpisodePack(sample().second.header, listOf(Op.Ask(INDEX), Op.Lock("End", true)), listOf(tool))

    @Test
    fun fourProducersCommitOneThousandInputsInMailboxOrderAndReplayExactly() {
        playing().use { v ->
            val session = v.director
            val gate = CompletableDeferred<Unit>()
            val offered = mutableListOf<Input>()
            repeat(PRODUCERS) { producer ->
                v.scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    gate.await()
                    repeat(PER_PRODUCER) { i ->
                        // A miss changes both counters and leaves the tool open for the next producer.
                        val input = Input.Submit(INDEX, Target.Text("miss-$producer-$i"))
                        offered.add(input)
                        session.intent(Intent.Play(input))
                        yield()
                    }
                }
            }
            gate.complete(Unit)
            v.advanceUntilIdle()
            val journal = session.journal
            assertEquals(TOTAL, offered.size)
            assertEquals(TOTAL, journal.inputs.size)
            assertEquals(offered.toList(), journal.inputs.map { (it as Input.Submit).copy(option = null) })
            assertEquals(TOTAL, session.world.stats.toolMisses)
            assertNull(session.state.value.lastRejection)
            val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, World.start(title, pack), journal))
            assertEquals(WorldHash.of(replay.step.world), WorldHash.of(session.world))
        }
    }

    @Test
    fun rejectedOptionChangesOnlyTheProblemAndClosingStopsTheSession() {
        playing().use { v ->
            val session = v.director
            val state = session.state.value
            val world = session.world
            val journal = session.journal
            session.intent(Intent.Play(Input.Choose(INDEX, tool.options.size)))
            v.advanceUntilIdle()
            val after = session.state.value
            val issue = assertNotNull(after.lastRejection)
            assertEquals(ProblemCode.ENGINE_INPUT_INVALID, issue.code)
            assertEquals(state.copy(lastRejection = issue), after)
            assertSame(world, session.world)
            assertEquals(journal, session.journal)
            session.intent(Intent.Close)
            v.advanceUntilIdle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
        }
    }

    @Test
    fun pausedSendIsRejectedAndTheFirstEarlyTapOnlyFinishesTyping() {
        composing().use { v ->
            val session = v.director
            session.intent(Intent.Pause)
            session.intent(Intent.Play(Input.Send))
            v.advanceUntilIdle()
            assertNotNull(session.state.value.lastRejection)
            assertEquals(emptyList<Input>(), session.journal.inputs)
            session.intent(Intent.Resume)
            session.intent(Intent.Play(Input.Send))
            v.advanceUntilIdle()
            assertNotNull(session.state.value.director.ready)
            assertEquals(emptyList<Input>(), session.journal.inputs)
            session.intent(Intent.Play(Input.Send))
            v.advanceUntilIdle()
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            assertNull(session.state.value.lastRejection)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    @Test
    fun restartingWhileTypingCancelsThePreviousAutomaticSend() {
        composing(autoSend = true).use { v ->
            val session = v.director
            session.intent(Intent.StartEpisode(pack.header.episode))
            v.advanceUntilIdle()
            assertEquals(emptyList<Input>(), session.journal.inputs)
            assertNull(session.state.value.lastRejection)
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .single(),
                ),
            )
            v.advanceUntilIdle()
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            session.intent(Intent.Close)
            session.intent(Intent.StartEpisode(pack.header.episode))
            v.advanceUntilIdle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
        }
    }

    @Test
    fun autoSendCanBeEnabledAndCancelledForAnAlreadyReadyMessage() {
        composing().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            assertNotNull(session.state.value.director.ready)
            session.setAutoSend(true)
            time.advance(FRAME_MS)
            session.setAutoSend(false)
            time.advanceUntilIdle()
            assertEquals(emptyList<Input>(), session.journal.inputs)
            assertNotNull(session.state.value.director.ready)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.setAutoSend(true)
            time.advance(FRAME_MS)
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    private fun composing(autoSend: Boolean = false): VirtualDirector<TitleSession, SessionState> {
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }
        val context =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val line = Op.Say(player.id, Body.Text("Hello"))
        val script = EpisodePack(pack.header, listOf(Op.Enter(context), line, Op.Lock("End", true)))
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, script, clock, dispatcher = dispatcher, autoSend = autoSend)
            },
            { it.state },
        ).also { v ->
            v.advance(ZERO_MS)
            val session = v.director
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .single(),
                ),
            )
            v.advance(ZERO_MS)
            assertNotNull(session.state.value.director.composing)
        }
    }

    private fun playing() =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { v ->
            v.director.intent(Intent.SetPace(Pace.INSTANT))
            v.director.intent(Intent.Unlock(null))
            v.advanceUntilIdle()
            assertEquals(SessionStatus.PLAYING, v.director.state.value.status)
            assertNotNull(v.director.state.value.interaction)
        }

    private companion object {
        const val PRODUCERS = 4
        const val TOTAL = 1_000
        const val PER_PRODUCER = TOTAL / PRODUCERS
        const val ZERO_MS = 0L
        const val INDEX = 0
    }
}

private const val FRAME_MS = 16L
