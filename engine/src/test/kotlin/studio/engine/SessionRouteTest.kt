package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.kernel.PinId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.testkit.EngineDriver
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal typealias SessionClock = VirtualDirector<TitleSession, SessionState>

internal fun EngineFixture.sessionClock(
    carry: Carry = Carry(),
    seed: Long = 0L,
): SessionClock =
    VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, first, second, clock, carry = carry, seed = seed, dispatcher = dispatcher)
        },
        { it.state },
    )

internal fun SessionClock.perform(intent: Intent) {
    director.intent(intent)
    advanceUntilIdle()
    assertNull(
        director.state.value.lastRejection
            ?.code,
    )
}

internal fun SessionClock.followNotices() {
    while (director.state.value.director.mode == DirectorMode.WAITING_FOCUS) {
        val screen = director.state.value.director
        val next = screen.notices.last()
        perform(if (screen.locked) Intent.Unlock(next) else Intent.Focus(next.context))
    }
}

internal class SessionRouteTest {
    @Test
    fun episodeOneAllowsTheOtherChatActionWhileMyLineWaits() = otherChatAction(mounted = false)

    @Test
    fun mountedPageAcceptsTheCurrentActionOnlyOnceWhileMyLineWaits() = otherChatAction(mounted = true)

    private fun otherChatAction(mounted: Boolean) {
        val route = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> input?.let(route::add) }
        driver.start(FIRST)
        driver.runPolicy(FirstRight)
        val fixture = driver.fixture
        val index = fixture.second.interactions.indexOfFirst { it.present == Presentation.ACTION }
        val target = oldChat(fixture, index)
        val other = OpContext.InThread(target.id)
        fixture.sessionClock().use { time ->
            val session = time.director
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.followNotices()
            for (input in route) {
                if (index in session.world.pending.optional) break
                time.perform(Intent.Play(input))
                time.followNotices()
            }
            val waiting = assertNotNull(session.state.value.director.ready).context
            assertTrue(waiting != other)
            time.perform(Intent.Focus(null))
            time.perform(Intent.Focus(other))
            assertEquals(DirectorMode.WAITING_FOCUS, session.state.value.director.mode)
            val before =
                session.state.value.view
                    .items(other)
                    .size
            if (mounted) time.submitOnce(index, target) else time.perform(Intent.Play(Input.Act(target)))
            val view = session.state.value.view
            assertEquals(before + REPLY_ITEMS, view.items(other).size)
            val pin = PinId("P03")
            assertTrue(pin in view.offers)
            time.perform(Intent.Play(Input.PinIt(pin)))
            assertTrue(pin in session.world.inventory)
            time.perform(Intent.Focus(waiting))
            assertNotNull(session.state.value.director.ready)
        }
    }

    private fun SessionClock.submitOnce(
        index: Int,
        target: Target.Thread,
    ) {
        val frame = director.state.value
        val accepted = mutableListOf<Boolean>()
        val input = Input.Submit(index, target)
        director.playFrom(frame, input) { ok, _ -> accepted.add(ok) }
        director.playFrom(frame, input) { ok, _ -> accepted.add(ok) }
        advanceUntilIdle()
        assertEquals(listOf(true, false), accepted)
    }

    private fun oldChat(
        fixture: EngineFixture,
        index: Int,
    ): Target.Thread =
        fixture.second.interactions[index]
            .options
            .first()
            .targets
            .filterIsInstance<Target.Thread>()
            .single()

    @Test
    fun visibleBookmarksWaitForTheLastRevealAndLeaveTheComposerAlone() {
        val chat =
            OpContext.InThread(
                sample()
                    .first.cast.threads
                    .first()
                    .id,
            )
        val save = Input.SavePin(chat.id, FIRST)
        bookmarkFixture(chat).sessionClock().use { time ->
            val session = time.director
            var requested = false
            time.observe(session.state) { state ->
                if (!requested && state.director.revealed == FIRST) {
                    requested = true
                    session.intent(Intent.Play(save))
                }
                if (state.director.revealed == FIRST) {
                    assertTrue(
                        state.view.raw.inventory.playerPins
                            .isEmpty(),
                    )
                }
            }
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertTrue(requested)
            assertEquals(listOf<Input>(save), session.journal.inputs.toList())
            val ready = assertNotNull(session.state.value.director.ready)
            val start = time.timeline().size
            time.perform(Intent.Play(Input.SavePin(chat.id, SECOND)))
            assertTrue(time.timeline().drop(start).all { it.state.director.ready == ready })
            assertEquals(SECOND, session.world.inventory.playerPins.size)
        }
    }

    private fun bookmarkFixture(chat: OpContext.InThread): EngineFixture {
        val (title, base) = sample()
        val me =
            title.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        val sender =
            title.cast.contacts
                .first { it.kind == ContactKind.PERSON }
                .id
        val line = Op.Say(sender, Body.Text("Hello"))
        val ops = listOf(Op.Enter(chat), line, line, Op.Say(me, Body.Text("Reply")), Op.Lock("End", true))
        return title to EpisodePack(base.header, ops)
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val REPLY_ITEMS = 2
    }
}
