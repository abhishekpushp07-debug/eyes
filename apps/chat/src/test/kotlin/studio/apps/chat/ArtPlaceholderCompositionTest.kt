package studio.apps.chat

import android.content.pm.ApplicationInfo
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.artPlaceholderView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtPlaceholderCompositionTest {
    private val card = ArtPlaceholder("sample", WIDTH, HEIGHT, "Sender", "12.30")

    @Test
    fun aReleaseBuildNeverRequestsDebugText() {
        withDebug(false) {
            withConversation(content = {
                artPlaceholderView(card, true) { error("release requested development text") }
            }) { view ->
                assertTrue("PLACEHOLDER" in view.mediaLabels())
            }
        }
    }

    @Test
    fun developmentTextAffectsPixelsButNoAccessibleNode() {
        withDebug(true) {
            var reads = NONE
            withConversation(content = {
                artPlaceholderView(card, true) {
                    reads++
                    MARKER
                }
            }) { view ->
                view.captureChat()
                assertTrue(reads > NONE)
                for (merged in listOf(false, true)) {
                    assertFalse(view.mediaNodes(merged).any { it.config.toString().contains(MARKER) })
                }
                assertEquals("Sender · 12.30", view.mediaLabels().single { "Sender" in it })
            }
        }
    }

    private fun withDebug(
        enabled: Boolean,
        check: () -> Unit,
    ) {
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val saved = info.flags
        try {
            info.flags =
                if (enabled) {
                    saved or ApplicationInfo.FLAG_DEBUGGABLE
                } else {
                    saved and
                        ApplicationInfo.FLAG_DEBUGGABLE.inv()
                }
            check()
        } finally {
            info.flags = saved
        }
    }

    private companion object {
        const val NONE = 0
        const val WIDTH = 4
        const val HEIGHT = 3
        const val MARKER = "Development rendering marker"
    }
}
