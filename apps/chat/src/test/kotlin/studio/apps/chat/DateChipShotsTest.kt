package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.awaitCancellation
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.InlineDates
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.dateChip
import studio.apps.chat.timeline.floatingDateChip
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.rememberTopDay
import studio.kernel.StoryDate
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Test geometry at mdpi. Ten 50 px rows move the viewport by exactly 500 px.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DateChipShotsTest {
    private var compositions = 0
    private val day = StoryDate(2024, 2, 28)

    @Test
    fun sameDayScrollDoesNotRecomposeTheDateLabel() {
        val rows = Timeline((1L..100L).toList(), { it }, { RowKind.BUBBLE })
        var list: LazyListState? = null
        withConversation(content = {
            val state = rememberTimelineState(rows, null)
            SideEffect { list = state }
            Box {
                conversationTimeline(rows, state) { Spacer(Modifier.fillMaxWidth().height(50.dp)) }
                topLabel(state)
            }
        }) { view ->
            view.layoutChat()
            val state = checkNotNull(list)
            val count = compositions
            assertTrue(count > 0)
            assertEquals(Color.Magenta.toArgb(), view.captureChat().getPixel(30, 2))
            state.requestScrollToItem(10)
            view.layoutChat()
            assertEquals(10, state.firstVisibleItemIndex)
            assertEquals(count, compositions)
            state.requestScrollToItem(60)
            view.layoutChat()
            assertTrue(compositions > count)
        }
    }

    @Test
    fun anInlineDateReplacesTheFloatingCopyUntilItLeavesTheScreen() {
        val rows = Timeline((1L..40L).toList(), { it }, { RowKind.BUBBLE })
        lateinit var state: LazyListState
        val dates = InlineDates()
        var floating: StoryDate? = day
        withConversation(ChatViewport(height = 500), content = {
            state = rememberTimelineState(rows, null)
            conversationTimeline(rows, state) { key ->
                val marker = if (key == 1L) dates.track(key) else Modifier
                Spacer(Modifier.fillMaxWidth().height(50.dp).then(marker))
            }
            val current = rememberTopDay(state, dates) { day }.value
            SideEffect { floating = current }
        }) { view ->
            view.layoutChat()
            assertEquals(day, floating)
            state.requestScrollToItem(rows.size.dec())
            view.layoutChat()
            assertEquals(null, floating)
            state.requestScrollToItem(0)
            view.layoutChat()
            assertEquals(day, floating)
        }
    }

    @Test
    fun theMessagesEndBelowTheFloatingDateWhileItIsShown() {
        val rows = Timeline((1L..40L).toList(), { it }, { RowKind.BUBBLE })
        lateinit var state: LazyListState
        val moving = mutableStateOf(false)
        var paper = 0
        withConversation(content = {
            StudioTheme {
                state = rememberTimelineState(rows, null)
                paper = Studio.colors.surface0.toArgb()
                Box(Modifier.fillMaxSize()) {
                    conversationTimeline(rows, state) {
                        Spacer(Modifier.fillMaxWidth().height(50.dp).background(Color.Magenta))
                    }
                    val top = Modifier.align(Alignment.TopCenter)
                    floatingDateChip(state, { day }, top, InlineDates()) { Pill(it.format()) }
                }
                if (moving.value) LaunchedEffect(Unit) { state.scroll { awaitCancellation() } }
            }
        }) { view ->
            view.layoutChat()
            assertEquals(Color.Magenta.toArgb(), view.captureChat().getPixel(2, 4))
            moving.value = true
            view.layoutChat()
            assertEquals(paper, view.captureChat().getPixel(2, 4))
            moving.value = false
            view.settleChat(80)
            assertEquals(Color.Magenta.toArgb(), view.captureChat().getPixel(2, 4))
        }
    }

    @Composable
    private fun topLabel(state: LazyListState) {
        val current = rememberTopDay(state, inlineDates = null) { if (it > 50) day else day.copy(day = 27) }.value
        if (current != null) {
            SideEffect { compositions++ }
            dateChip(current.format(), PillStyle(Color.Magenta, TextStyle.Default))
        }
    }
}
