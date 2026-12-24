// The second-group snapshot uses the full title. Other cases isolate individual list states.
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
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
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
    val lex = Lexicons.defaults
    val style = rememberChatStyle(remember { Cast(emptyList()) }, lex).row
    val screen = Modifier.fillMaxSize().background(Studio.colors.surface0)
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
                    val search = remember { SearchEntry(false, null, ChatStrings(lex).searchHint) }
                    messengerListHeader(lex.text(LexKeys.CHAT_TITLE), lex.text(LexKeys.CHAT_SEARCH), search)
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
        val episode = EpisodeShotHost()
        for (sample in samples) {
            val config = sample.config
            Shot.capture("chat-list-${sample.scene.name.lowercase()}", config) {
                StudioTheme(dark = config.dark, reduceMotion = true) {
                    if (sample.scene == ChatScene.GROUPS) episode.screen() else chatScene(sample)
                }
            }
        }
        val large = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)
        Shot.capture("chat-list-groups", large) {
            StudioTheme(dark = large.dark, reduceMotion = true) { episode.screen() }
        }
    }
}
