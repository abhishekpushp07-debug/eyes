package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CAPTION = "Blue sky"
private const val LOOKS = 4
private const val FRAMES = 60
private const val TALL = 1200

/** On the watcher's page everything is only looked at, whatever the finger does. */
@Suppress("MagicNumber") // Frames of one touch.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WatcherVisitTest {
    private fun WatchedConversation.play(check: ComposeView.(MediaSession) -> Unit) =
        given().use { time ->
            val phone = InstalledChat(time.director, title, pack)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            withConversation(ChatViewport(height = TALL), {
                StudioTheme(reduceMotion = true) { plugin.Screen(route, phone.host) }
            }) { view ->
                view.look(time)
                view.check(time)
            }
        }

    /** The phone lies before him for a while. */
    private fun ComposeView.look(time: MediaSession) =
        repeat(LOOKS) {
            settleChat(FRAMES)
            time.advanceUntilIdle()
            layoutChat()
        }

    private fun SemanticsNode.words() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.press(words: String) {
        val button = chatNodes().single { SemanticsActions.OnClick in it.config && words in it.words() }
        assertTrue(checkNotNull(button.config[SemanticsActions.OnClick].action)())
        layoutChat()
    }

    /** A real finger, and not only the reader's press. */
    @Test
    fun aFingerOnAPictureOpensNothingHere() =
        WatchedConversation(third = Body.Media("photo", caption = CAPTION)).play { time ->
            press(WatchedConversation.LINE)
            touch(time, chatNodes().first { CAPTION in it.words() })
            assertNull(ShadowDialog.getLatestDialog(), "it is only looked at")
        }

    private fun ComposeView.touch(
        time: MediaSession,
        node: SemanticsNode,
    ) {
        val place = node.boundsInRoot.center
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, place.x, place.y, 0)
            assertTrue(dispatchTouchEvent(event))
            event.recycle()
            settleChat(2)
        }
        look(time)
    }
}
