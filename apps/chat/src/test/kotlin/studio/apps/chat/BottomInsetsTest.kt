package studio.apps.chat

import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.bottomArea
import studio.apps.chat.composer.composer
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// On a 640 px host, the parent consumes 48 px of navigation space. A departing IME may cover more.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BottomInsetsTest {
    private val selector = mutableStateOf<ComposerState>(ComposerState.Idle)
    private val keyboard = mutableIntStateOf(0)
    private val request = BottomRequest(ThreadId("sample"))
    private val actions = ComposerActions({}, true)
    private val style = sampleComposer(false)
    private val navigation = WindowInsets(bottom = 48)
    private var timeline = Rect.Zero
    private var bar = Rect.Zero

    private val changes =
        listOf(
            220 to ComposerState.Idle,
            140 to ComposerState.Composing("Sample", 3),
            48 to ComposerState.Ready("1\n2\n3\n4\n5\n6"),
            0 to ComposerState.Ghost("Draft", null),
        )

    @Test
    fun hostInsetsAreCountedOnceAndNoComposerStateOpensAnEditor() {
        withConversation(content = {
            val insets = navigation.union(WindowInsets(bottom = keyboard.intValue))
            Box(Modifier.fillMaxSize().windowInsetsPadding(navigation)) {
                bottomArea(request, true, Modifier.windowInsetsPadding(insets), timeline = {
                    Spacer(Modifier.fillMaxSize().onGloballyPositioned { timeline = it.boundsInRoot() })
                }) {
                    composer(
                        selector,
                        sampleWords,
                        style,
                        actions,
                        Modifier.onGloballyPositioned {
                            bar =
                                it.boundsInRoot()
                        },
                    )
                }
            }
        }) { view ->
            for ((ime, state) in changes) {
                selector.value = state
                keyboard.intValue = ime
                view.layoutChat()
                assertEquals((640 - maxOf(48, ime)).toFloat(), bar.bottom)
                assertEquals(timeline.bottom, bar.top)
                assertTrue(bar.height >= 48f)
                assertTrue(timeline.height > 0f)
                val editor = view.getChildAt(0)
                assertFalse(editor.onCheckIsTextEditor())
                assertNull(editor.onCreateInputConnection(EditorInfo()))
                assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsActions.SetText) != null })
            }
        }
    }
}
