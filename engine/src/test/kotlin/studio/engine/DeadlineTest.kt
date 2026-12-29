package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.ClockStory.LATE
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.session
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.Recap
import studio.engine.director.Receipt
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a player gets from a question that runs out: the whole session, to the millisecond. */
internal class DeadlineTest {
    private val choose = Input.Choose(QUESTION, NOW)
    private val expired = listOf<Input>(Input.Timeout(QUESTION, LATE))
    private val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))

    @Test
    fun eightSecondsRunOutAtEightThousandAndNotBefore() {
        asking().use { v ->
            assertEquals(TimePolicy.Deadline(QUESTION, FUSE, FUSE, null, FUSE), v.screen.deadline)
            v.advance(FUSE - TICK)
            assertEquals(emptyList(), v.inputs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
            assertTrue(ClockStory.flags[LATE] in v.director.world.flags)
            assertNull(v.screen.deadline)
            v.advanceUntilIdle()
            assertEquals(expired, v.inputs)
            assertEquals(SessionStatus.EPISODE_ENDED, v.director.state.value.status)
            val replay = Replayer.replay(pack, World.start(ClockStory.title, pack), v.director.journal)
            val world = assertIs<ReplayResult.Finished>(replay).step.world
            assertEquals(WorldHash.of(world), WorldHash.of(v.director.world))
        }
    }

    @Test
    fun anAnswerInItsLastMillisecondCountsAndTheClockIsGone() {
        asking().use { v ->
            v.advance(FUSE - TICK)
            v.now(Intent.Play(choose))
            assertEquals(listOf<Input>(choose), v.inputs)
            assertNull(v.screen.deadline)
            v.advanceUntilIdle()
            assertEquals(listOf<Input>(choose), v.inputs)
        }
    }

    @Test
    fun theTimeWinsAnExactTieWhicheverComesFirst() {
        for (mounted in listOf(false, true)) {
            waiting().use { v ->
                var accepted: Boolean? = null
                // Queued before the question appears, so that the thumb falls before the timer in the same millisecond.
                v.after(FUSE) {
                    val frame = v.director.state.value
                    assertEquals(emptyList(), v.inputs)
                    if (mounted) v.director.playFrom(frame, choose) { ok, _ -> accepted = ok }
                    if (!mounted) v.director.intent(Intent.Play(choose))
                }
                v.now(Intent.Unlock(), Intent.Focus(chat))
                v.advance(FUSE)
                assertEquals(expired, v.inputs)
                assertEquals(false.takeIf { mounted }, accepted)
            }
        }
        asking().use { v ->
            v.after(FUSE) { v.director.intent(Intent.Play(choose)) }
            v.advance(FUSE)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun tenMinutesInTheBackgroundLeaveFiveSeconds() {
        asking().use { v ->
            v.advance(SPENT)
            v.now(Intent.Pause)
            assertEquals(LEFT, v.screen.deadline?.remainingMs)
            v.advance(AWAY)
            v.now(Intent.Resume)
            v.advance(LEFT - TICK)
            assertEquals(emptyList(), v.inputs)
            val back = SPENT + AWAY
            val shown = listOf(FUSE to FUSE, LEFT to null, LEFT to back + LEFT)
            assertEquals(shown, v.deadlines().map { it.remainingMs to it.untilMs })
            assertTrue(v.deadlines().all { it.totalMs == FUSE })
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    /** After hours away he reads first what has happened, and the question stands behind it. */
    @Test
    fun nothingRunsOutBehindTheRecap() {
        asking().use { v ->
            v.advance(SPENT)
            v.now(Intent.Pause)
            v.advance(Recap.RETURN_AFTER_MS + TICK)
            v.now(Intent.Resume)
            assertNotNull(v.screen.recap)
            v.advance(AWAY)
            assertEquals(LEFT to null, v.screen.deadline?.run { remainingMs to untilMs })
            assertEquals(emptyList(), v.inputs)
            v.now(Intent.DismissRecap(v.director.state.value.playback))
            v.advance(LEFT - TICK)
            assertEquals(emptyList(), v.inputs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun everyKindOfAnswerIsTooLateInTheSameMillisecond() {
        val target = Target.Thread(chat.id)
        val kinds =
            listOf(choose, Input.Present(QUESTION, PinId("P01")), Input.Submit(QUESTION, target), Input.Act(target))
        for (input in kinds) {
            asking().use { v ->
                v.after(FUSE) { v.director.intent(Intent.Play(input)) }
                v.advance(FUSE)
                val said = v.timeline().mapNotNull { it.state.lastRejection?.message }
                assertEquals(setOf("Time has run out"), said.toSet(), "$input")
                assertEquals(expired, v.inputs)
            }
        }
    }

    @Test
    fun aClockPausedTwiceStaysPausedAndIsNeverSpentTwice() {
        asking().use { v ->
            v.advance(SPENT)
            v.now(Intent.Pause)
            v.advance(SPENT)
            v.now(Intent.Pause, Intent.Resume, Intent.Resume, Intent.Pause)
            v.advance(AWAY)
            assertEquals(LEFT, v.screen.deadline?.remainingMs)
            assertNull(v.screen.deadline?.untilMs)
            v.now(Intent.Resume)
            v.advance(LEFT - TICK)
            assertEquals(emptyList(), v.inputs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun receiptsAndPresenceThatFireMeanwhileCostNothing() {
        answered().use { v ->
            val before = v.screen
            assertEquals(MINUTE, before.deadline?.remainingMs)
            v.advance(MINUTE - TICK)
            assertEquals(Receipt.SENT to true, before.receipts[before.revealed] to before.presence.isNotEmpty())
            assertEquals(
                Receipt.DELIVERED to false,
                v.screen.receipts[before.revealed] to v.screen.presence.isNotEmpty(),
            )
            assertEquals(listOf(before.deadline), v.deadlines())
            assertEquals(listOf<Input>(Input.Send), v.inputs)
            v.advance(TICK)
            assertEquals(listOf(Input.Send) + expired, v.inputs)
        }
    }

    @Test
    fun aPhoneThatWakesUpLateTakesNoTimeAndGivesNoneAway() {
        answered(lateMs = SPENT).use { v ->
            // Receipts and presence wake it three times on the way. Only the last wake-up can come late.
            v.advance(MINUTE + SPENT - TICK)
            assertEquals(listOf<Input>(Input.Send), v.inputs)
            v.advance(TICK)
            assertEquals(listOf(Input.Send) + expired, v.inputs)
        }
    }

    @Test
    fun aQuestionHeHasNotSeenKeepsItsTimeAndLookingAwayDoesNotStopIt() {
        waiting().use { v ->
            v.now(Intent.Unlock(), Intent.Focus(otherChat))
            v.advance(AWAY)
            assertEquals(DirectorMode.WAITING_FOCUS, v.screen.mode)
            assertNull(v.screen.deadline)
            v.now(Intent.Focus(chat))
            assertEquals(FUSE, v.screen.deadline?.remainingMs)
            v.advance(SPENT)
            v.now(Intent.Focus(otherChat))
            v.advance(LEFT - TICK)
            v.now(Intent.Focus(chat))
            assertEquals(emptyList(), v.inputs)
            assertEquals(FUSE, v.deadlines().single().remainingMs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    @Test
    fun aHintOnAFullScreenSheetDoesNotStopTheClock() {
        asking().use { v ->
            v.advance(SPENT)
            // A sheet takes the focus from the chat. The hint makes the story wait for the chat again.
            v.now(Intent.Focus(null), Intent.Play(Input.Hint(QUESTION)))
            assertEquals(DirectorMode.WAITING_FOCUS, v.screen.mode)
            v.advance(LEFT - TICK)
            assertEquals(listOf<Input>(Input.Hint(QUESTION)), v.inputs)
            assertEquals(FUSE, v.deadlines().single().remainingMs)
            v.advance(TICK)
            assertEquals(listOf(Input.Hint(QUESTION)) + expired, v.inputs)
        }
    }

    @Test
    fun aTimeoutThatLeadsNowhereLeavesTheQuestionToThePlayer() {
        val broken = ClockStory.pack(listOf(Op.Enter(chat), ask), seconds(FUSE_S, onTimeout = LATE.inc()))
        asking(broken).use { v ->
            v.advance(FUSE)
            assertNotNull(v.director.state.value.lastRejection)
            assertEquals(emptyList(), v.inputs)
            assertNull(v.screen.deadline)
            v.advance(AWAY)
            v.now(Intent.Play(choose))
            assertEquals(listOf<Input>(choose), v.inputs)
        }
    }

    @Test
    fun theMinuteTheBinderNamedReachesTheScreen() {
        val six = ClockStory.clock("06:00")
        val named = JsonObject(seconds(FUSE_S) + ("closesAt" to JsonPrimitive(six.epochMinute)))
        asking(ClockStory.pack(listOf(Op.Enter(chat), ask), named)).use { v ->
            assertEquals(six, v.screen.deadline?.closesAt)
        }
    }

    @Test
    fun aQuestionWithoutADeadlineWaitsForEver() {
        asking(ClockStory.pack(listOf(Op.Enter(chat), ask), seconds(null))).use { v ->
            v.advance(AWAY)
            assertEquals(emptyList(), v.inputs)
            assertEquals(emptyList(), v.deadlines())
        }
    }

    /** At the usual pace: his answer has just been sent, with receipts under it, and a minute to decide. */
    private fun answered(lateMs: Long = 0L): ClockedSession {
        val mine = Op.Say(ClockStory.me, Body.Text("Ok"))
        val story = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), mine, ask), seconds(MINUTE_S))
        return session(story, lateMs).also { v ->
            v.now(Intent.Unlock(), Intent.Focus(chat))
            while (v.screen.ready == null) v.advance(SPENT)
            v.now(Intent.Play(Input.Send))
        }
    }

    private fun waiting(story: EpisodePack = pack): ClockedSession =
        session(story).also { it.now(Intent.SetPace(Pace.INSTANT)) }

    /** The question stands in front of the player at millisecond zero. */
    private fun asking(story: EpisodePack = pack): ClockedSession =
        waiting(story).also { it.now(Intent.Unlock(), Intent.Focus(chat)) }

    private companion object {
        const val TICK = 1L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val SPENT = 3_000L
        const val LEFT = 5_000L
        const val AWAY = 600_000L
        const val MINUTE_S = 60
        const val MINUTE = 60_000L
    }
}
