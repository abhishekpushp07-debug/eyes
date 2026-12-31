package studio.apps.chat

import androidx.compose.foundation.layout.Box
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.DirectorComposer
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.directorScope
import studio.apps.chat.composer.projectInteraction
import studio.engine.director.Composing
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.DraftGhost
import studio.engine.director.DraftPhase
import studio.engine.director.Gate
import studio.engine.director.ReadyToSend
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Synthetic grapheme boundaries and a burst of unrelated arrivals.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DirectorComposerTest {
    private val owner = OpContext.InThread(ThreadId("here"))
    private val other = OpContext.InThread(ThreadId("other"))
    private val words = Lexicons.defaults
    private val selector = DirectorComposer(owner.id, words)
    private val line = "👩‍💻 ok"
    private val base = DirectorState(locked = false, focus = owner)
    private val ready = base.copy(ready = ReadyToSend(owner, line))

    @Test
    fun previousFocusPausedLockedAndGatedSignalsNeverLeaveATappableLine() {
        for (state in listOf(
            ready.copy(focus = other),
            ready.copy(ready = ReadyToSend(other, line)),
            ready.copy(mode = DirectorMode.PAUSED),
            ready.copy(mode = DirectorMode.WAITING_FOCUS),
            ready.copy(mode = DirectorMode.ENDED),
            ready.copy(locked = true),
            ready.copy(gate = Gate(200, "Wait")),
        )) {
            selector.update(ready)
            assertEquals(ComposerState.Ready(line), selector.field.value)
            selector.update(state)
            assertEquals(ComposerState.Idle, selector.field.value)
        }
    }

    /** Every chat lies on one phone. What is half written in another one is not seen on this one, not even as a key that lights up. */
    @Test
    fun aHalfWrittenLineOfAnotherChatStaysThere() {
        for (half in listOf(
            base.copy(draft = DraftGhost(other, line, DraftPhase.TYPE, 4)),
            base.copy(composing = Composing(other, line, 4)),
        )) {
            selector.update(half)
            assertEquals(ComposerState.Idle, selector.field.value)
            assertNull(selector.keyboard.value)
        }
    }

    @Test
    fun emptyReadyFieldRetainsTheDirectorsSendAuthorization() {
        selector.update(base.copy(ready = ReadyToSend(owner, "")))
        assertEquals(ComposerState.Ready(""), selector.field.value)
        selector.clear()
        assertEquals(ComposerState.Idle, selector.field.value)
    }

    @Test
    fun draftUsesTheDirectorsGraphemeCountAndSpeaksOnlyAtRest() {
        val ghost = DraftGhost(owner, line, DraftPhase.TYPE, 1)
        selector.update(base.copy(draft = ghost))
        assertEquals(ComposerState.Ghost("👩‍💻", null), selector.field.value)
        assertNull(selector.keyboard.value)
        selector.update(base.copy(draft = ghost.copy(typedGraphemes = 3)))
        assertEquals('o', selector.keyboard.value)
        val resting = ghost.copy(phase = DraftPhase.REST, typedGraphemes = 4)
        selector.update(base.copy(draft = resting))
        val spoken = words.text(LexKeys.LIVE_DRAFT_DELETED, "body" to line)
        assertEquals(ComposerState.Ghost(line, spoken), selector.field.value)
        assertNull(selector.keyboard.value)
        selector.update(base.copy(draft = resting.copy(phase = DraftPhase.DELETE, typedGraphemes = 0)))
        assertEquals(ComposerState.Ghost("", null), selector.field.value)
        assertNull(selector.keyboard.value)
        selector.update(base)
        assertEquals(ComposerState.Idle, selector.field.value)
    }

    @Test
    fun thePlayersOwnLineHighlightsItsVisibleKeyUntilReadyOrRetired() {
        val composing = Composing(owner, line, 0)
        for ((count, key) in listOf(null, null, ' ', 'o', 'k').withIndex()) {
            selector.update(base.copy(composing = composing.copy(typedGraphemes = count)))
            assertEquals(key, selector.keyboard.value)
        }
        selector.update(ready)
        assertNull(selector.keyboard.value)
        val active = base.copy(composing = composing.copy(typedGraphemes = 4))
        selector.update(active)
        assertEquals('k', selector.keyboard.value)
        selector.update(active.copy(focus = other))
        assertNull(selector.keyboard.value)
    }

    @Test
    fun thirtyArrivalsDoNotRecomposeTheMountedField() {
        var count = 0
        val style = sampleComposer(false)
        val actions = ComposerActions({}, true, onComposed = { count++ })
        val composing = base.copy(composing = Composing(owner, line, 1), mode = DirectorMode.REVEALING)
        selector.update(composing)
        withConversation(content = {
            Box { composer(selector.field, words, style, actions) }
        }) { view ->
            val baseline = count
            assertTrue(baseline > 0)
            repeat(30) {
                selector.update(composing.copy(revealed = it + 1))
                view.settleChat(1)
            }
            assertEquals(baseline, count)
            selector.update(ready)
            view.layoutChat()
            assertTrue(count > baseline)
            assertTrue(view.chatNodes().any { it.chatLabel() == words.text(LexKeys.LIVE_SEND) })
        }
    }

    @Test
    fun openViewIsNotReadBeforePlaybackCompletes() {
        val request = BottomRequest(owner.id)
        for (event in listOf(
            base.copy(focus = other),
            base.copy(locked = true),
            base.copy(mode = DirectorMode.REVEALING),
            base.copy(mode = DirectorMode.HOLDING),
            base.copy(mode = DirectorMode.PAUSED),
            ready,
        )) {
            val control =
                request.projectInteraction(request.directorScope(event, owner.id), {
                    error("Unrevealed")
                }) { error("No pick") }
            assertFalse(control.tray?.open == true)
            assertEquals(BottomKind.COMPOSER, control.request.resolve())
        }
    }
}
