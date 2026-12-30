package studio.ui.phone

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.call
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** It rings when he has his hands full, or from somebody whom he does not know. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class CallWhileBusyTest {
    private val chat = NoticePlayback.chat
    private val jo = NoticePlayback.sender

    private fun story(who: String) =
        listOf(
            Op.Enter(chat),
            Op.Say(jo, Body.Text("Pick up")),
            Op.Sys(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to who))),
            Op.Enter(joLine),
            Op.Say(jo, Body.Text("At last.")),
            Op.Sys(SysEvent("call.ended", mapOf("who" to who, "dur" to "0 min 20 sec"))),
        )

    /** The keyboard of a real phone would lie over the keys of the call, and a key of his would write behind it. */
    @Test
    fun whoeverIsWritingWhenItRingsHasTheWholeScreenForTheCall() {
        val line = FocusRequester()
        var writes = false
        val foot: @Composable () -> Unit = {
            BasicTextField(
                rememberTextFieldState(),
                Modifier.focusRequester(line).onFocusChanged { writes = it.isFocused },
            )
        }
        withCall(story("Jo Carter"), around = { CompositionLocalProvider(LocalChatFoot provides foot, content = it) }) {
            line.requestFocus()
            settle()
            assertTrue(writes)
            untilCall()
            assertEquals(listOf(CALL_ROOM), shown())
            assertFalse(writes, "The keyboard has gone")
            line.requestFocus()
            settle()
            assertFalse(writes, "Nobody writes behind a call")
            press()
            assertEquals(listOf(OPEN_CHAT), shown())
            assertFalse(writes, "It does not jump up by itself")
            line.requestFocus()
            settle()
            assertTrue(writes)
        }
    }

    @Test
    fun aStrangerStaysAStrangerWhenTheCallIsSmall() {
        withCall(story(NUMBER), known = { title ->
            val people = title.cast.contacts.map { if (it.id == jo) Contact(jo, NUMBER, kind = STRANGER) else it }
            title.copy(cast = Cast(people, title.cast.threads))
        }) {
            untilCall()
            press()
            assertIs<CallState.Ringing>(state.call)
            assertNotNull(chip("Back to the call with ••••"), "${view.shellText()}")
            assertFalse(view.shellText().any { NUMBER in it })
        }
    }

    /** The evening goes dark, and in the same moment it rings. A phone that lies locked is answered, and it stays locked. */
    @Test
    fun aPhoneThatLocksAndRingsAtOnceIsAnsweredLikeAnyOther() {
        val said = story("Jo Carter")
        withCall(said.take(BEFORE_THE_RING) + Op.Lock("Night", false) + said.drop(BEFORE_THE_RING)) {
            untilCall()
            assertTrue(state.director.locked)
            assertEquals(listOf(CALL_ROOM), shown())
            press()
            assertNotNull(chip(), "The way back lies over the lock too")
            tapChip()
            assertEquals(listOf(CALL_ROOM), shown())
            owner.intent(Intent.Focus(joLine))
            settle()
            assertIs<CallState.Connected>(state.call)
            until { state.call == CallState.Idle }
            assertTrue(state.director.locked)
        }
    }

    private companion object {
        const val BEFORE_THE_RING = 2
        const val NUMBER = "+91 98765 43242"
        val STRANGER = ContactKind.UNKNOWN_NUMBER
    }
}
