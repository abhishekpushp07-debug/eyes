package studio.engine

import com.sun.management.ThreadMXBean
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.EpisodeEnding
import studio.engine.director.Gate
import studio.engine.director.Pace
import studio.engine.director.Receipt
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.query.ThreadRow
import studio.engine.query.Timeline
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.grant
import studio.engine.world.save
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import java.lang.management.ManagementFactory
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SelectorsTest {
    private val chat = OpContext.InThread(ThreadId("nell"))
    private val other = OpContext.InThread(ThreadId("sms-kit"))
    private val sample = sample()
    private val base = World.start(sample.first, sample.second)
    private val pin =
        sample.second.pins
            .first()
            .id

    @Test
    fun onlyTheChangedThreadAndRowsEmit() {
        val chatItems = ThreadState(listOf(message(ONE), Item.PinDrop(THREE, null, pin)).toPersistentList())
        val otherItems = ThreadState(listOf(message(TWO)).toPersistentList())
        val world =
            base.copy(
                threads = persistentMapOf(chat.id to chatItems, other.id to otherItems),
                seq = THREE,
                inventory = base.inventory.grant(pin, THREE),
            )
        virtual(world).use { v ->
            val selectors = Selectors(v.director)
            val rows = mutableListOf<List<ThreadRow>>()
            val a = mutableListOf<Timeline>()
            val b = mutableListOf<Timeline>()
            val pins = mutableListOf<Pins>()
            v.observe(selectors.threadRows) { rows.add(it) }
            v.observe(selectors.timeline(chat)) { a.add(it) }
            v.observe(selectors.timeline(other)) { b.add(it) }
            v.observe(selectors.pins) { pins.add(it) }
            v.director.value = state(world, ONE)
            assertEquals(listOf(ZERO, ONE), rows.map { it.size })
            assertEquals(listOf(ZERO, ONE), a.map { it.items.size })
            assertEquals(chat.id, rows.last().single().id)
            assertEquals(ONE, rows.last().single().unread)
            assertTrue(b.single().items.isEmpty())
            assertTrue(pins.single().held.isEmpty())
            v.director.value = state(world, TWO).copy(readThrough = persistentMapOf(chat.id to ONE))
            assertEquals(TWO, a.size)
            assertEquals(TWO, b.size)
            assertEquals(ZERO, rows.last().single { it.id == chat.id }.unread)
            assertTrue(pins.single().held.isEmpty())
            v.director.value = state(world, THREE)
            assertEquals(setOf(pin), pins.last().held)
        }
    }

    @Test
    fun bookmarksRequireARevealedItemInTheirOwnThread() {
        val items = listOf(message(ONE), message(TWO)).toPersistentList()
        val saved =
            base.inventory
                .save(PlayerPin(other.id, ONE, ONE))
                .save(PlayerPin(chat.id, ONE, TWO))
                .save(PlayerPin(chat.id, TWO, ONE))
        val world = base.copy(threads = persistentMapOf(chat.id to ThreadState(items)), seq = TWO, inventory = saved)
        virtual(world).use { v ->
            val pins = mutableListOf<Pins>()
            v.observe(Selectors(v.director).pins) { pins.add(it) }
            v.director.value = state(world, ONE)
            assertTrue(pins.single().saved.isEmpty())
            v.director.value = state(world, TWO)
            assertEquals(setOf(PlayerPin(chat.id, TWO, ONE)), pins.last().saved)
        }
    }

    @Test
    fun instantRevealsAndRestartKeepUnresolvedCarryBookmarksOutOfTheCurrentEpisode() {
        val bubble = Op.Say(ContactId("nell"), Body.Text("OK"))
        val ops = listOf(Op.Enter(chat), bubble, bubble, Op.Say(base.player, Body.Text("OK")), Op.Lock("End", true))
        val pack = EpisodePack(sample.second.header, ops, pins = sample.second.pins)
        val carry =
            Carry(
                inventory =
                    base.inventory
                        .save(PlayerPin(other.id, ONE, ONE))
                        .save(PlayerPin(chat.id, THREE, ONE))
                        .grant(pin, TWO),
            )
        virtual(pack, carry).use { v ->
            val session = v.director
            val pins = mutableListOf<Pins>()
            v.observe(Selectors(session.state).pins) { pins.add(it) }
            session.intent(Intent.SetPace(Pace.INSTANT))
            v.advance(ZERO.toLong())
            val notices = session.state.value.director.notices
            session.intent(Intent.Unlock(notices.single()))
            session.intent(Intent.Play(Input.SavePin(chat.id, TWO)))
            v.advance(ZERO.toLong())
            assertEquals(TWO, session.state.value.view.revealed)
            assertEquals(setOf(PlayerPin(chat.id, TWO, ONE)), pins.last().saved)
            session.intent(Intent.StartEpisode(pack.header.episode))
            v.advance(ZERO.toLong())
            assertEquals(ZERO, session.state.value.view.revealed)
            assertEquals(carry.inventory, session.world.inventory)
            assertTrue(pins.all { it.held == setOf(pin) })
            assertEquals(listOf(ZERO, ONE, ZERO), pins.map { it.saved.size })
        }
    }

    @Test
    fun aNewSceneDropCannotHideAnEarlierPinWithTheSameSequence() {
        val current =
            sample.second.pins
                .first { it.id != pin }
                .id
        val scene = listOf(Item.PinDrop(ONE, null, current)).toPersistentList()
        val world =
            base.copy(
                seq = ONE,
                timelines = persistentMapOf(OpContext.InScene to scene),
                inventory = base.inventory.grant(pin, ONE).grant(current, ONE),
            )
        virtual(world).use { v ->
            val pins = mutableListOf<Pins>()
            v.observe(Selectors(v.director).pins) { pins.add(it) }
            assertEquals(setOf(pin), pins.single().held)
            v.director.value = state(world, ONE)
            assertEquals(setOf(pin, current), pins.last().held)
        }
    }

    @Test
    fun aReplyDoesNotHideTheReceiptOfTheLastSentMessage() {
        val items = listOf(message(ONE).copy(from = base.player), message(TWO)).toPersistentList()
        val world = base.copy(threads = persistentMapOf(chat.id to ThreadState(items)), seq = TWO)
        virtual(world).use { v ->
            val rows = mutableListOf<List<ThreadRow>>()
            v.observe(Selectors(v.director).threadRows) { rows.add(it) }
            val visible = state(world, TWO)
            val receipts = persistentMapOf(ONE to Receipt.READ)
            val typing = persistentMapOf<studio.engine.world.Ctx, Typing>(chat to Typing(chat, ContactId("nell")))
            val active = visible.director.copy(locked = false, receipts = receipts, typing = typing)
            v.director.value = visible.copy(director = active)
            val row = rows.last().single()
            assertTrue(row.typing)
            assertEquals(Receipt.READ, row.receipt)
            assertEquals("Item $TWO", row.preview)
        }
    }

    @Test
    fun listAndTimelineClearTogetherAcrossVisibilityChangesWithoutNewRows() {
        val items = listOf(message(ONE)).toPersistentList()
        val world = base.copy(threads = persistentMapOf(chat.id to ThreadState(items)), seq = ONE)
        val visible = state(world, ONE)
        val signal = Typing(chat, ContactId("nell"))
        val active = visible.director.copy(locked = false, typing = persistentMapOf(chat to signal))
        virtual(world).use { v ->
            val selectors = Selectors(v.director)
            val list = mutableListOf<Boolean>()
            val timeline = mutableListOf<Typing?>()
            v.observe(selectors.threadRows) { rows -> list.add(rows.singleOrNull()?.typing == true) }
            v.observe(selectors.timeline(chat)) { timeline.add(it.typing) }
            val hidden =
                listOf(
                    active.copy(locked = true),
                    active.copy(mode = DirectorMode.PAUSED),
                    active.copy(mode = DirectorMode.ENDED),
                    active.copy(gate = Gate(ONE.toLong(), "Wait")),
                    active.copy(ending = EpisodeEnding("End")),
                    active.copy(typing = persistentMapOf()),
                )
            for (screen in hidden) {
                v.director.value = visible.copy(director = active)
                assertTrue(list.last())
                assertEquals(signal, timeline.last())
                v.director.value = visible.copy(director = screen)
                assertEquals(false, list.last())
                assertEquals(null, timeline.last())
            }
        }
    }

    @Test
    fun aLongThreadStillAllocatesLessThanTwoKiBPerReveal() {
        val items = List(LONG_THREAD) { message(it.inc()) }.toPersistentList()
        val world = base.copy(threads = persistentMapOf(chat.id to ThreadState(items)), seq = LONG_THREAD)
        val snapshots = List(SAMPLES) { state(world, LONG_THREAD - SAMPLES + it.inc()) }
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        assertTrue(bean.isThreadAllocatedMemoryEnabled)
        virtual(world).use { v ->
            var emissions = ZERO
            val selector = Selectors(v.director).timeline(chat)
            v.observe(selector) { emissions++ }
            snapshots.forEach { v.director.value = it }
            val before = emissions
            val start = bean.currentThreadAllocatedBytes
            snapshots.forEach { v.director.value = it }
            val bytes = bean.currentThreadAllocatedBytes - start
            assertEquals(SAMPLES, emissions - before)
            System.out.appendLine("Timeline selector ${bytes / SAMPLES} bytes per update")
            assertTrue(bytes in ZERO.toLong() until MAX_BYTES * SAMPLES, "$bytes allocated in $SAMPLES updates")
        }
    }

    private fun virtual(
        pack: EpisodePack,
        carry: Carry,
    ) = VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, sample.first, pack, clock, carry = carry, dispatcher = dispatcher)
        },
        { it.state },
    )

    private fun virtual(world: World) = VirtualDirector({ _, _ -> MutableStateFlow(state(world, ZERO)) }, { it })

    private fun state(
        world: World,
        revealed: Int,
    ) = SessionState(
        view = RevealedWorld(world, revealed, sample.second),
        director = DirectorState(revealed = revealed),
        status = SessionStatus.PLAYING,
    )

    private fun message(seq: Int) = Item.Bubble(seq, null, ContactId("nell"), Body.Text("Item $seq"))

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val SAMPLES = 1_000
        const val LONG_THREAD = 5_000
        const val MAX_BYTES = 2_048L
    }
}
