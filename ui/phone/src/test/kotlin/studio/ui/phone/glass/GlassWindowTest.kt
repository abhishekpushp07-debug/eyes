package studio.ui.phone.glass

import android.view.View
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.call
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.A_MINUTE_MS
import studio.ui.phone.CALL_ROOM
import studio.ui.phone.CallScene
import studio.ui.phone.NoticePlayback
import studio.ui.phone.OPEN_CHAT
import studio.ui.phone.joLine
import studio.ui.phone.withCall
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A photo, a paper or a room is a window of its own. No call can be drawn over it, so it steps aside for one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class GlassWindowTest {
    private val jo = NoticePlayback.sender
    private val hello = listOf(Op.Enter(NoticePlayback.chat), Op.Say(jo, Body.Text("Look at this")))
    private val ring = Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Jo Carter")))
    private val end = Op.Sys(SysEvent("call.ended", mapOf("who" to "Jo Carter", "dur" to "0 min 20 sec")))
    private val talk = listOf(Op.Enter(joLine), Op.Say(jo, Body.Text("At last.")), end)
    private var open by mutableStateOf(false)
    private var over by mutableStateOf(false)
    private var births = 0
    private var life: Lifecycle? = null
    private val paper get() = ShadowDialog.getLatestDialog()
    private val inFront get() = paper.isShowing && paper.window?.decorView?.visibility == View.VISIBLE

    @Test
    fun itStepsAsideForACallAndIsThereAgainAsItWas() =
        withPaper(hello + ring + talk + hello) {
            assertTrue(inFront)
            untilCall()
            assertFalse(inFront, "The paper lies over the call")
            assertEquals(listOf(CALL_ROOM), shown())
            owner.intent(Intent.Focus(joLine))
            settle()
            assertIs<CallState.Connected>(state.call)
            assertFalse(inFront)
            until { state.call == CallState.Idle }
            settle()
            assertTrue(inFront, "The paper is gone after the call")
            assertEquals(ONCE, births, "It is not the paper he left")
        }

    /** He makes the call small, and what he looked at is there again. */
    @Test
    fun itComesBackWhenTheCallIsMadeSmall() =
        withPaper(hello + ring + talk) {
            untilCall()
            press()
            assertTrue(inFront)
            assertEquals(listOf(OPEN_CHAT), shown())
            assertIs<CallState.Ringing>(state.call)
        }

    /** What he has never seen has not begun. What he has seen goes on, whatever he looks at meanwhile. */
    @Test
    fun aQuestionBehindItKeepsItsTimeUntilHeHasSeenIt() {
        val clock = mapOf("deadline" to JsonPrimitive(FUSE_S), "onTimeout" to JsonPrimitive(FIRST))
        withPaper(hello + Op.Ask(FIRST) + hello, mapOf("choice.${hello.size}" to JsonObject(clock))) {
            until { state.interaction != null }
            pass(A_MINUTE_MS)
            assertNotNull(state.interaction)
            assertNull(state.director.deadline)
            open = false
            settle()
            val left = assertNotNull(state.director.deadline).totalMs
            open = true
            settle()
            pass(left)
            assertNull(state.interaction, "A paper stops a clock that he has seen")
        }
    }

    /** A picture over a paper. Both make room for the call, and whoever puts the picture away still has the paper before him. */
    @Test
    fun twoPagesStepAsideTogetherAndTheLowerOneStillCoversThePhone() {
        val before = hello + ring + talk + hello
        val clock = mapOf("deadline" to JsonPrimitive(FUSE_S), "onTimeout" to JsonPrimitive(FIRST))
        withPaper(before + Op.Ask(FIRST) + hello, mapOf("choice.${before.size}" to JsonObject(clock))) {
            over = true
            settle()
            val pages = ShadowDialog.getShownDialogs().toList()
            val seen = { pages.map { it.isShowing && it.window?.decorView?.visibility == View.VISIBLE } }
            assertEquals(listOf(true, true), seen())
            untilCall()
            assertEquals(listOf(false, false), seen())
            owner.intent(Intent.Focus(joLine))
            settle()
            until { state.call == CallState.Idle }
            settle()
            assertEquals(listOf(true, true), seen())
            over = false
            settle()
            until { state.interaction != null }
            pass(A_MINUTE_MS)
            assertNull(state.director.deadline, "The paper still lies over the question")
            open = false
            settle()
            assertNotNull(state.director.deadline)
        }
    }

    /** Two pages, one over the other. The question behind both of them keeps its time as well. */
    @Test
    fun aQuestionBehindTwoPagesKeepsItsTime() {
        val clock = mapOf("deadline" to JsonPrimitive(FUSE_S), "onTimeout" to JsonPrimitive(FIRST))
        withPaper(hello + Op.Ask(FIRST) + hello, mapOf("choice.${hello.size}" to JsonObject(clock))) {
            over = true
            settle()
            until { state.interaction != null }
            pass(A_MINUTE_MS)
            assertNull(state.director.deadline, "A clock runs behind two pages")
            assertNotNull(state.interaction)
        }
    }

    /** A tool had asked already when he opened it. The time of that question runs out, and he may read on. */
    @Test
    fun itStaysWhenTheQuestionIsGoneThatWasThereBeforeIt() {
        val clock = mapOf("deadline" to JsonPrimitive(FUSE_S), "onTimeout" to JsonPrimitive(FIRST))
        withPaper(hello + Op.Ask(NoticePlayback.LOOK) + hello, mapOf("choice.${hello.size}" to JsonObject(clock))) {
            until { state.interaction != null }
            settle()
            assertFalse(open, "The tool opens by itself, and the paper lies over it")
            assertNotNull(state.director.deadline)
            open = true
            settle()
            assertTrue(inFront)
            until { state.interaction == null }
            settle()
            assertTrue(open, "The paper went with the question")
        }
    }

    /** The screen goes dark over it. He unlocks the phone and is where he was. */
    @Test
    fun theLockLiesOverItToo() =
        withPaper(hello + Op.Lock("Later", false) + hello) {
            until { state.director.locked }
            settle()
            assertFalse(inFront, "The paper lies over the lock")
            assertEquals(Lifecycle.State.CREATED, life?.currentState, "What plays in it goes on under the lock")
            owner.intent(Intent.Unlock())
            settle()
            assertTrue(inFront)
            assertEquals(ONCE, births)
        }

    @Test
    fun theEveningDoesNotEndBehindItAndEndsWhenHeHasClosedIt() =
        withPaper(hello + Op.Lock("End", true)) {
            pass(A_MINUTE_MS)
            assertNull(state.director.ending)
            assertTrue(inFront, "He did not ask for it to be closed")
            open = false
            settle()
            until { state.status == SessionStatus.EPISODE_ENDED }
            settle()
            assertFalse(paper.isShowing)
        }

    /** Whatever the page is: a photo, a room, a paper. */
    @Test
    fun aSceneBehindItWaitsForHisEyes() =
        withPaper(hello + Op.Enter(OpContext.InScene) + Op.Narrate(listOf("The lamp goes out.")) + hello) {
            pass(A_MINUTE_MS)
            assertNull(state.director.scene)
            assertTrue(inFront, "He did not ask for it to be closed")
            open = false
            settle()
            until { state.director.scene != null }
        }

    private fun withPaper(
        ops: List<Op>,
        direction: Map<String, JsonObject> = emptyMap(),
        play: CallScene.() -> Unit,
    ) = withCall(
        ops,
        direction = direction,
        around = { phone ->
            phone()
            if (open) {
                GlassWindow({ open = false }) {
                    DisposableEffect(Unit) {
                        births++
                        onDispose { }
                    }
                    life = LocalLifecycleOwner.current.lifecycle
                    BasicText("A paper")
                }
            }
            if (over) GlassWindow({ over = false }) { BasicText("A picture") }
        },
    ) {
        open = true
        settle()
        play()
    }

    private companion object {
        const val ONCE = 1
        const val FIRST = 0
        const val FUSE_S = 8
    }
}
