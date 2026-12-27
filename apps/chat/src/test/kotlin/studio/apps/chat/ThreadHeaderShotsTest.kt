package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowStyle
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.subtitle
import studio.apps.chat.thread.threadHeader
import studio.apps.chat.timeline.HeaderDate
import studio.apps.chat.timeline.LocalHeaderDate
import studio.kernel.StoryDate
import studio.script.model.ThreadKind
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadHeaderShotsTest {
    private val words = HeaderWords("online", { "seen $it" }, { it.joinToString() }, { a, b -> "$a $b" })
    private val base = HeaderState(sampleRow(1).label)

    @Test
    fun subtitlePriorityAndSkinPolicy() {
        val chat = Skin.forKind(ChatKind.CHAT)
        val seen = base.copy(lastSeen = "10:25")
        val online = seen.copy(online = true)
        assertEquals("seen 10:25", seen.subtitle(chat, words, "typing"))
        assertEquals("online", online.subtitle(chat, words, "typing"))
        assertEquals("typing", online.copy(typing = true).subtitle(chat, words, "typing"))
        assertEquals("", online.subtitle(Skin.forKind(ChatKind.MESSAGES), words, "typing"))
        val group = base.copy(label = base.label.copy(kind = ThreadKind.GROUP), members = listOf("One A", "Two B"))
        assertEquals("One, Two", group.subtitle(chat, words, "typing"))
    }

    @Test
    fun nameStaysAtTheSameHeightAsPresenceAppearsAndExpires() {
        val state = mutableStateOf(base)
        val style = sampleStyle()
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        withConversation(content = { threadHeader(state, style, words, actions) }) { view ->
            val top = view.titleTop()
            state.value = base.copy(online = true)
            view.settleChat()
            assertTrue(view.chatNodes().any { it.chatLabel() == "Contact 1 online" })
            assertEquals(top, view.titleTop())
            state.value = base
            view.settleChat()
            assertTrue(view.chatNodes().none { it.chatLabel() == "Contact 1 online" })
            assertEquals(top, view.titleTop())
        }
    }

    private fun ComposeView.titleTop(): Float =
        mediaNodes()
            .single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == base.label.title
            }.boundsInRoot.top

    @Test
    fun narrowGroupHeaderFitsBothExcerptsAndSpeaksTheFullHeading() {
        val members = listOf("Ari", "Blair", "Cam", "Dee", "Eve", "Finn", "Gus")
        val label = base.label.copy(kind = ThreadKind.GROUP, title = "North station planning committee")
        val state = mutableStateOf(HeaderState(label, members = members))
        val sample = sampleStyle()
        val style = RowStyle(sample.palette, {}, sample.typing, sample.describe)
        val subtitle = members.joinToString()
        for (scale in listOf(1f, 1.3f, 2f)) {
            var opened = 0
            val actions = HeaderActions("Back", {}, { opened++ }, "Call unavailable", "Video unavailable")
            // The installed 360dp header reserves another 48dp for the menu.
            withConversation(ChatViewport(width = 312, scale = scale), {
                threadHeader(state, style, words, actions)
            }) { view ->
                val heading = view.chatNodes().single { SemanticsProperties.Heading in it.config }
                assertEquals("${label.title} $subtitle", heading.chatLabel())
                val lines = mutableListOf<TextLayoutResult>()
                for (node in view.mediaNodes()) {
                    val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
                    assertTrue(read(lines))
                }
                assertEquals(2, lines.size)
                assertExcerpt(label.title, lines.first())
                assertExcerpt(subtitle, lines.last())
                TimelineFinger(view, heading.boundsInRoot.center).lift()
                assertEquals(1, opened)
            }
        }
    }

    private fun assertExcerpt(
        full: String,
        layout: TextLayoutResult,
    ) {
        val shown = layout.layoutInput.text.text
        assertTrue(shown.length > 1 && shown.endsWith("…") && full.startsWith(shown.dropLast(1)))
        assertEquals(1, layout.lineCount)
        assertTrue(!layout.isLineEllipsized(0) && !layout.didOverflowHeight)
        assertTrue(layout.getLineRight(0) - layout.getLineLeft(0) <= layout.size.width + 1f)
    }

    @Test
    fun aLongDateAtDoubleSizeKeepsTheHeadingAndSpeaksTheYear() {
        val date = StoryDate(2099, 5, 29)
        val slot = mutableStateOf<HeaderDate?>(null)
        val state = mutableStateOf(base.copy(online = true))
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        val style = sampleStyle()
        // A 320 dp screen after the menu's 48 dp reservation.
        withConversation(ChatViewport(width = 272, scale = 2f), {
            StudioTheme {
                CompositionLocalProvider(LocalHeaderDate provides slot) {
                    threadHeader(state, style, words, actions)
                }
            }
        }) { view ->
            fun heading() = view.chatNodes().single { SemanticsProperties.Heading in it.config }.boundsInRoot
            val before = heading()
            slot.value = HeaderDate(mutableStateOf(date), mutableStateOf(1f), mutableStateOf(StoryDate::format))
            view.settleChat()
            assertEquals(before, heading())
            val chip = view.chatNodes().single { it.chatLabel() == date.format() }
            val measured = mutableListOf<TextLayoutResult>()
            val read = checkNotNull(chip.config[SemanticsActions.GetTextLayoutResult].action)
            assertTrue(read(measured))
            val line = measured.single()
            assertEquals("29 May", line.layoutInput.text.text)
            assertTrue(!line.isLineEllipsized(0) && !line.didOverflowHeight)
            assertTrue(!before.overlaps(chip.boundsInRoot))
        }
    }

    @Test
    fun tallRelativeDatesLeaveBothRaisedIconsClearAtDoubleSize() {
        val date = mutableStateOf(StoryDate(2099, 5, 29))
        val label = mutableStateOf("Today")
        val chip = HeaderDate(date, mutableStateOf(1f), mutableStateOf({ _: StoryDate -> label.value }))
        val slot = mutableStateOf<HeaderDate?>(chip)
        val state = mutableStateOf(base.copy(online = true))
        val style = sampleStyle()
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        for (direction in LayoutDirection.entries) {
            withConversation(ChatViewport(width = 320, scale = 2f), {
                StudioTheme {
                    CompositionLocalProvider(LocalHeaderDate provides slot, LocalLayoutDirection provides direction) {
                        actions.threadHeader(state, style, words, null) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.More, "More", tint = style.palette.title.color)
                            }
                        }
                    }
                }
            }) { view ->
                for ((spoken, shown) in listOf("Today" to "Today", "昨日" to "29 May", "أمس" to "29 May")) {
                    label.value = spoken
                    view.settleChat()
                    view.assertHeaderDay(spoken, shown)
                }
            }
        }
    }

    private fun ComposeView.assertHeaderDay(
        spoken: String,
        shown: String,
    ) {
        val nodes = chatNodes()
        val day =
            nodes.single {
                val text =
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text
                (it.chatLabel() ?: text) == spoken
            }
        val calls = nodes.filter { SemanticsProperties.Disabled in it.config }
        assertEquals(2, calls.size)
        for (call in calls) {
            val box = call.boundsInRoot
            assertEquals(48f, box.width)
            assertEquals(48f, box.height)
            // The 16 dp icon sits 2 dp from the top. The pill extends 1 dp above its text.
            assertTrue(day.boundsInRoot.top - 1f >= box.top + 2f + 16f, spoken)
        }
        assertEquals(shown, day.config[SemanticsProperties.Text].single().text)
    }

    @Test
    fun fiftyRevealsDoNotTouchHeader() {
        var draws = 0
        val style = sampleStyle()
        val header = RowStyle(style.palette, { SideEffect { draws++ } }, style.typing, style.describe)
        val backing = mutableStateOf(base.copy(online = true))
        var reads = 0
        val state =
            object : State<HeaderState> {
                override val value: HeaderState
                    get() {
                        reads++
                        return backing.value
                    }
            }
        val messages = mutableStateOf(0)
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        withConversation(content = {
            Column {
                threadHeader(state, header, words, actions)
                BasicText(messages.value.toString())
            }
        }) { view ->
            val initial = draws
            val initialReads = reads
            assertTrue(initialReads > 0)
            assertTrue(initial > 0)
            repeat(50) {
                messages.value++
                view.settleChat()
                assertTrue(messages.value.toString() in view.chatTexts())
            }
            assertEquals(initial, draws)
            assertEquals(initialReads, reads)
            val nodes = view.chatNodes()
            assertEquals(2, nodes.count { it.config.getOrNull(SemanticsProperties.Disabled) != null })
            assertTrue(nodes.any { it.chatLabel() == "Contact 1 online" })
        }
    }
}
