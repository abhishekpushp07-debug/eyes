package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.semantics.SemanticsConfiguration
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
import studio.apps.chat.thread.SignWords
import studio.apps.chat.thread.belowTheHeader
import studio.apps.chat.thread.threadHeader
import studio.script.model.ThreadKind
import studio.script.model.Words
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val THERE = "online, on another device"
private const val AGAIN = "online, and online on another device"
private const val NEWEST = "Is the boat empty?"

/** A header, the line below it and a little of the history. */
private const val PAGE = 152

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignLabelShotsTest {
    private val words =
        HeaderWords("online", { "last seen $it" }, { it.joinToString() }, { a, b -> "$a $b" }, SignWords(THERE, AGAIN))
    private val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
    private val label = sampleRow(1).label.copy(title = "Tove Lindqvist-Aaltonen")
    private val here = HeaderState(label, online = true)
    private val away = HeaderState(label, lastSeen = "18.24")

    @Composable
    private fun header(
        state: HeaderState,
        signed: Boolean,
        dark: Boolean = false,
        line: String = THERE,
        words: HeaderWords = this.words,
    ) {
        CompositionLocalProvider(LocalSign provides ShownSign(signed, signed)) {
            Column(Modifier.height(PAGE.dp)) {
                actions.threadHeader(mutableStateOf(state), sampleStyle(dark), words, null) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.More, "More") }
                }
                Box(Modifier.padding(horizontal = 12.dp)) {
                    belowTheHeader(line, ThreadKind.CHAT) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) { Text(NEWEST) }
                    }
                }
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
                            header(here, signed = false, dark)
                            for (state in listOf(
                                here,
                                here.copy(typing = true),
                                away,
                            )) {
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
        assertSpoken(here.copy(typing = true), signed = true, "typing…, $THERE", AGAIN)
        assertSpoken(away, signed = false, "last seen 18.24", "")
        assertSpoken(away, signed = true, "last seen 18.24, $THERE", THERE)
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
                assertTrue(view.lines().none { "online" in it.layoutInput.text.text })
                found = nodes.single { SemanticsProperties.Heading in it.config }.chatLabel().orEmpty()
            }
            return found
        }
        assertEquals(heading(signed = false), heading(signed = true))
        assertTrue("online" !in heading(signed = true) && label.title in heading(signed = true))
    }

    /** In each language and at each size of the letters, also on a phone that is narrower than any we know. */
    @Test
    fun theLineOfTheSignIsNeverCut() {
        for (language in listOf("en", "hi", "hi-Latn")) {
            val line = Words.of(language).text(P53Words.ONLINE_ELSEWHERE, "online" to "online")
            for (width in listOf(312, 360)) {
                for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
                    withConversation(ChatViewport(width, scale = scale), {
                        StudioTheme { header(here, signed = true, line = line) }
                    }) { view ->
                        val text = view.lines().single { it.layoutInput.text.text == line }
                        assertEquals(1, text.lineCount, "$line at $scale on $width")
                        assertEquals(line.length, text.getLineEnd(0, visibleEnd = true))
                        assertTrue(text.getLineRight(0) <= text.size.width && text.size.width <= width - 24)
                        assertTrue(text.getLineBottom(0) <= text.size.height)
                    }
                }
            }
        }
    }

    /** A title may have its own word for it, as long as two lines. Whoever cuts something cuts the name, never the sign. */
    @Test
    fun aLongerWordForOnlineTakesNothingFromTheSign() {
        for (word in listOf("available now", "available right now, and all night")) {
            for (language in listOf("en", "hi", "hi-Latn")) {
                val line = Words.of(language).text(P53Words.ONLINE_ELSEWHERE, "online" to word)
                val own = HeaderWords(word, { it }, { "" }, { a, b -> "$a $b" }, SignWords(line, AGAIN))
                for (scale in listOf(1f, 1.5f, 2f)) {
                    withConversation(ChatViewport(scale = scale), {
                        StudioTheme { header(here, signed = true, line = line, words = own) }
                    }) { view ->
                        val lines = view.lines()
                        val hers =
                            lines.map {
                                it.layoutInput.text.text
                                    .removeSuffix("…")
                            }
                        assertEquals(1, hers.count { it.isNotEmpty() && word.startsWith(it) }, "$hers at $scale")
                        val text = lines.single { it.layoutInput.text.text == line }
                        assertEquals(line.length, text.getLineEnd(text.lineCount - 1, visibleEnd = true))
                        for (row in 0..<text.lineCount) {
                            assertTrue(!text.isLineEllipsized(row) && text.getLineRight(row) <= text.size.width + 1)
                        }
                        val node = view.mediaNodes().single { it.config.text() == line }
                        assertEquals(node.size.height, node.boundsInRoot.height.toInt(), "$line at $scale")
                        assertEquals(node.size.width, node.boundsInRoot.width.toInt(), "$line at $scale")
                    }
                }
            }
        }
    }

    private fun SemanticsConfiguration.text(): String? = getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    /** What he reads and what he is about to press stay where they are when the sign comes and when it goes. */
    @Test
    fun theHeaderAndTheNewestMessageDoNotMoveWithTheSign() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            val signed = mutableStateOf(false)
            withConversation(ChatViewport(scale = scale), { StudioTheme { header(here, signed.value) } }) { view ->
                fun places() =
                    view
                        .chatNodes()
                        .filter { node ->
                            SemanticsProperties.Heading in node.config ||
                                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == NEWEST } == true
                        }.map { it.boundsInRoot }
                val before = places()
                assertEquals(2, before.size)
                for (word in listOf(true, false)) {
                    signed.value = word
                    view.settleChat()
                    assertEquals(word, view.lines().any { it.layoutInput.text.text == THERE })
                    assertEquals(before, places(), "at $scale")
                }
            }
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
