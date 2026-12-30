package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.LocalSign
import studio.apps.chat.thread.ShownSign
import studio.apps.chat.thread.threadHeader
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val AGAIN = "online, and online again"

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignLabelShotsTest {
    private val words = HeaderWords("online", { "last seen $it" }, { it.joinToString() }, { a, b -> "$a $b" }, AGAIN)
    private val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
    private val label = sampleRow(1).label.copy(title = "Tove Lindqvist-Aaltonen")
    private val here = HeaderState(label, online = true)
    private val away = HeaderState(label, lastSeen = "18.24")

    @Composable
    private fun header(
        state: HeaderState,
        signed: Boolean,
        dark: Boolean = false,
    ) {
        CompositionLocalProvider(LocalSign provides ShownSign(signed, signed)) {
            actions.threadHeader(mutableStateOf(state), sampleStyle(dark), words, null) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.More, "More") }
            }
        }
    }

    @Test
    fun theHeaderInEachStateOnANarrowPhone() {
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture("sign-header", ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        Column(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(vertical = 16.dp)) {
                            for (state in listOf(here, here.copy(typing = true), away)) {
                                header(state, signed = false, dark)
                                header(state, signed = true, dark)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun theHeadingAndTheAnnouncementSayTheSameAsTheScreen() {
        assertSpoken(here, signed = false, "online", "")
        assertSpoken(here, signed = true, AGAIN, AGAIN)
        assertSpoken(here.copy(typing = true), signed = true, "typing…, online", AGAIN)
        assertSpoken(away, signed = false, "last seen 18.24", "")
        assertSpoken(away, signed = true, "online", "online")
    }

    private fun assertSpoken(
        state: HeaderState,
        signed: Boolean,
        heading: String,
        announced: String,
    ) = withConversation(content = { StudioTheme { header(state, signed) } }) { view ->
        val nodes = view.chatNodes()
        val title = nodes.single { SemanticsProperties.Heading in it.config }
        assertEquals("${label.title} $heading", title.chatLabel())
        val said = nodes.single { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
        assertEquals(announced, said.chatLabel())
    }

    /** Where nobody is ever online, nobody is online twice either. */
    @Test
    fun amongPlainTextMessagesTheWordNeverStands() {
        fun heading(signed: Boolean): String {
            var found = ""
            withConversation(content = {
                CompositionLocalProvider(LocalChatSkin provides Skin.forKind(ChatKind.MESSAGES)) {
                    StudioTheme { header(away, signed) }
                }
            }) { view ->
                val nodes = view.chatNodes()
                assertTrue(nodes.none { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite })
                found = nodes.single { SemanticsProperties.Heading in it.config }.chatLabel().orEmpty()
            }
            return found
        }
        assertEquals(heading(signed = false), heading(signed = true))
        assertTrue("online" !in heading(signed = true) && label.title in heading(signed = true))
    }

    @Test
    fun theSecondWordIsNeverCutAndStaysClearOfTheNextIcon() {
        for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
            for (state in listOf(here, here.copy(typing = true), away)) {
                withConversation(
                    ChatViewport(scale = scale),
                    { StudioTheme { header(state, signed = true) } },
                ) { view ->
                    val line =
                        view.lines().single {
                            it.layoutInput.text.text
                                .endsWith("online")
                        }
                    val last = line.lineCount.dec()
                    // The visible end is the measured one: a cut line ends earlier than its text.
                    assertEquals(line.layoutInput.text.length, line.getLineEnd(last, visibleEnd = true))
                    assertTrue(line.multiParagraph.height <= line.size.height)
                    val call = view.chatNodes().single { it.chatLabel() == "Call unavailable" }.boundsInRoot
                    // The column starts behind the 48 dp back key, the 40 dp picture and a gap of 10 dp.
                    assertTrue(98f + line.getLineRight(0) <= call.center.x - 12f, "scale $scale")
                }
            }
        }
    }

    @Test
    fun atTheLargestFontOfTheMatrixTheHeaderDoesNotGrowWithTheSecondWord() {
        val signed = mutableStateOf(false)
        val content: @Composable () -> Unit = {
            StudioTheme {
                CompositionLocalProvider(LocalSign provides ShownSign(signed.value)) {
                    threadHeader(mutableStateOf(here), sampleStyle(), words, actions)
                }
            }
        }
        withConversation(ChatViewport(width = 312, scale = 1.5f), content) { view ->
            fun title() = view.chatNodes().single { SemanticsProperties.Heading in it.config }.boundsInRoot
            val before = title()
            signed.value = true
            view.settleChat()
            // At 1.5 a phone draws 14 sp as 22 dp, not 21: with the wide gap the pair is one pixel too long for a line.
            val pair = Regex("online {1,2}online")
            assertTrue(view.lines().any { pair.matches(it.layoutInput.text.text) })
            assertEquals(before, title())
        }
    }

    private fun ComposeView.lines(): List<TextLayoutResult> {
        val lines = mutableListOf<TextLayoutResult>()
        for (node in mediaNodes()) {
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            assertTrue(read(lines))
        }
        return lines
    }
}
