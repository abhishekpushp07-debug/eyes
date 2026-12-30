package studio.engine

import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A photo, a room or the bench lies over the whole phone while a question with eight seconds comes into the chat behind it. */
internal class CoveredQuestionTest {
    private val pack =
        ClockStory.pack(
            listOf(Op.Enter(ClockStory.chat), ClockStory.line("Tell me."), ClockStory.ask),
            ClockStory.seconds(FUSE_S),
        )
    private val expired = listOf<Input>(Input.Timeout(ClockStory.QUESTION, ClockStory.LATE))

    private fun phone(play: ClockedSession.() -> Unit) =
        ClockStory.session(pack).use { v ->
            v.now(Intent.Unlock(), Intent.Focus(ClockStory.chat))
            v.play()
        }

    private fun ClockedSession.untilAsked() {
        var waited = 0
        while (screen.revealed < FIRST_LINE || screen.deadline == null) {
            advance(TICK)
            check(waited++ < A_MINUTE) { "Nobody asked" }
        }
    }

    /** The story goes on behind the page, and he finds the question with all its time. */
    @Test
    fun nobodyLosesAQuestionThatHeHasNotSeen() =
        phone {
            now(Intent.Covered(true))
            advance(A_MINUTE.toLong())
            assertEquals(FIRST_LINE, screen.revealed)
            assertNull(screen.deadline)
            assertEquals(emptyList(), inputs)
            now(Intent.Covered(false))
            assertEquals(FUSE_MS to FUSE_MS, screen.deadline?.run { totalMs to remainingMs })
            advance(FUSE_MS - TICK)
            assertEquals(emptyList(), inputs)
            advance(TICK)
            assertEquals(expired, inputs)
        }

    /** He has seen it and looks at a picture before he answers. That is his time. */
    @Test
    fun whoHasSeenItCannotStopItWithAPicture() =
        phone {
            untilAsked()
            now(Intent.Covered(true))
            advance(FUSE_MS)
            assertEquals(expired, inputs)
        }

    /** The page comes and goes twice in the middle of a wait. No row is lost and none comes earlier. */
    @Test
    fun aPageChangesNoOtherWait() {
        fun rows(turns: Int): List<Long> =
            ClockStory.session(pack).use { v ->
                v.now(Intent.Unlock(), Intent.Focus(ClockStory.chat))
                repeat(turns) {
                    v.now(Intent.Covered(it % 2 == 0))
                    v.advance(SHORT)
                }
                v.advance(A_MINUTE.toLong() - turns * SHORT)
                v.timeline().distinctBy { it.state.director.revealed }.map { it.atMs }
            }
        assertEquals(rows(turns = 0), rows(turns = 4))
    }

    private companion object {
        const val FUSE_S = 8
        const val FUSE_MS = 8_000L
        const val TICK = 10L
        const val SHORT = 130L
        const val FIRST_LINE = 1
        const val A_MINUTE = 60_000
    }
}
