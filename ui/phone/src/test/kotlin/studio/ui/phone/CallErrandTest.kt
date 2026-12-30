package studio.ui.phone

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.call
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Somebody on the line asks him to look at something. The phone and the session are real, the room and the tool are not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CallErrandTest {
    private val chat = NoticePlayback.chat
    private val jo = NoticePlayback.sender
    private val ring = Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to "Jo Carter")))
    private val end = Op.Sys(SysEvent("call.ended", mapOf("who" to "Jo Carter", "dur" to "0 min 20 sec")))
    private val asks =
        listOf(Op.Enter(joLine), Op.Say(jo, Body.Text("Look at the tape.")), Op.Ask(NoticePlayback.LOOK))
    private val story =
        listOf(Op.Enter(chat), Op.Say(jo, Body.Text("Pick up")), ring) + asks +
            Op.Say(jo, Body.Text("Thank you.")) + end + Op.Enter(chat) + Op.Say(jo, Body.Text("Good night"))

    @Test
    fun theFirstBackMakesTheCallSmall() =
        asked {
            press()
            assertEquals(false, looks.last(), "${view.shellText()}")
            assertIs<CallState.Connected>(state.call)
        }

    private fun asked(play: CallScene.() -> Unit) =
        withCall(story) {
            untilCall()
            owner.intent(Intent.Focus(joLine))
            until { state.interaction != null }
            pass(A_WHILE_MS)
            assertEquals(listOf(CALL_ROOM), shown())
            assertTrue(state.interaction?.tool == NoticePlayback.TAPE)
            play()
        }

    private companion object {
        const val A_WHILE_MS = 5_000L
    }
}
