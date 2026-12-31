package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.WorldHash
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** He knows what he is asked and looks around in his phone. It is open where he left it, also after a dead phone. */
internal class OpenQuestionRestoreTest {
    private val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask))
    private val called = DirectorMode.WAITING_FOCUS to ONE_NOTICE
    private val open = DirectorMode.IDLE to NONE

    /** How the story stands, and how often it calls him. */
    private fun DirectorState.calls() = mode to notices.size

    /** He reads the last line, is asked, and goes somewhere else. */
    private fun roams(story: EpisodePack = pack) =
        ClockedLoop(story).also { v ->
            v.to(NOW_MS)
            v.rest(A_WHILE)
            assertEquals(open, v.screen.calls())
            v.now { focus(otherChat) }
            v.rest(A_WHILE)
            assertEquals(open, v.screen.calls(), "He roams, and nobody calls him back")
        }

    private fun again(
        saved: DirectorSnapshot,
        story: EpisodePack = pack,
        recap: Boolean = false,
    ) = ClockedLoop(story, saved, focus = otherChat, recap = recap)

    @Test
    fun aQuestionThatHeHasStoodBeforeIsOpenWhereHeLeftIt() {
        val alive = roams()
        var saved = alive.loop.snapshot()
        repeat(TWICE) { saved = again(saved).dies { rest(A_WHILE) } }
        // The recap lies over it, and the phone dies once more.
        saved = again(saved, recap = true).dies()
        val worlds =
            listOf(alive, again(saved)).map { v ->
                v.use {
                    assertEquals(open, v.screen.calls())
                    assertEquals<OpContext?>(otherChat, v.screen.focus)
                    assertNull(v.screen.deadline)
                    v.play(Input.Choose(QUESTION, NOW))
                    v.rest(A_WHILE)
                    WorldHash.of(v.world)
                }
            }
        assertEquals(worlds.first(), worlds.last())
    }

    /** The last line stood in one chat, and he is asked in another one. He has not been there, so he is called. */
    @Test
    fun aQuestionHeHasNotSeenStillCallsHim() {
        for (clock in listOf(seconds(null), seconds(FUSE_S))) {
            val story = ClockStory.pack(listOf(Op.Enter(otherChat), line("Well."), Op.Enter(chat), ask), clock)
            val saved =
                again(DirectorSnapshot(locked = false), story).dies {
                    rest(A_WHILE)
                    assertEquals(called, screen.calls())
                }
            // He may have wiped the notice away. That is no answer, and he has seen nothing.
            for (point in listOf(saved, saved.copy(notices = persistentListOf()))) {
                again(point, story).use { assertEquals(called, it.screen.calls()) }
            }
        }
    }

    /** He had seen it and went away, and the story asked again after a hint. It was calling him when the phone died. */
    @Test
    fun whoeverWasBeingCalledBackIsStillCalled() {
        for (clock in listOf(seconds(null), seconds(FUSE_S))) {
            val story = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), clock)
            val saved =
                roams(story).dies {
                    now { onStep(Step(world, persistentListOf(), Block.NeedsChoice(QUESTION))) }
                    assertEquals(called, screen.calls(), "The same question, asked once more")
                }
            again(saved, story).use { assertEquals(called, it.screen.calls()) }
        }
    }

    /** A save from before this was known says nothing about it, and he is called as he always was. */
    @Test
    fun anOldSaveCallsHimAsBefore() {
        val now = roams().dies()
        assertEquals(DirectorSnapshot.Clocks(QUESTION), now.clocks)
        again(now.copy(clocks = null)).use { v ->
            assertEquals(called, v.screen.calls())
            v.now { focus(chat) }
            assertEquals(open, v.screen.calls())
        }
    }

    /** What the save says of a question without a clock is no time, also when an update has given it one. */
    @Test
    fun aClockThatAnUpdateBringsBeginsAtItsBeginning() {
        val saved = roams().dies()
        val story = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))
        again(saved, story).use { v ->
            assertEquals(open, v.screen.calls())
            assertEquals(FUSE, v.screen.deadline?.remainingMs)
            assertEquals(emptyList(), v.expiries)
        }
    }

    /** The timeout led nowhere, and the question waits from then on. He has seen it all the same. */
    @Test
    fun aQuestionThatLostItsClockIsStillKnown() {
        val story = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))
        val saved =
            ClockedLoop(story).asked().dies {
                now { setTimePolicy(TimePolicy.Untimed) }
                now { forgetClock() }
                now { focus(otherChat) }
            }
        assertEquals(DirectorSnapshot.Clocks(QUESTION), saved.clocks)
    }

    /** The whole way: a real save on the disk, the library, and the next session. */
    @Test
    fun theLibraryChangesNothingAboutAnOpenQuestion() {
        val source = SamplePacks { _, _ -> ClockStory.title to pack }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            var session = rig.open()
            listOf(Intent.Unlock(), Intent.Focus(chat)).forEach(session::intent)
            rig.time.advance(A_WHILE)
            session.intent(Intent.Focus(otherChat))
            rig.time.advance(A_WHILE)
            val before = session.state.value.director
            assertEquals(open, before.calls())
            rig.close(session)
            session = rig.open()
            rig.time.advance(A_WHILE)
            val after = session.state.value.director
            assertEquals(before.calls() to before.focus, after.calls() to after.focus)
            rig.close(session)
        }
    }

    private companion object {
        const val TWICE = 2
        const val ONE_NOTICE = 1
        const val NONE = 0
        const val NOW_MS = 0L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val A_WHILE = 3_000L
    }
}
