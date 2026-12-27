package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.transcriptView
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.StudioLazyColumn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val WIDTH = 263
private const val HEIGHT = 320
private const val FULL = 54
private const val STRIP = 20
private const val MIN_TARGET = 48f
private const val SETTLE = 6
private const val START = 0
private const val SCREEN_WIDTH = 412
private const val SCREEN_HEIGHT = 915
private const val SCALE = 2f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TranscriptExpansionTest {
    private val history = LazyListState()
    private val reports = mutableListOf<String>()
    private var active = true

    @Test
    fun openingAtTheTopKeepsTheToggleTappable() = open(FULL, false)

    @Test
    fun openingFromAStripRestoresAReaderAction() = open(STRIP, true)

    @Test
    fun leavingBeforeTheNextLayoutCancelsTheReveal() = open(STRIP, true, leave = true)

    private fun open(
        visible: Int,
        reader: Boolean,
        leave: Boolean = false,
    ) {
        withConversation(ChatViewport(SCREEN_WIDTH, SCREEN_HEIGHT, SCALE), {
            StudioTheme {
                history.StudioLazyColumn(reverseLayout = true, modifier = Modifier.requiredSize(WIDTH.dp, HEIGHT.dp)) {
                    item(key = "new", contentType = "text") { Box(Modifier.size(WIDTH.dp, (HEIGHT - visible).dp)) }
                    item(key = "voice", contentType = "voice") {
                        withMessageActions({ active }) {
                            Box(Modifier.messageBounds()) {
                                transcriptView(Transcript("Sample line"), false, displayed = reports::add)
                            }
                        }
                    }
                    item(key = "old", contentType = "text") { Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) }
                }
            }
        }) { view ->
            view.exercise(visible, reader, leave)
        }
    }

    private fun ComposeView.exercise(
        visible: Int,
        reader: Boolean,
        leave: Boolean,
    ) {
        val state = SemanticsProperties.StateDescription

        fun button() = mediaNodes(merged = true).single { state in it.config }

        val before = button()
        assertEquals(visible.toFloat(), before.boundsInRoot.height)
        val saved = checkNotNull(before.config[SemanticsActions.OnClick].action)
        if (reader) assertTrue(saved()) else TimelineFinger(this, before.boundsInRoot.center).lift()
        if (leave) active = false
        repeat(SETTLE) { layoutChat() }

        val fresh = button()
        assertEquals("Expanded", fresh.config[state])
        if (leave) {
            assertEquals(START, history.firstVisibleItemScrollOffset)
            assertTrue(reports.isEmpty())
            assertFalse(saved())
            return
        }
        assertEquals(before.size.height.toFloat(), fresh.boundsInRoot.height)
        assertTrue(fresh.touchBoundsInRoot.height >= MIN_TARGET)
        assertEquals(listOf("Sample line"), reports)
        if (reader) {
            assertFalse(saved())
            assertTrue(checkNotNull(fresh.config[SemanticsActions.OnClick].action)())
        } else {
            TimelineFinger(this, fresh.boundsInRoot.center).lift()
        }
        layoutChat()
        assertEquals("Collapsed", button().config[state])
    }
}
