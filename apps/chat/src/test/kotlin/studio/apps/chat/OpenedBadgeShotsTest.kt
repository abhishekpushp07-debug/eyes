package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.list.threadRow
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpenedBadgeShotsTest {
    private val fresh = sampleRow(1).copy(preview = "The key hangs behind the boiler", unread = 2)
    private val opened = fresh.copy(opened = 2)
    private val many = fresh.copy(unread = 128, opened = 3)

    private fun mentioned(row: ThreadRowData) = row.copy(label = row.label.copy(mention = "Ona"))

    @Composable
    private fun rows(
        rows: List<ThreadRowData>,
        dark: Boolean = false,
    ) {
        for (row in rows) threadRow(row, mutableStateOf(false), sampleStyle(dark), RowActions({}))
    }

    @Test
    fun aDiscForNewMessagesAndARingForOpenedOnes() {
        val sent = sampleRow(4).copy(receipt = Receipt.READ)
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture("opened-badge", ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(vertical = 8.dp)) {
                            rows(listOf(fresh, opened, many.copy(opened = 0), many, mentioned(opened), sent), dark)
                        }
                    }
                }
            }
        }
    }

    /** His own turn is no message: a dot where the number would stand, and nothing that can be counted. */
    @Test
    fun aDotWithoutANumberWhereTheStoryWaitsForHim() {
        val turn = sampleRow(1).copy(preview = "", unread = 0, waits = true)
        val told = turn.copy(preview = "The key hangs behind the boiler")
        val rows = listOf(turn, told, fresh.copy(waits = true), sampleRow(4))
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture("waiting-row", ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(vertical = 8.dp)) {
                            rows(rows, dark)
                        }
                    }
                }
            }
        }
        withConversation(ChatViewport(width = 360), { Column { rows(rows) } }) {
            assertEquals(emptyList(), it.lines("0") + it.lines("1"))
            assertEquals(1, it.lines("2").size)
        }
    }

    @Test
    fun theRingTakesNoMoreRoomThanTheDisc() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            for ((disc, ring) in listOf(fresh to opened, many.copy(opened = 0) to many)) {
                withConversation(ChatViewport(width = 360, scale = scale), { Column { rows(listOf(disc, ring)) } }) {
                    val texts = it.lines("${disc.unread}")
                    assertEquals(2, texts.size)
                    assertEquals(texts.first().size, texts.last().size)
                    assertEquals(
                        texts
                            .first()
                            .layoutInput.style.fontSize,
                        texts
                            .last()
                            .layoutInput.style.fontSize,
                    )
                }
            }
        }
    }

    private fun ComposeView.lines(text: String): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        for (node in mediaNodes()) {
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            assertTrue(read(layouts))
        }
        return layouts.filter { it.layoutInput.text.text == text }
    }
}
