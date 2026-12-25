package studio.apps.chat

import android.graphics.Insets
import android.view.WindowInsets.Type
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.bottomArea
import studio.apps.chat.composer.composer
import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoPlace
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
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

    @Test
    fun theViewerOfAPhotoKeepsItsWordsAndButtonsBetweenTheBars() {
        val details = ViewerDetails("Jo", "12.30", "4:3", PhotoPlace(PhotoBounds(8f, 16f, 100f, 75f)))
        val zoom = ZoomState(IntSize(640, 480), IntSize(360, 640))
        withConversation(content = {
            photoViewer(zoom, details, ViewerActions({}, {})) {}
            phoneBars(STATUS, NAVIGATION)
        }) { view ->
            view.settleChat(45)

            fun find(words: String) =
                view.chatNodes().single { node ->
                    val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    words == node.chatLabel() || words in texts.map { it.text }
                }
            assertTrue(find("Jo · 12.30").boundsInRoot.top >= STATUS)
            for (label in listOf("Close", "Info")) assertTrue(find(label).boundsInRoot.top >= STATUS)
            assertTrue(find("Info").config[SemanticsActions.OnClick].action?.invoke() == true)
            view.settleChat()
            assertTrue(find("4:3").boundsInRoot.bottom <= 640 - NAVIGATION)
        }
    }

    @Composable
    private fun phoneBars(
        top: Int,
        bottom: Int,
    ) {
        val host = LocalView.current.parent as ComposeView
        SideEffect {
            val bars =
                android.view.WindowInsets
                    .Builder()
                    .setInsets(Type.statusBars(), Insets.of(0, top, 0, 0))
                    .setInsets(Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                    .setVisible(Type.systemBars(), true)
                    .build()
            host.setOnApplyWindowInsetsListener { _, _ -> bars }
            host.dispatchApplyWindowInsets(bars)
        }
    }

    private companion object {
        const val STATUS = 24
        const val NAVIGATION = 48
    }
}
