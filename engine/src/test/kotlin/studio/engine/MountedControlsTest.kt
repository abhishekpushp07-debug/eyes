package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class MountedControlsTest {
    private val fixture = sample()
    private val title = fixture.first
    private val thread = title.cast.threads.first()
    private val chat = OpContext.InThread(thread.id)
    private val me =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    private val peer = thread.members.first { it != me }
    private val line = "Accepted line"
    private val reply = OptionDef("Label", say = line, outcome = listOf(Op.Say(me, Body.Text(line))))
    private val options = listOf(reply, OptionDef("Silent"))
    private val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, options)
    private val incoming = Op.Say(peer, Body.Text("Incoming"))

    @Test
    fun navigationIsNotExposureAndStaleOrUnrevealedMarksAreIgnored() {
        open(List(COUNT) { incoming }).use { time ->
            val session = time.director
            val state = session.state.value
            val rows = state.view.items(chat).takeLast(COUNT)
            val mark = Intent.View(chat.id, rows[THIRD].seq, state.playback)
            assertTrue(state.readThrough.isEmpty())
            session.intent(mark.copy(through = Int.MAX_VALUE))
            session.intent(mark.copy(playback = state.playback.dec()))
            session.intent(Intent.Focus(null))
            session.intent(mark)
            time.advanceUntilIdle()
            assertTrue(
                session.state.value.readThrough
                    .isEmpty(),
            )
            session.intent(Intent.Focus(chat))
            session.intent(mark)
            session.intent(mark.copy(through = rows.first().seq))
            time.advanceUntilIdle()
            assertEquals(mark.through, session.state.value.readThrough[chat.id])
            assertTrue(session.journal.inputs.isEmpty())
            session.intent(Intent.StartEpisode(fixture.second.header.episode))
            time.advanceUntilIdle()
            enter(time)
            session.intent(mark)
            time.advanceUntilIdle()
            assertTrue(
                session.state.value.readThrough
                    .isEmpty(),
            )
        }
    }

    @Test
    fun queuedNavigationPreservesDwellAndRejectsStaleOwners() {
        open(listOf(incoming)).use { time ->
            val session = time.director
            val frame = session.state.value
            val mark =
                frame.view
                    .items(chat)
                    .last()
                    .seq
            session.intent(Intent.Read(chat.id, mark, frame.playback))
            session.intent(Intent.Route("app/inbox", chat.id, frame.playback))
            session.intent(Intent.Route("home", null, frame.playback.dec()))
            time.advanceUntilIdle()
            val saved = session.state.value.viewState
            assertEquals("app/inbox", saved.route)
            assertEquals(chat.id, saved.openThread)
            assertEquals(mark, saved.readThrough[chat.id])
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun aStaleFinishTapCannotSendTheNowReadyLine() {
        open(listOf(Op.Say(me, Body.Text(line))), instant = false).use { time ->
            val session = time.director
            val typing = session.state.value
            assertNotNull(typing.director.composing)
            val taps = mutableListOf<Boolean>()
            repeat(PAIR) { session.playFrom(typing, Input.Send) { accepted, _ -> taps.add(accepted) } }
            time.advanceUntilIdle()
            assertTrue(session.journal.inputs.isEmpty())
            val ready = session.state.value
            assertNotNull(ready.director.ready)
            repeat(PAIR) { session.playFrom(ready, Input.Send) { accepted, _ -> taps.add(accepted) } }
            time.advanceUntilIdle()
            assertEquals(listOf(true, false, true, false), taps)
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
        }
    }

    @Test
    fun onlyACommittedCurrentReplyCanReturnText() {
        open(listOf(incoming)).use { time ->
            val session = time.director
            val state = session.state.value
            val responses = mutableListOf<Pair<Boolean, String?>>()
            for (option in listOf(Int.MAX_VALUE, FIRST, SECOND)) {
                session.playFrom(state, Input.Choose(FIRST, option)) { ok, text -> responses.add(ok to text) }
            }
            time.advanceUntilIdle()
            assertEquals(listOf(false to null, true to line, false to null), responses)
            assertEquals(listOf<Input>(Input.Choose(FIRST, FIRST)), session.journal.inputs)
        }
    }

    @Test
    fun closeRejectsBothQueuedAndLateControlsExactlyOnce() {
        open(listOf(incoming)).use { time ->
            val session = time.director
            val state = session.state.value
            val responses = mutableListOf<Pair<Boolean, String?>>()
            val rejected: Pair<Boolean, String?> = false to null
            val choose = Input.Choose(FIRST, FIRST)
            session.intent(Intent.Close)
            session.playFrom(state, choose) { accepted, line -> responses.add(accepted to line) }
            time.advanceUntilIdle()
            assertEquals(listOf(rejected), responses)
            session.playFrom(state, choose) { accepted, line -> responses.add(accepted to line) }
            time.advanceUntilIdle()
            assertEquals(listOf(rejected, rejected), responses)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun autoSendSurvivesRestartWithoutAcceptingAnOldTap() {
        open(listOf(Op.Say(me, Body.Text(line))), instant = false).use { time ->
            val session = time.director
            time.advanceUntilIdle()
            val ready = session.state.value
            assertNotNull(ready.director.ready)
            val taps = mutableListOf<Boolean>()
            session.setAutoSend(true)
            session.intent(Intent.StartEpisode(fixture.second.header.episode))
            session.playFrom(ready, Input.Send) { accepted, _ -> taps.add(accepted) }
            time.advanceUntilIdle()
            assertEquals(listOf(false), taps)
            assertTrue(session.journal.inputs.isEmpty())
            enter(time)
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs)
        }
    }

    private fun open(
        ops: List<Op>,
        instant: Boolean = true,
    ): VirtualDirector<TitleSession, SessionState> {
        val steps = listOf(Op.Enter(chat)) + ops + Op.Ask(FIRST) + Op.Lock("End", true)
        val pack = EpisodePack(fixture.second.header, steps, listOf(ask))
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { time ->
            time.advance(ZERO_MS)
            enter(time, instant)
        }
    }

    private fun enter(
        time: VirtualDirector<TitleSession, SessionState>,
        instant: Boolean = true,
    ) {
        val session = time.director
        if (instant) session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(
            Intent.Unlock(
                session.state.value.director.notices
                    .single(),
            ),
        )
        if (instant) time.advanceUntilIdle() else time.advance(ZERO_MS)
    }

    private companion object {
        const val ZERO_MS = 0L
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
        const val COUNT = 5
        const val PAIR = 2
    }
}
