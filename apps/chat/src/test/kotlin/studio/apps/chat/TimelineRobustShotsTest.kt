package studio.apps.chat

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.Region
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleShape
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.PreparedBubble
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.TextRole
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.messageInk
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Seven synthetic layouts at three font scales. Capture all scroll pages for unusually tall messages.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelineRobustShotsTest {
    private val sample = BubbleInput(1, "Short sample", null, "12:35")
    private val split = sample.copy(key = 7, body = "A narrow window ".repeat(10))
    private val cases =
        listOf(
            sample.copy(body = "words ".repeat(100)),
            sample.copy(key = 2, body = "x".repeat(90)),
            sample.copy(key = 3, body = "    \n  "),
            sample.copy(key = 4, body = "A mixed line नमस्ते with 🙂"),
            sample.copy(key = 5, name = "Name".repeat(10)),
            sample.copy(key = 6, meta = "Wednesday, 11:59 in the evening"),
            split,
        )
    private val active = mutableStateOf(sample)
    private var current: PreparedBubble<TextLayoutResult>? = null
    private var scroll: ScrollState? = null
    private var outline = Region()

    @Composable
    private fun display() {
        StudioTheme(dark = false, reduceMotion = true) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { sampleBubble() }
        }
    }

    @Composable
    private fun sampleBubble() {
        val ink = Studio.colors.messageInk(outgoing = false)
        val type = Studio.type
        val row = active.value
        val cache =
            rememberRowLayouts(width(row), 0, RowCacheBudget(2, 8), style = {
                when (it.role) {
                    TextRole.BODY -> type.body
                    TextRole.META -> type.meta
                    TextRole.NAME -> type.label
                }
            })
        val prepared = cache.prepare(row)
        val shapes = rememberBubblePaths()
        val corners = BubbleSpec.corners(false, true, 1f)
        val path = shapes.outline(BubbleShape(prepared.layout.size, corners))
        val state = rememberScrollState()
        SideEffect {
            scroll = state
            current = prepared
            val size = prepared.layout.size
            outline =
                Region().apply {
                    setPath(path.asAndroidPath(), Region(Rect(0, 0, size.width, size.height)))
                }
        }
        Box(Modifier.verticalScroll(state)) {
            conversationBubble(prepared, BubbleStyle(corners, ink, "Text"), shapes)
        }
    }

    @Test
    fun phoneSmallContainsTheTextAndMetaAcrossAllScales() {
        var verified = 0
        for (scale in listOf(1f, 1.3f, 1.5f)) {
            withConversation(ChatViewport(scale = scale), { display() }) { view ->
                for (row in cases) {
                    active.value = row
                    view.layoutChat()
                    val prepared = checkNotNull(current)
                    assertEquals(row, prepared.input)
                    verifyGeometry(prepared)
                    verifyPixels(view, checkNotNull(scroll))
                    verified++
                }
            }
        }
        assertEquals(21, verified)
    }

    @Test
    fun verifyRobustMessageFrames() {
        for (scale in listOf(1f, 1.3f, 1.5f)) {
            for (row in cases) {
                active.value = row
                val config = ShotConfig.PhoneSmall.copy(widthDp = width(row), fontScale = scale)
                Shot.capture("timeline-robust-${row.key}", config) { display() }
            }
        }
    }

    private fun width(row: BubbleInput): Int = if (row == split) 280 else 360

    private fun verifyGeometry(row: PreparedBubble<TextLayoutResult>) {
        val layout = row.layout
        assertTrue(layout.size.width <= width(row.input) * 0.8)
        assertFalse(row.body.hasVisualOverflow)
        assertFalse(row.meta.hasVisualOverflow)
        row.name?.let {
            assertFalse(it.hasVisualOverflow)
            assertTrue(layout.name.y + it.size.height <= layout.body.y)
        }
        assertTrue(layout.meta.x + row.meta.size.width <= layout.size.width)
        assertTrue(layout.meta.y + row.meta.size.height <= layout.size.height)
        if (layout.sharedLine) {
            val right = row.body.getLineRight(row.body.lineCount - 1)
            assertTrue(layout.body.x + right <= layout.meta.x)
        } else {
            assertTrue(layout.body.y + row.body.size.height <= layout.meta.y)
        }
    }

    private fun verifyPixels(
        view: ComposeView,
        state: ScrollState,
    ) {
        state.dispatchRawDelta(-state.value.toFloat())
        var inkCount = 0
        do {
            view.layoutChat()
            val image = view.captureChat()
            val offset = state.value
            inkCount += countInside(image, offset)
            image.recycle()
            if (offset >= state.maxValue) break
            assertTrue(state.dispatchRawDelta(view.height.toFloat()) > 0f)
        } while (true)
        assertTrue(inkCount > 0)
    }

    private fun countInside(
        image: Bitmap,
        offset: Int,
    ): Int {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        var count = 0
        for ((index, pixel) in pixels.withIndex()) {
            if (android.graphics.Color.alpha(pixel) < 128 || android.graphics.Color.red(pixel) > 100) continue
            val x = index % image.width
            val y = offset + index / image.width
            assertTrue(outline.contains(x, y), "Text pixel outside the bubble at ($x, $y)")
            count++
        }
        return count
    }
}
