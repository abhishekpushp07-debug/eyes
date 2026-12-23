// Synthetic projections at fixed checkpoints cover the isolated rendering matrix.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.InfoActions
import studio.apps.chat.info.contactInfoScreen
import studio.apps.chat.info.groupInfoScreen
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class ChatScene { EARLY, GROUPS, TYPING, INFO, CONTACT }

internal data class ChatSample(
    val scene: ChatScene,
    val config: ShotConfig,
)

internal fun chatSamples(): List<ChatSample> =
    buildList {
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            val small = ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT)
            for (scene in ChatScene.entries) add(ChatSample(scene, tall))
            for (scene in listOf(ChatScene.EARLY, ChatScene.GROUPS)) add(ChatSample(scene, small))
        }
    }

private fun sampleCells(scene: ChatScene): List<ThreadCell> {
    val count = if (scene == ChatScene.EARLY) 3 else 6
    return List(count) { index ->
        val row = sampleRow(index)
        val isLive = scene == ChatScene.TYPING
        val item = if (isLive && index == 1) row.copy(unread = 12) else row
        ThreadCell(item.label.id, mutableStateOf(item), mutableStateOf(isLive && index == 0))
    }
}

@Composable
internal fun chatScene(sample: ChatSample) {
    val night = sample.config.dark
    val style = remember(night) { sampleStyle(night) }
    val screen = Modifier.fillMaxSize().background(if (night) Color(0xFF121823) else Color.White)
    Box(screen) {
        when (sample.scene) {
            ChatScene.INFO -> {
                groupInfoScreen(sampleGroup(), style, remember { ScrollState(0) }, InfoActions({}))
            }

            ChatScene.CONTACT -> {
                contactInfoScreen(sampleContact(), style) {}
            }

            else -> {
                val order = remember(sample.scene) { mutableStateOf(sampleCells(sample.scene)) }
                val scroll = remember { LazyListState() }
                val actions = remember { RowActions({}) }
                Column {
                    BasicText("Chats", Modifier.padding(16.dp), style = style.palette.title)
                    threadList(
                        order,
                        scroll,
                    ) { row, typing, placement -> threadRow(row, typing, style, actions, placement) }
                }
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatListShotsTest {
    @Test
    fun renderEveryViewportAndTheme() {
        val samples = chatSamples()
        assertEquals(14, samples.distinct().size)
        for (sample in samples) {
            val config = sample.config
            val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
            withConversation(viewport, { chatScene(sample) }) { view ->
                val frame = view.captureChat()
                try {
                    assertEquals(config.widthDp, frame.width)
                    assertEquals(config.heightDp, frame.height)
                    val baseline = frame.getPixel(0, 0)
                    val sampleX = (0 until frame.width step 8)
                    assertTrue(
                        (0 until frame.height step 6).any { y ->
                            sampleX.any { x ->
                                frame.getPixel(x, y) !=
                                    baseline
                            }
                        },
                    )
                } finally {
                    frame.recycle()
                }
            }
        }
    }
}
