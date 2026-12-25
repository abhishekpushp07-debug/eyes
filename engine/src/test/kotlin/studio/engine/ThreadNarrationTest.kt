package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ThreadNarrationTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val beats = listOf("Start", "More", "Finish")
    private val ops = listOf(Op.Enter(chat), Op.Narrate(beats), Op.Narrate(listOf("Next row")), Op.Lock("End", true))
    private val pack = EpisodePack(fixture.second.header, ops)
    private val step = CheckedVm.run(pack, World.start(title, pack))
    private val gap = title.manifest.pacing.bubbleGapMs

    private fun clock(episode: EpisodePack = pack) =
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, episode, clock, locked = false) },
            { it.state },
        )

    @Test
    fun onlyTheFocusedTimelineGetsThePrefixAndHurryPublishesOneBeat() {
        clock().use { time ->
            val loop = time.director
            loop.focus(chat)
            loop.onStep(step)
            time.advance(gap)
            val first = loop.state.value
            val view = RevealedWorld(step.world, first.revealed)
            val frames = MutableStateFlow(SessionState(view, first, SessionStatus.PLAYING))
            val chatRows = mutableListOf<Selectors.Conversation>()
            val elsewhere = mutableListOf<Selectors.Conversation>()
            val selectors = Selectors(frames)
            val initial = selectors.currentConversation(chat.id)
            assertEquals(view.storyClock, selectors.currentClock)
            assertNull(selectors.currentConversation(ThreadId("other")).releasing)
            time.observe(selectors.conversation(chat.id)) { chatRows.add(it) }
            time.observe(selectors.conversation(ThreadId("other"))) { elsewhere.add(it) }
            time.advance(NOW)
            val published = chatRows.last()
            assertEquals(beats.take(ONE), published.releasing?.toList())
            assertEquals(published.releasing, initial.releasing)
            assertEquals(published.timeline.items, initial.timeline.items)
            assertTrue(published.timeline.items.isEmpty())
            assertNull(elsewhere.single().releasing)
            loop.hurry()
            time.advance(NOW)
            frames.value = frames.value.copy(director = loop.state.value)
            time.advance(NOW)
            assertEquals(beats.dropLast(ONE), chatRows.last().releasing?.toList())
            assertEquals(chatRows.last().releasing, selectors.currentConversation(chat.id).releasing)
            assertEquals(NONE, loop.state.value.revealed)
            loop.hurry()
            time.advance(NOW)
            val complete = loop.state.value
            assertNull(complete.threadBeats)
            val item = RevealedWorld(step.world, complete.revealed).items(chat).single() as Item.Narration
            assertEquals(beats, item.beats.toList())
        }
    }

    @Test
    fun aMarkedForwardPublishesTheCompleteRowAtTheFirstBeat() {
        val marked = Op.Narrate(beats, forwardedCount = ONE)
        val entries = listOf(Op.Enter(chat), marked, Op.Narrate(listOf("After")), Op.Lock("End", true))
        val episode = EpisodePack(pack.header, entries)
        val start = World.start(title, episode).copy(showActions = true)
        val forward = CheckedVm.run(episode, start)
        clock(episode).use { time ->
            val loop = time.director
            loop.focus(chat)
            loop.onStep(forward)
            time.advance(gap)
            val state = loop.state.value
            assertNull(state.threadBeats)
            val row = RevealedWorld(forward.world, state.revealed).items(chat).single() as Item.Narration
            assertEquals(ONE, row.forwardedCount)
            assertEquals(beats, row.beats.toList())
        }
    }

    @Test
    fun pauseAndLeavingStopBeatsAndInstantPlaybackUsesTheWholeHistoryRow() {
        clock().use { time ->
            val loop = time.director
            loop.focus(chat)
            loop.onStep(step)
            time.advance(gap)
            val prefix = loop.state.value.threadBeats
            assertEquals(beats.take(ONE), prefix?.released?.toList())
            loop.pause()
            loop.hurry()
            time.advance(gap)
            assertEquals(DirectorMode.PAUSED, loop.state.value.mode)
            assertEquals(prefix, loop.state.value.threadBeats)
            loop.resume()
            loop.focus(null)
            time.advance(gap)
            assertEquals(DirectorMode.WAITING_FOCUS, loop.state.value.mode)
            assertEquals(NONE, loop.state.value.revealed)
            loop.focus(chat)
            time.advance(gap)
            assertEquals(
                beats.dropLast(ONE),
                loop.state.value.threadBeats
                    ?.released
                    ?.toList(),
            )
        }
        clock().use { time ->
            val loop = time.director
            loop.setPace(Pace.INSTANT)
            loop.focus(chat)
            loop.onStep(step)
            time.advance(NOW)
            val state = loop.state.value
            assertNull(state.threadBeats)
            val items = RevealedWorld(step.world, state.revealed).items(chat)
            assertEquals(beats, (items.first() as Item.Narration).beats.toList())
            assertEquals(step.world.seq, state.revealed)
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val NOW = 0L
    }
}
