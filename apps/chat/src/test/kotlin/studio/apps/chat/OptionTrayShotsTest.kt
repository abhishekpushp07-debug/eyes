package studio.apps.chat

import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.replyChips
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// PhoneSmall, large text, 45-word choice and a disabled retry option.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class OptionTrayShotsTest {
    @Test
    fun longChoicesUseAScrollableTrayAndLeaveTheLastMessageVisible() {
        val style = sampleComposer(false)
        val options = mutableStateOf(listOf(ReplyOption("Short", "Short")))
        var lastTop = 0f
        var lastHeight = 0f
        withConversation(ChatViewport(scale = 1.3f), content = {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomStart) {
                    Box(
                        Modifier.fillMaxWidth().height(52.dp).onGloballyPositioned {
                            lastTop = it.boundsInRoot().top
                            lastHeight = it.size.height.toFloat()
                        },
                    )
                }
                replyChips(options.value.toPersistentList(), style, "Replies", "Already said") {}
            }
        }) { view ->
            for (size in 2..4) {
                options.value =
                    List(size) { ReplyOption(if (it == 1) "word ".repeat(45) else "Option $it", "line", it != 0) }
                view.layoutChat()
                assertEquals(52f, lastHeight)
                assertTrue(
                    lastTop > 0f && lastTop + lastHeight <= 640f - size * 48,
                    "Top=$lastTop, height=$lastHeight, options=$size",
                )
            }
        }
    }

    @Test
    fun anAnswerBelowTheEdgeAnnouncesItselfUntilItIsReached() {
        val style = sampleComposer(false)
        val options = mutableStateOf(List(4) { ReplyOption("Answer $it " + "word ".repeat(15), "line") })
        withConversation(ChatViewport(360, 640, 1.3f), content = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                replyChips(options.value.toPersistentList(), style, "Replies", "Already said") {}
            }
        }) { view ->
            val tray = view.chatNodes().single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
            assertTrue(view.marked(style.accent.toArgb()))
            assertTrue(checkNotNull(tray.config[SemanticsActions.ScrollBy].action)(0f, 1_000f))
            view.settleChat(60)
            assertFalse(view.marked(style.accent.toArgb()))
            options.value = options.value.take(2)
            view.layoutChat()
            assertFalse(view.marked(style.accent.toArgb()))
        }
    }

    @Test
    fun theFirstDrawAfterResizeUsesTheMeasuredOverflow() {
        val style = sampleComposer(false)
        val options = List(2) { ReplyOption("Answer $it", "line") }.toPersistentList()
        withConversation(ChatViewport(360, 160, 1.3f), content = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                replyChips(options, style, "Replies", "Already said") {}
            }
        }) { view ->
            val color = style.accent.toArgb()
            assertTrue(view.marked(color))
            for (height in listOf(640, 160)) {
                view.measure(
                    MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
                )
                view.layout(0, 0, 360, height)
                assertEquals(height == 160, view.marked(color))
                view.settleChat()
            }
        }
    }

    /** The arrow in the middle of the lower edge. */
    private fun ComposeView.marked(color: Int): Boolean {
        val shot = captureChat()
        val edge = (shot.height - 20 until shot.height - 2).flatMap { y -> (170..190).map { shot.getPixel(it, y) } }
        return edge.any { pixel -> near(pixel, color) }
    }

    @Test
    fun largeTypeCanScrollToAndChooseTheFinalLongOption() {
        val options = List(4) { index -> ReplyOption("Option $index " + "word ".repeat(45), "line", index != 0) }
        val style = sampleComposer(false)
        var picked: Int? = null
        withConversation(ChatViewport(360, 640, 1.3f), content = {
            replyChips(options.toPersistentList(), style, "Replies", "Already said") { picked = it }
        }) { view ->
            val tray =
                view.chatNodes().single {
                    it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) !=
                        null
                }
            val range = tray.config[SemanticsProperties.VerticalScrollAxisRange]
            assertTrue(range.maxValue() > 0f)
            val scroll = checkNotNull(tray.config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(0f, range.maxValue()))
            view.settleChat(60)
            view.layoutChat()
            assertTrue(range.value() > 0f)
            SemanticDriver(view).tap(options.last().label)
            assertEquals(3, picked)
        }
    }
}
