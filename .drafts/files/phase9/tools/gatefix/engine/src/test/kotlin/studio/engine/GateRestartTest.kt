package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.director.Gate
import studio.engine.director.autoSendMs
import studio.engine.director.playerLine
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class GateRestartTest {
    private val fixture = sample()
    private val title = fixture.first
    private val base = fixture.second
    private val first =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val second =
        OpContext.InThread(
            title.cast.threads
                .first { it.id != first.id }
                .id,
        )

    @Test
    fun restartKeepsTheOriginalDeadlineEvenAfterUnlock() {
        val gate = Gate(DEADLINE, "Scheduled")
        val ops = listOf(Op.Enter(first), Op.Sys(SysEvent("message")), Op.Ask(CHOICE))
        session(ops, gate).use { v ->
            val session = v.director
            v.advance(BEFORE_RESTART)
            session.intent(Intent.StartEpisode(base.header.episode))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(first))
            v.advance(DEADLINE - BEFORE_RESTART - TICK)
            val state = session.state.value
            assertEquals(gate, state.director.gate)
            assertEquals(NONE, state.view.revealed)
            assertNull(state.interaction)
            v.advance(TICK)
            assertNull(session.state.value.director.gate)
            v.advanceUntilIdle()
            assertEquals(ONE, session.state.value.view.revealed)
            assertNotNull(session.state.value.interaction)
        }
    }

    @Test
    fun gateConcealsAnImmediateChoiceWithNoPrecedingItems() {
        session(listOf(Op.Ask(CHOICE)), Gate(DEADLINE, "Scheduled")).use { v ->
            val session = v.director
            session.intent(Intent.Unlock())
            v.advance(NOW)
            assertNull(session.state.value.interaction)
            assertNull(session.state.value.view.interaction)
            session.intent(Intent.ClearGate)
            v.advance(NOW)
            assertNotNull(session.state.value.interaction)
        }
    }

    @Test
    fun tappingAtTheAutoSendDeadlineCannotSubmitTheNextUnfocusedLine() {
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }
        val line = Op.Say(player.id, Body.Text(TEXT))
        val ops = listOf(Op.Enter(first), line, Op.Enter(second), line, Op.Ask(CHOICE))
        session(ops).use { v ->
            val session = v.director
            v.advance(NOW)
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .single(),
                ),
            )
            val due = title.playerLine(first, TEXT).durationMs + title.manifest.pacing.autoSendMs
            // Schedule the tap before the automatic continuation is armed, at its exact deadline.
            v.after(due) { session.intent(Intent.Play(Input.Send)) }
            v.advanceUntilIdle()
            val waiting = session.state.value
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
            assertEquals(ONE, session.world.seq)
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.director.mode)
            assertEquals(
                second,
                waiting.director.notices
                    .single()
                    .context,
            )
            assertNull(waiting.lastRejection)
            session.intent(Intent.Focus(second))
            v.advanceUntilIdle()
            assertEquals(listOf<Input>(Input.Send, Input.Send), session.journal.inputs)
            assertEquals(TWO, session.state.value.view.revealed)
            assertNotNull(session.state.value.interaction)
            assertNull(session.state.value.lastRejection)
        }
    }

    private fun session(
        ops: List<Op>,
        gate: Gate? = null,
    ) = VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val pack = EpisodePack(base.header, ops, base.interactions)
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher, autoSend = true, gate = gate)
        },
        { it.state },
    )

    private companion object {
        const val NOW = 0L
        const val TICK = 1L
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val CHOICE = 0
        const val DEADLINE = 60_000L
        const val BEFORE_RESTART = 5_000L
        const val TEXT = "Hello"
    }
}
