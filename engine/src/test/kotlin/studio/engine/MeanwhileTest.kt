package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.FIVE
import studio.engine.HandOverStory.Companion.HALF
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.MINUTE
import studio.engine.HandOverStory.Companion.PAIR
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.HandOverStory.Companion.TEN
import studio.engine.director.Cue
import studio.engine.director.Receipt
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.history
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.AttentionMode
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.PhoneTurns
import studio.testkit.TimedState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Three messages came and one was sent while the phone lay away. The player finds them as if he had come home. */
internal class MeanwhileTest {
    private val hour = HandOverStory()

    @Test
    fun whatCameWaitsUnreadInItsOrderAtItsMinutes() {
        for (mode in AttentionMode.entries) {
            play(mode) { frames, cues ->
                val change = frames.first { held(it.state) == KIT }
                val before = frames.last { held(it.state) == ASH }.state
                assertEquals(listOf("Before"), before.texts(hour.old))
                val state = change.state
                assertEquals(
                    before.view.revealed + hour.block.count { it is Op.Say }.inc(),
                    state.view.revealed,
                    "$mode",
                )
                assertEquals(listOf("Are you there", "Soon", "Good"), state.texts(hour.one))
                assertEquals(listOf(FIVE, FIVE + FIVE, HALF), state.minutes(hour.one))
                assertEquals(listOf(HALF), state.minutes(hour.two))
                assertEquals(listOf(PAIR, SINGLE), listOf(hour.one, hour.two).map { state.unreadCount(it.id) })
                val waiting = Phones.meanwhile(state)
                assertEquals(PAIR + PAIR, waiting.rows)
                assertEquals(
                    listOf(Triple(hour.one.id, PAIR, "Good"), Triple(hour.two.id, SINGLE, "The shop is shut")),
                    waiting.conversations.map { Triple(it.thread, it.unread, it.newest.text()) },
                )
                val read = state.copy(readThrough = persistentMapOf(hour.one.id to state.view.revealed))
                assertEquals(listOf(hour.two.id), Phones.meanwhile(read).conversations.map { it.thread })
                assertTrue(
                    frames.none {
                        it.state.director.notices
                            .any { notice -> notice.seq in away(state) }
                    },
                )
                assertTrue(cues.none { (at, _) -> at == change.atMs }, "$mode $cues")
            }
        }
    }

    @Test
    fun theClockGoesToTheMinuteOfTheChangeAndNeverIntoTheBlock() {
        for (mode in AttentionMode.entries) {
            play(mode) { frames, _ ->
                val clocks = frames.mapNotNull { it.state.view.storyClock }.distinct()
                assertEquals(listOf(ELEVEN, TEN + HALF + FIVE, TEN + HALF + FIVE + MINUTE), clocks, "$mode")
                val next = frames.mapNotNull { it.state.view.nextTimed }.distinct()
                assertEquals(clocks, next, "$mode")
            }
        }
    }

    @Test
    fun aLineOfTheOwnerNeedsNoPressInsideTheBlockAndNeedsOneOutside() {
        val pack = hour.story()
        val step = Vm.run(pack, World.start(hour.fixture.first, pack))
        assertEquals(Block.Ended, step.block)
        val plain = EpisodePack(pack.header, pack.ops)
        val waiting = Vm.run(plain, World.start(hour.fixture.first, plain))
        assertEquals(Block.NeedsSend, waiting.block)
        val after = hour.story(tail = listOf(Op.Say(hour.me, Body.Text("Now")), Op.Lock("End", true)))
        val asked = Vm.run(after, World.start(hour.fixture.first, after))
        assertEquals(Block.NeedsSend, asked.block)
        assertEquals(TEN + HALF + FIVE, asked.world.clock)
        val sent = assertNotNull(Vm.apply(after, asked.world, Input.Send).getOrNull())
        assertEquals(TEN + HALF + FIVE, (sent.world.rows(hour.one).last() as Item.Bubble).at)
        val replayed =
            Replayer.history(
                after,
                World.start(hour.fixture.first, after),
                Journal(persistentListOf(Input.Send)),
            )
        assertEquals(sent.world.threads, replayed?.threads)
        assertEquals(sent.world.away, replayed?.away)
        assertEquals(sent.world.clock, replayed?.clock)
    }

    /** A replay that forgets which rows came meanwhile shows another clock. The hash of the simulator has to see it. */
    @Test
    fun theHashKnowsWhatCameMeanwhile() {
        val pack = hour.story()
        val world = Vm.run(pack, World.start(hour.fixture.first, pack)).world
        val hashes =
            listOf(
                world,
                world.copy(away = persistentListOf()),
                world.copy(hands = persistentListOf()),
            ).map(WorldHash::of)
        assertEquals(hashes, hashes.distinct())
    }

    @Test
    fun whatTheOwnerSentHasLongBeenDelivered() =
        play(AttentionMode.FOLLOW) { frames, _ ->
            val state = frames.first { held(it.state) == KIT }.state
            val seq =
                state.view
                    .items(hour.one)
                    .first { it.text() == "Soon" }
                    .seq
            assertEquals(Receipt.READ, state.director.receipts[seq])
        }

    /** An episode may begin with what came during the night, before any change of phone. */
    @Test
    fun aBlockAtTheBeginningIsThereAtOnce() {
        val ops = hour.block + listOf(Op.Enter(hour.old), hour.line(hour.old, "Morning", ELEVEN), Op.Lock("End", true))
        val pack = hour.phones(ops, listOf(PhoneTurns.Away(ASH, START, hour.block.lastIndex)))
        (hour.title(AttentionMode.FOLLOW) to pack).sessionClock().use { time ->
            time.advance(START.toLong())
            val state = time.director.state.value
            assertEquals(PAIR + PAIR, state.view.revealed)
            assertEquals(PAIR + PAIR, Phones.meanwhile(state).rows)
            assertNull(state.view.storyClock)
            assertEquals(ELEVEN, state.view.nextTimed)
        }
    }

    private fun play(
        mode: AttentionMode,
        look: (List<TimedState<SessionState>>, List<Pair<Long, Cue>>) -> Unit,
    ) = (hour.title(mode) to hour.story()).sessionClock().use { time ->
        val cues = mutableListOf<Pair<Long, Cue>>()
        time.observe(time.director.cues) { cues.add(time.nowMs to it) }
        time.perform(Intent.Unlock())
        time.perform(Intent.Focus(hour.old))
        time.perform(Intent.Unlock())
        time.perform(Intent.Focus(hour.one))
        assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
        look(time.timeline(), cues)
    }

    private fun away(frame: SessionState): List<Int> = frame.view.raw.away

    private fun World.rows(chat: OpContext) = RevealedWorld(this, seq).items(chat).filter { it.seq > START }

    private fun SessionState.minutes(chat: OpContext) =
        view.items(chat).filter { it.seq > START }.map { assertNotNull(it.at) - TEN }
}
