package studio.ui.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Test
import studio.engine.session.Intent
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.shell.advanceMinutes
import studio.ui.phone.shell.walkStoryMinutes
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class StoryMinutesTest {
    @Test
    fun midnightAndInterruptedHoldsDoNotRevealTheDestinationEarly() {
        val before = StoryInstant(BEFORE)
        val end = before + GAP
        val minutes = mutableListOf<StoryInstant>()
        VirtualDirector({ _, _ -> MutableStateFlow(before) }, { it }).use { clock ->
            val first = clock.scope.launch { advanceMinutes(before, end, WAIT) { minutes.add(it) } }
            clock.advance(HALF)
            first.cancel()
            val paused = minutes.last()
            clock.advance(WAIT)
            assertEquals(before + TWO, paused)
            assertEquals(paused, minutes.last())
            clock.scope.launch { advanceMinutes(paused, end, HALF) { minutes.add(it) } }
            clock.advanceUntilIdle()
            assertEquals(listOf("23:59", "00:00", "00:01"), minutes.map { it.clock.format() })
        }
    }

    @Test
    fun theSessionClockWalksThroughAnOrdinaryGapAndOnlyResetsForAnotherPlayback() {
        val first = StoryInstant(OPENING)
        val later = first + NORMAL_GAP
        val early = later + BACKTRACK
        clockEpisode(first, later, early).session().use { time ->
            val session = time.director
            val seen = mutableListOf<StoryInstant>()
            time.scope.launch { session.state.walkStoryMinutes(null, time.clock) { it?.let(seen::add) } }
            time.advanceUntilIdle()
            val notice =
                session.state.value.director.notices
                    .single()
            assertEquals(first, seen.last())
            session.intent(Intent.Unlock(notice))
            time.advance(NOW)
            assertEquals(first, seen.last())
            val revealing = session.state.value.director
            assertNull(revealing.silence)
            val remaining = assertNotNull(revealing.clockWaitUntilMs) - time.nowMs
            time.advance(remaining / TWO)
            val duringGap = seen.last()
            assertTrue(duringGap > first && duringGap < later)
            session.intent(Intent.Pause)
            time.advance(remaining)
            assertNull(session.state.value.director.clockWaitUntilMs)
            assertEquals(duringGap, seen.last())
            session.intent(Intent.Resume)
            time.advanceUntilIdle()
            assertEquals(later, seen.last())
            assertEquals(early, session.state.value.storyClock)
            assertTrue(seen.zipWithNext().all { (earlier, next) -> earlier <= next })
            session.intent(Intent.StartEpisode(session.state.value.episode.episode))
            time.advanceUntilIdle()
            assertEquals(first, seen.last())
        }
    }

    @Test
    fun anotherPhoneStartsAtItsOwnEarlierMinute() {
        val late = StoryInstant(OPENING) + NORMAL_GAP
        val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "other", "holder" to sender.value))
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("Later"), late),
                Op.Sys(turn, StoryInstant(OPENING)),
                Op.Say(sender, Body.Text("Other phone"), StoryInstant(OPENING)),
            )
        val program = NoticeProgram(ops, follow = true, opening = late)
        val first = PhoneTurns(PhoneId("first"), sender)
        val phones = mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(first))
        for ((pack, expected) in listOf(
            program.episode to late,
            program.episode.withTables(phones) to StoryInstant(OPENING),
        )) {
            program.session(pack).use { time ->
                val seen = mutableListOf<StoryInstant>()
                time.scope.launch { time.director.state.walkStoryMinutes(null, time.clock) { it?.let(seen::add) } }
                time.advanceUntilIdle()
                time.director.intent(
                    Intent.Unlock(
                        time.director.state.value.director.notices
                            .firstOrNull(),
                    ),
                )
                time.advanceUntilIdle()
                assertTrue(late in seen)
                assertEquals(expected, seen.last())
            }
        }
    }

    private fun clockEpisode(
        first: StoryInstant,
        later: StoryInstant,
        early: StoryInstant,
    ): NoticeProgram =
        NoticeProgram(
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("First"), first),
                Op.Say(sender, Body.Text("Later"), later),
                Op.Say(sender, Body.Text("Backdated"), early),
            ),
            follow = true,
            opening = first,
        )

    private companion object {
        const val NOW = 0L
        const val OPENING = 360L
        const val NORMAL_GAP = 41L
        const val BACKTRACK = -4L
        const val BEFORE = 1438L
        const val GAP = 4L
        const val WAIT = 800L
        const val HALF = 400L
        const val TWO = 2L
    }
}
