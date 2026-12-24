package studio.apps.chat

import android.graphics.Bitmap
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.DraftGhost
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.draftKeyboard
import studio.ui.phone.shell.GhostKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The shell keyboard is decorative. Observe its real draw output on a one-key draft.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DraftKeyboardTest {
    private val draft = DraftGhost("q", 90, 270) { it }
    private val keys = GhostKeys("Space", Color.Blue, Color.Yellow, Color.White, false)

    @Test
    fun lastKeyFlashesOnceWithoutOfferingTextInput() {
        val frame = mutableStateOf(draft.sample(0))
        val selector = mutableStateOf<ComposerState>(frame.value.composer)
        val caps = mutableStateOf(keys)
        val actions = ComposerActions({ error("unexpected tap") }, true)
        val style = sampleComposer(false)
        withConversation(content = {
            Column {
                composer(selector, sampleWords, style, actions)
                draftKeyboard(caps.value, frame)
            }
        }) { view ->
            for (time in listOf(0L, 90L, 179L, 180L, 359L, 390L)) {
                frame.value = draft.sample(time)
                selector.value = frame.value.composer
                view.layoutChat()
                assertEquals(time in 90L..179L, view.captureChat().hasFlash())
                val host = view.getChildAt(0)
                assertFalse(host.onCheckIsTextEditor())
                assertNull(host.onCreateInputConnection(EditorInfo()))
                assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsActions.SetText) != null })
                val send = view.chatNodes().single { it.chatLabel() == sampleWords.send }
                assertTrue(send.config.getOrNull(SemanticsProperties.Disabled) != null)
            }
            frame.value = draft.sample(90)
            caps.value = keys.copy(reduceMotion = true)
            view.layoutChat()
            assertFalse(view.captureChat().hasFlash())
        }
    }

    @Test
    fun emojiNeverExportsHalfASurrogateAsAKey() {
        val sample = DraftGhost("👩🏽‍💻a", 90, 270) { it }
        assertNull(sample.sample(90).lit)
        assertEquals('a', sample.sample(180).lit)
    }

    private fun Bitmap.hasFlash(): Boolean {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        recycle()
        return Color.Yellow.toArgb() in pixels
    }
}
