package studio.apps.calls

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The room on a real session: a ring from the pack, a hand on the control, and what the journal says afterwards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallsPluginTest {
    private val story = CallTale()
    private val line = story.line
    private val me = story.me

    @Test
    fun answeringAPlainRingIsNoDecisionAndPutsTheCallInFront() =
        story.ringing(asks = false) { session ->
            tap("Decline")
            assertIs<CallState.Ringing>(session.state.value.call)
            tap("Answer")
            assertEquals(emptyList(), session.answers())
            assertEquals(OpContext.InThread(line.id), session.state.value.director.focus)
        }

    @Test
    fun answeringAChoiceSendsItOnceAndPutsTheCallInFront() =
        story.ringing(asks = true) { session ->
            tap("Answer")
            assertEquals(OpContext.InThread(line.id), session.state.value.director.focus)
            tap("Answer")
            assertEquals(listOf("Yes"), session.answers())
        }

    @Test
    fun decliningSendsTheOtherOptionAndLeavesThePhoneWhereItWas() =
        story.ringing(asks = true) { session ->
            val before = session.state.value.director.focus
            tap("Decline")
            assertEquals(listOf("No"), session.answers())
            assertEquals(before, session.state.value.director.focus)
        }

    /** The phone was just being put away. His tap decides nothing then, and the next one counts. */
    @Test
    fun aTapThatTheStoryDoesNotTakeLeavesTheRingInHisHand() =
        story.ringing(asks = true) { session ->
            session.intent(Intent.Pause)
            pass(AWAKE_MS)
            tap("Answer")
            assertEquals(emptyList(), session.answers())
            session.intent(Intent.Resume)
            pass(AWAKE_MS)
            tap("Answer")
            assertEquals(listOf("Yes"), session.answers())
        }

    /** Nothing lies between the two rings. What he did with the first one must not hold the second. */
    @Test
    fun whomHeDeclinesMayRingAgainAtOnce() =
        CallTale(again = true).ringing(asks = true) { session ->
            tap("Decline")
            until { session.answers().isNotEmpty() }
            until { shows("Answer") }
            pass(AWAKE_MS)
            assertIs<CallState.Ringing>(session.state.value.call)
            tap("Answer")
            assertIs<CallState.Connected>(session.state.value.call)
        }

    /** The first word of the call is his. It is asked when he has taken it, and not by the ring. */
    @Test
    fun whoeverPicksUpIsAskedWhatHeSays() =
        story.ringing(asks = true, sheet = CallTale.Sheet.OnTheLine) { session ->
            tap("Answer")
            assertIs<CallState.Connected>(session.state.value.call)
            assertEquals(emptyList(), session.answers())
            tap("Yes")
            assertEquals(listOf("Yes"), session.answers())
            until { shows(CallTale.HERS.first()) }
        }

    /** The room is over the lock screen as well, and a hand on it is felt. */
    @Test
    fun aPhoneThatLiesLockedIsAnsweredLikeEveryOther() {
        for (asks in listOf(false, true)) {
            story.ringing(asks, locked = true) { session ->
                tap("Answer")
                assertIs<CallState.Connected>(session.state.value.call)
                until { shows(CallTale.HERS.first()) }
                assertTrue(session.state.value.director.locked)
            }
        }
    }

    /** The sheet in the chat decides. The button on the ring says that it cannot. */
    @Test
    fun aRingWithAnOrdinarySheetIsNotTakenByHand() =
        story.ringing(asks = true, sheet = CallTale.Sheet.InTheChat) { session ->
            val before = session.state.value.director.focus
            tap("Answer")
            assertIs<CallState.Ringing>(session.state.value.call)
            assertEquals(before, session.state.value.director.focus)
        }

    @Test
    fun aCallOfWhichOnlyTheLengthIsToldIsTakenByHisHandToo() =
        story.ringing(asks = false, words = false) { session ->
            pass(A_WHILE_MS)
            assertIs<CallState.Ringing>(session.state.value.call)
            tap("Answer")
            assertIs<CallState.Connected>(session.state.value.call)
            until { session.state.value.call == CallState.Idle }
        }

    @Test
    fun aRingThatDoesNotWaitEndsByItselfOrWithoutAClockByHisHand() {
        story.ringing(asks = true, RINGS_SEC) { session ->
            assertTrue(shows(CLOCK))
            assertFalse(shows(PASS))
            until { session.answers().isNotEmpty() }
            assertEquals(listOf("No"), session.answers())
        }
        story.ringing(asks = true, RINGS_SEC) { session ->
            session.setTimePolicy(TimePolicy.Untimed)
            until { shows(PASS) }
            assertFalse(shows(CLOCK))
            pass(A_WHILE_MS)
            assertEquals(emptyList(), session.answers())
            tap(PASS)
            assertEquals(listOf("No"), session.answers())
        }
    }

    @Test
    fun aCallFromItsFirstWordToTheLastLeavesHimWhereHeWasAndItsWordsNowhere() =
        story.ringing(asks = true) { session ->
            val before = session.state.value.director.focus
            tap("Answer")
            until { shows(TAP) }
            assertFalse(shows(CallTale.HERS.first()))
            tap(EARLIER)
            for (word in CallTale.HERS) assertTrue(shows(word), word)
            val line = "$TAP, ${CallTale.MINE}"
            repeat(TWICE) { tap(line) }
            assertEquals(listOf("Yes", CallTale.MINE), session.answers())
            until { shows("Call ended · 0:20") }
            assertTrue(shows(CallTale.HERS.first()))
            until { session.state.value.call == CallState.Idle }
            assertEquals(before, session.state.value.director.focus)
            pass(AWAKE_MS)
            for (word in CallTale.HERS + CallTale.MINE + CallTale.BYE) assertFalse(shows(word), word)
        }

    /** Somebody on the line asks him to look at something. The room has to say how he gets there. */
    @Test
    fun aQuestionForAToolIsNoDeadEnd() {
        val tale = CallTale(tool = "FILM")
        tale.ringing(asks = true, sheet = CallTale.Sheet.AtTheEnd) { session ->
            tap("Answer")
            until { shows(TAP) }
            pass(AWAKE_MS)
            assertFalse(shows("FILM"), "Nothing is asked yet")
            tap("$TAP, ${CallTale.MINE}")
            until { session.state.value.interaction != null }
            pass(AWAKE_MS)
            assertTrue(shows(CallTale.ASKS))
            repeat(TWICE) { tap("FILM") }
            assertEquals(TWICE, tale.gone, "It is no answer, so he may go again")
            assertEquals(listOf(CallTale.MINE), session.answers())
        }
    }

    /** Neither a tool nor a list to choose from: the room itself has no key for it, and must send him to the phone. */
    @Test
    fun aQuestionWithoutAListIsNoDeadEndEither() {
        val tale = CallTale(choices = emptyList())
        tale.ringing(asks = true, sheet = CallTale.Sheet.AtTheEnd) { session ->
            tap("Answer")
            until { shows(TAP) }
            pass(AWAKE_MS)
            tap("$TAP, ${CallTale.MINE}")
            until { session.state.value.interaction != null }
            pass(AWAKE_MS)
            assertTrue(shows(CallTale.ASKS))
            tap("Take a look")
            assertEquals(ONCE, tale.gone)
        }
    }

    @Test
    fun whoeverNeedsMoreTimeHasALineThreeTimesAsLong() {
        val times =
            listOf(TimePolicy.Standard, TimePolicy.Extended).map { policy ->
                var stays = NOTHING
                story.ringing(asks = false) { session ->
                    session.setTimePolicy(policy)
                    tap("Answer")
                    until { shows(CallTale.HERS.first()) }
                    until { shows(CallTale.HERS[SECOND]) }
                    stays = until { shows(CallTale.HERS.last()) }
                }
                stays
            }
        val (usual, extended) = times
        assertTrue(extended - usual * ALLOWANCE in -NEAR_MS..NEAR_MS, "$times")
    }

    @Test
    fun withoutAClockNothingGoesBeforeHeTaps() =
        story.ringing(asks = false) { session ->
            session.setTimePolicy(TimePolicy.Untimed)
            tap("Answer")
            for (word in CallTale.HERS) {
                until { shows(word) }
                pass(A_WHILE_MS)
                assertTrue(shows(word), word)
                assertFalse(shows(TAP))
                tap("Go on")
            }
            until { shows(TAP) }
            tap("$TAP, ${CallTale.MINE}")
            pass(A_WHILE_MS)
            assertFalse(shows(CallTale.BYE))
            tap("Go on")
            until { shows(CallTale.BYE) }
            pass(A_WHILE_MS)
            assertIs<CallState.Connected>(session.state.value.call)
            tap("Go on")
            until { session.state.value.call == CallState.Idle }
        }

    private companion object {
        const val TAP = "Tap to say"
        const val CLOCK = "There is a clock here"
        const val PASS = "Let it pass"
        const val RINGS_SEC = 8
        const val EARLIER = "What was said before"
        const val AWAKE_MS = 480L
        const val A_WHILE_MS = 9_600L
        const val NEAR_MS = 200L
        const val NOTHING = 0L
        const val ALLOWANCE = 3
        const val SECOND = 1
        const val ONCE = 1
        const val TWICE = 2
    }

    private fun TitleSession.answers(): List<String> {
        val chats =
            story.title.cast.threads
                .flatMap { state.value.view.items(OpContext.InThread(it.id)) }
        return chats.filterIsInstance<Item.Bubble>().filter { it.from == me.id }.map {
            assertIs<Body.Text>(
                it.body,
            ).text
        }
    }
}
