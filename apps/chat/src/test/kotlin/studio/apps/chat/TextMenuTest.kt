package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowPalette
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.rowMenu
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.TextRoute
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber")
internal class TextMenuTest {
    private val thread = ThreadId("sample")
    private val access = EarlierAccess(thread, EvidenceAnchors()) { true }
    private val more = PressBounds(mutableStateOf(null))
    private val child = PressBounds(mutableStateOf(null))
    private val hits = mutableListOf<String>()
    private val menu = RowMenu(thread, SearchEntry(false, null, "Later")) { hits.add("info") }
    private val text = TextStyle.Default
    private val palette = RowPalette(text, text, text, Color.Black, Color.White)
    private val style = RowStyle(palette, {}, "", { _, _ -> "" })
    private var show by mutableStateOf(false)

    private fun ComposeView.option(label: String) =
        popupNodes(this).single {
            it.config
                .getOrNull(SemanticsProperties.Text)
                ?.firstOrNull()
                ?.text == label
        }

    @Test
    fun clippedTextOptionsActOnceOnTheSameMessage() {
        val labels = listOf(LexKeys.LIVE_REPLY_ACTION, LexKeys.DECISION_SHOW_OPTIONS, LexKeys.CHAT_BACK)
        val expected = listOf("reply", "hold", "clear")
        withConversation(ChatViewport(scale = 1.3f), { textScreen() }) { view ->
            for (index in labels.indices) {
                val entry = view.mediaNodes(true).single { SemanticsActions.OnClick in it.config }
                entry.checkTarget()
                TimelineFinger(view, entry.boundsInRoot.center).lift()
                view.settleChat(12)
                val choices =
                    labels.map { key ->
                        val option = view.option(Lexicons.defaults.text(key))
                        option.checkTarget()
                        assertTrue(option.config[SemanticsProperties.Text].any { it.text == "Sample" })
                        checkNotNull(option.config[SemanticsActions.OnClick].action)
                    }
                assertTrue(choices[index]())
                assertTrue(choices.none { it() })
                view.settleChat(12)
                assertTrue(!show)
                assertTrue(choices.none { it() })
                assertEquals(expected.take(index + 1), hits)
            }
        }
    }

    private fun SemanticsNode.checkTarget() {
        assertTrue(layoutInfo.isPlaced && computeEffectiveAlpha() == 1f)
        assertTrue(boundsInWindow.width >= 48 && boundsInWindow.height >= 48)
        assertTrue(touchBoundsInRoot.width >= 48 && touchBoundsInRoot.height >= 48)
    }

    @Composable
    private fun textScreen() {
        StudioTheme(reduceMotion = false) {
            CompositionLocalProvider(LocalEarlierAccess provides access) {
                Column {
                    menuButton(menu)
                    val row = remember { TextRoute(access.photos, 15) { true }.apply { short = true } }
                    row.bindReply { hits.add("reply") }
                    val pick = remember { Selection.Pick(15) }
                    row.bindSelection(child, { hits.add("hold") }, { hits.add("clear") }) { pick }
                    row.bindLabel("Sample")
                    Box(child.modifier.size(240.dp, 22.dp))
                }
            }
        }
    }

    @Composable
    private fun menuButton(options: RowMenu) {
        Box(access.photos.more(Modifier.size(48.dp), more).clickable { show = true }) {
            if (show) rowMenu(options, { it.name }, style) { show = false }
        }
    }
}
