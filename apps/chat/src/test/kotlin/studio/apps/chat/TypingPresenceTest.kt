package studio.apps.chat

import androidx.compose.runtime.SideEffect
import kotlinx.collections.immutable.persistentMapOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.engine.director.DirectorState
import studio.engine.director.Typing
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.TypingProfile
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Each change is allowed exactly one test frame to reach all observers.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TypingPresenceTest {
    private val words =
        Lexicon(
            mapOf(
                "chat.typing.one" to "{name} is typing",
                "chat.typing.pair" to "{first} and {second} are typing",
            ),
        )
    private val thread = ThreadId("group")

    @Test
    fun liveDirectorSignalHonorsTheToggleBeforeLookingUpTheSender() {
        val presence = TypingPresence(thread, true, words)
        val speaker = TypingSpeaker(ContactId("peer"), "Peer", TypingProfile())
        val chat = OpContext.InThread(thread)
        val signal =
            DirectorState(
                locked = false,
                focus = chat,
                typing =
                    persistentMapOf(chat to Typing(chat, speaker.id)),
            )
        presence.update(signal, enabled = true) { speaker }
        assertTrue(presence.preview.value)
        presence.update(signal, enabled = false) { error("A disabled indicator must not resolve the sender") }
        assertTrue(
            presence.frame.value.speakers
                .isEmpty(),
        )
    }

    @Test
    fun allThreeObserversReceiveTheSameFrame() {
        val selector = TypingPresence(thread, true, words)
        val first = TypingSpeaker(ContactId("a"), "A", TypingProfile())
        val second = TypingSpeaker(ContactId("b"), "B", TypingProfile())
        val silent = TypingSpeaker(ContactId("system"), "Hidden", TypingProfile(indicator = false))
        val updates = mutableListOf<Triple<String?, Int, Boolean>>()
        withConversation(content = {
            val header = selector.frame.value.subtitle
            val count = selector.frame.value.speakers.size
            val preview = selector.preview.value
            SideEffect { updates.add(Triple(header, count, preview)) }
        }) { view ->
            selector.update(thread, listOf(silent, first, first), true)
            view.settleChat(1)
            assertEquals(Triple("A is typing", 1, true), updates.last())
            selector.update(thread, listOf(first, second, second.copy(id = ContactId("c"))), true)
            view.settleChat(1)
            assertEquals(Triple("A and B are typing", 2, true), updates.last())
            selector.update(ThreadId("other"), emptyList(), true)
            assertTrue(selector.preview.value)
            selector.update(thread, emptyList(), true)
            view.settleChat(1)
            assertEquals(Triple(null, 0, false), updates.last())
            selector.update(thread, listOf(first), false)
            assertTrue(
                selector.frame.value.speakers
                    .isEmpty(),
            )
        }
    }
}
