package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.visiblePins
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.ThreadId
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
    fun episodeOneAllowsTheOtherChatActionWhileMyLineWaits() {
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
            time.perform(Intent.Play(Input.Act(target)))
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

    private val chat =
        OpContext.InThread(
            sample()
                .first.cast.threads
                .first()
                .id,
        )

    @Test
    fun visibleBookmarksAppearDuringTheRevealAndLeaveTheComposerAlone() {
        val save = Input.SavePin(chat.id, FIRST)
        bookmarkFixture(chat).sessionClock().use { time ->
            val session = time.director
            time.perform(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            session.intent(Intent.Hurry)
            time.advance(NOW)
            assertEquals(FIRST, session.state.value.director.revealed)
            session.intent(Intent.Play(save))
            time.advance(NOW)
            val frame = session.state.value
            assertEquals(FIRST, frame.view.revealed)
            assertEquals(setOf(PlayerPin(chat.id, FIRST, FIRST)), frame.visiblePins().saved)
            assertEquals(listOf<Input>(save), session.journal.inputs.toList())
            time.advanceUntilIdle()
            val ready = assertNotNull(session.state.value.director.ready)
            val start = time.timeline().size
            time.perform(Intent.Play(Input.SavePin(chat.id, SECOND)))
            assertTrue(time.timeline().drop(start).all { it.state.director.ready == ready })
            assertEquals(SECOND, session.world.inventory.playerPins.size)
        }
    }

    @Test
    fun twoBookmarksAndTheUnfinishedRevealSurviveProcessDeathAndAnotherPause() {
        val slot = AtomicStore(MemoryFileSpace())
        val source = SamplePacks { _, _ -> bookmarkFixture(chat) }
        val saves = listOf(Input.SavePin(chat.id, FIRST), Input.SavePin(chat.id, SECOND))
        val pins = saves.map { PlayerPin(it.thread, it.seq, FIRST) }.toSet()
        val savedFrame = SaveRig(slot, source = source).use { it.saveDuringReveal(saves) }
        assertEquals(SECOND, savedFrame.committedInputs)
        assertEquals(pins, savedFrame.visiblePins().saved)
        SaveRig(slot, source = source).use { rig ->
            val session = rig.open()
            val frame = session.state.value
            assertEquals(WorldHash.of(savedFrame.view.raw), WorldHash.of(frame.view.raw))
            assertEquals(pins, frame.visiblePins().saved)
            assertEquals(SECOND, frame.view.revealed)
            checkRejected(rig, session, saves)
            session.intent(Intent.Pause)
            rig.time.advanceUntilIdle()
        }
        SaveRig(slot, source = source).use { rig ->
            val session = rig.open()
            val frame = session.state.value
            assertEquals(pins, frame.visiblePins().saved)
            assertEquals(SECOND, frame.view.revealed)
            rig.time.advanceUntilIdle()
            assertEquals(THIRD, session.state.value.view.revealed)
            assertNotNull(session.state.value.director.ready)
            assertEquals(saves, session.journal.inputs.toList())
        }
    }

    private fun SaveRig.saveDuringReveal(saves: List<Input.SavePin>): SessionState {
        val session = open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(chat))
        repeat(SECOND) { session.intent(Intent.Hurry) }
        time.advance(NOW)
        assertEquals(SECOND, session.state.value.view.revealed)
        saves.forEach { session.intent(Intent.Play(it)) }
        time.advance(WRITE_MS)
        assertEquals(SECOND, session.state.value.view.revealed)
        return session.state.value
    }

    private fun checkRejected(
        rig: SaveRig,
        session: TitleSession,
        saves: List<Input.SavePin>,
    ) {
        val future = Input.SavePin(chat.id, THIRD)
        val wrong = Input.SavePin(ThreadId("unknown"), FIRST)
        for (invalid in listOf(future, wrong, saves.first())) {
            session.intent(Intent.Play(invalid))
            rig.time.advance(NOW)
            assertNotNull(session.state.value.lastRejection)
            assertEquals(saves, session.journal.inputs.toList())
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
        val send = Op.Say(me, Body.Text("Reply"))
        val ops = listOf(Op.Enter(chat), line, line, Op.Hold(FIRST), line, send, Op.Lock("End", true))
        return title to EpisodePack(base.header, ops).withHashes()
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val NOW = 0L
        const val WRITE_MS = 500L
        const val REPLY_ITEMS = 2
    }
}
