package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.call
import studio.engine.session.callLine
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.phone.call.LocalCallSlot
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A call over whatever is open, on a real phone with a real session. Only the room itself is a stand-in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CallLayerTest {
    private val chat = NoticePlayback.chat
    private val jo = NoticePlayback.sender
    private val line = joLine
    private val ring = Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Jo Carter")))
    private val dial = Op.Sys(SysEvent("call.dialing", mapOf("kind" to "voice", "who" to "Jo Carter")))
    private val end = Op.Sys(SysEvent("call.ended", mapOf("who" to "Jo Carter", "dur" to "0 min 20 sec")))
    private val words = listOf(Op.Enter(line), Op.Say(jo, Body.Text("At last.")), Op.Say(jo, Body.Text("Listen.")), end)
    private val later = listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Good night")))
    private val roomOverChat = listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), ring) + words + later

    @Test
    fun aCallStandsOverTheChatAndLeavesItAsItWas() =
        withCall(roomOverChat) {
            untilCall()
            val route = state.viewState
            assertEquals(listOf(CALL_ROOM), shown())
            owner.intent(Intent.Focus(line))
            settle()
            assertIs<CallState.Connected>(state.call)
            assertEquals(listOf(CALL_ROOM), shown())
            until { state.call == CallState.Idle }
            settle()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertEquals(chat, state.director.focus)
            assertEquals(route.openThread to route.route, state.viewState.run { openThread to this.route })
        }

    @Test
    fun aRingThatIsMadeSmallGoesOnAndIsNotAnsweredByATapOnIt() =
        withCall(roomOverChat) {
            untilCall()
            val before = story()
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertIs<CallState.Ringing>(state.call)
            assertEquals(before, story())
            assertFalse(looks.last())
            assertTrue("Jo Carter" in view.shellText())
            assertFalse(view.shellNodes().any { it.noticeDescription().orEmpty().startsWith("Your turn") })
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            assertIs<CallState.Ringing>(state.call)
            assertEquals(before, story())
        }

    @Test
    fun nobodySpeaksToAnEmptyRoom() =
        withCall(roomOverChat) {
            untilCall()
            owner.intent(Intent.Focus(line))
            settle()
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertEquals(chat, state.director.focus)
            pass(A_MINUTE_MS)
            val said = state.director.revealed
            pass(A_MINUTE_MS)
            assertEquals(said, state.director.revealed)
            assertIs<CallState.Connected>(state.call)
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            until { state.call == CallState.Idle }
            settle()
            assertEquals(listOf(OPEN_CHAT), shown())
        }

    /** The phone underneath wakes up and reports its own page. That must not pull him off the line. */
    @Test
    fun aPhoneThatWasPutAwayComesBackToTheCall() =
        withCall(roomOverChat) {
            untilCall()
            owner.intent(Intent.Focus(line))
            settle()
            activity.pause().stop()
            settle()
            activity.start().resume()
            settle()
            assertEquals(line, state.director.focus)
            assertEquals(listOf(CALL_ROOM), shown())
        }

    @Test
    fun afterSixRingsItGivesUpTheScreenAndComesBackOnlyWithATap() =
        withCall(roomOverChat) {
            untilCall()
            until { state.director.nudge?.context == line }
            settle()
            assertEquals(listOf(OPEN_CHAT), shown())
            tapChip()
            pass(A_MINUTE_MS)
            assertEquals(listOf(CALL_ROOM), shown())
        }

    @Test
    fun aRingOverTheLockScreenLeavesItLocked() =
        withCall(listOf(Op.Enter(chat), ring) + words + later, locked = true) {
            untilCall()
            assertTrue(state.director.locked)
            assertEquals(listOf(CALL_ROOM), shown())
            press()
            assertEquals(emptyList(), shown())
            assertTrue(state.director.locked)
            assertIs<CallState.Ringing>(state.call)
        }

    @Test
    fun aRingWithAQuestionLiesOverItAndBackAnswersNothing() =
        withCall(listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), ring, Op.Ask(FIRST)) + words + later) {
            untilCall()
            until { state.interaction != null }
            settle()
            val before = story()
            assertEquals(listOf(CALL_ROOM), shown())
            assertFalse(QUESTION in view.shellText())
            press()
            assertFalse(CALL_ROOM in view.shellText())
            assertEquals(before, story())
            assertIs<CallState.Ringing>(state.call)
            assertTrue(state.interaction != null)
        }

    @Test
    fun aBannerFallsOverACallAndWhoFollowsItLeavesTheCall() {
        val group = NoticePlayback.group
        val aside = listOf(Op.Enter(group), Op.Say(jo, Body.Text(ASIDE)), Op.Enter(line), Op.Say(jo, Body.Text("So.")))
        val talk = listOf(Op.Enter(line), Op.Say(jo, Body.Text("At last."))) + aside + end + later
        withCall(listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), ring) + talk) {
            untilCall()
            owner.intent(Intent.Focus(line))
            val banner = { view.shellNodes().firstOrNull { ASIDE in it.noticeDescription().orEmpty() } }
            until { banner() != null }
            assertEquals(listOf(CALL_ROOM), shown())
            assertEquals(
                true,
                banner()
                    ?.config
                    ?.get(SemanticsActions.OnClick)
                    ?.action
                    ?.invoke(),
            )
            settle()
            assertEquals(emptyList(), shown())
            assertEquals(group.id, state.viewState.openThread)
            assertIs<CallState.Connected>(state.call)
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
        }
    }

    /** The story waits for him to call. After a while a chip says so, and it is one way to do it. */
    @Test
    fun aCallThatHeHasToPlaceStandsInTheChip() =
        waiting {
            assertNull(chip(PLACE))
            until { state.director.nudge?.context == line }
            settle()
            tapChip(PLACE)
            assertEquals(listOf(CALL_ROOM), shown())
            until { state.call is CallState.Connected }
            until { state.call == CallState.Idle }
            settle()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertNull(chip(CALL_BUTTON), "The story waits for no call any more")
        }

    /** The other way is the button of a page, and it needs no hint. The same button leads back to the call. */
    @Test
    fun aPageCanPlaceTheCallThatTheStoryWaitsFor() =
        waiting {
            tapChip(CALL_BUTTON)
            assertEquals(listOf(CALL_ROOM), shown())
            assertTrue(state.call != CallState.Idle)
            until { state.call is CallState.Connected }
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            tapChip(CALL_BUTTON)
            assertEquals(listOf(CALL_ROOM), shown())
            assertEquals(line, state.director.focus)
        }

    /** The story calls for him, and the other end picks up. The phone is in his hand, so nothing asks him to come. */
    @Test
    fun whoeverCallsIsThereWhenTheOtherEndPicksUp() =
        withCall(listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), dial) + words + later) {
            until { state.call is CallState.Connected }
            settle()
            assertEquals(listOf(CALL_ROOM), shown())
            assertEquals(line, state.director.focus)
            until { state.call == CallState.Idle }
        }

    /** He put the call away while it rang at the other end. She waits with her first word until he is back. */
    @Test
    fun aCallHeMadeSmallWaitsForHimWhenTheOtherEndPicksUp() =
        withCall(listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), dial) + words + later) {
            until { state.call is CallState.Dialing }
            settle()
            press()
            pass(A_MINUTE_MS)
            assertIs<CallState.Dialing>(state.call)
            assertEquals(listOf(OPEN_CHAT), shown())
            tapChip()
            until { state.call is CallState.Connected }
            assertEquals(listOf(CALL_ROOM), shown())
        }

    private fun waiting(play: CallScene.() -> Unit) {
        val ops = listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Call me")), dial) + words + later
        val hand = mapOf("stage.${ops.indexOf(dial)}" to JsonObject(mapOf("hand" to JsonPrimitive("call"))))
        withCall(ops, direction = hand) {
            until { state.callLine == line }
            settle()
            assertEquals(CallState.Idle, state.call)
            play()
        }
    }

    @Test
    fun aTitleWithoutTheRoomKeepsItsPhone() =
        withCall(roomOverChat, around = { CompositionLocalProvider(LocalCallSlot provides null, content = it) }) {
            pass(A_MINUTE_MS)
            assertEquals(listOf(OPEN_CHAT), shown())
            assertNull(chip())
        }

    private companion object {
        const val QUESTION = "Wait"
        const val ASIDE = "Look at this"
        const val PLACE = "Call Jo Carter"
        const val FIRST = 0
    }
}
