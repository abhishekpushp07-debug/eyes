package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.LayoutWindow
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.TextRole
import studio.apps.chat.timeline.TimeMark
import studio.apps.chat.timeline.conversationBudget
import studio.apps.chat.timeline.rememberRowLayouts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

// Explicit viewport dimensions and fixture counts are the inputs to these checks.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class RowLayoutsTest {
    private val window = mutableStateOf(LayoutWindow(400, 1f, 1f, 0))
    private val regular = TextStyle(fontSize = 16.sp)
    private val large = TextStyle(fontSize = 34.sp)
    private val bold = SpanStyle(fontWeight = FontWeight.Bold)
    private lateinit var cache: RowLayouts<TextLayoutResult>

    private fun withLayouts(check: (ComposeView) -> Unit) {
        withConversation(content = {
            val size = window.value
            CompositionLocalProvider(LocalDensity provides Density(size.density, size.fontScale)) {
                cache =
                    rememberRowLayouts(
                        size.width,
                        size.styleRevision,
                        conversationBudget,
                        style = { if (it.role == TextRole.BODY && it.style == 1) large else regular },
                        annotated = {
                            if (it.role == TextRole.BODY && it.style == 2) {
                                buildAnnotatedString {
                                    append(it.text)
                                    addStyle(bold, 0, length)
                                }
                            } else {
                                AnnotatedString(it.text)
                            }
                        },
                    )
            }
        }, check = check)
    }

    private fun row(index: Int) = BubbleInput(index.toLong(), "Row $index", null, "Sent $index")

    @Test
    fun scrollingBackOverThreeHundredDistinctMessagesNeverMeasuresTwice() {
        withLayouts {
            // Replay each trip to older messages while its 600 distinct texts still fit.
            val trips = List(2_000, ::row).chunked(300)
            for (trip in trips) {
                cache.prefetch(trip.take(24))
                trip.forEach(cache::prepare)
                assertNull(cache.cached(trip.first()))
                val misses = cache.textMisses
                for (viewport in trip.asReversed().chunked(12)) {
                    cache.prefetch(viewport)
                    viewport.forEach { assertNotNull(cache.cached(it)) }
                }
                assertEquals(misses, cache.textMisses)
            }
            assertEquals(4_000, cache.textMisses)
            assertEquals(4_000 - trips.size * 36 * 2, cache.textHits)
            assertEquals(36, cache.retainedRows)
            assertEquals(600, cache.retainedTexts)
        }
    }

    @Test
    fun plainStyledAndAnnotatedGlyphsShareTheSameEvictionBudget() {
        withLayouts {
            val input = row(0).copy(body = "🙂")
            val plain = cache.prepare(input)
            val sized = cache.prepare(input.copy(style = 1))
            val styled = cache.prepare(input.copy(style = 2))
            assertEquals(regular.fontSize, plain.body.layoutInput.style.fontSize)
            assertEquals(large.fontSize, sized.body.layoutInput.style.fontSize)
            assertEquals(
                bold,
                styled.body.layoutInput.text.spanStyles
                    .single()
                    .item,
            )
            assertSame(plain.meta, styled.meta)
            assertEquals(4, cache.textMisses)
            (1..298).forEach { cache.prepare(row(it)) }
            assertEquals(600, cache.retainedTexts)
            assertSame(styled.body, cache.prepare(input.copy(style = 2)).body)
            cache.prepare(row(299))
            assertNotSame(plain.body, cache.prepare(input).body)
            assertSame(styled.body, cache.prepare(input.copy(style = 2)).body)
        }
    }

    @Test
    fun delayedTimeReservesSpaceBeforeTheTimeAndReceipt() {
        withLayouts { view ->
            val plain = BubbleInput(1L, "Message", null, "14:23")
            val ordinary = cache.prepare(plain, ticks = true)
            val delayed = cache.prepare(plain.copy(mark = TimeMark.SET), ticks = true)
            val clock = assertNotNull(delayed.layout.clock)
            assertNull(ordinary.layout.clock)
            assertEquals(14, delayed.layout.meta.x - clock.x)
            assertEquals(14, delayed.layout.size.width - ordinary.layout.size.width)
            assertEquals(ordinary.layout.size.height, delayed.layout.size.height)
            assertSame(ordinary.body, delayed.body)
            val width = ordinary.meta.layoutInput.constraints.maxWidth
            assertEquals(width - 14, delayed.meta.layoutInput.constraints.maxWidth)
            window.value = window.value.copy(width = 50)
            view.layoutChat()
            assertNull(cache.prepare(plain.copy(mark = TimeMark.SET), ticks = true).layout.clock)
        }
    }

    @Test
    fun typingRevealReusesItsRowUntilTheLayoutWindowChanges() {
        withLayouts { view ->
            val arriving = row(2001)
            val prepared = cache.prepare(arriving)
            assertSame(prepared, cache.cached(arriving))
            assertEquals(2, cache.textMisses)
            assertNull(cache.cached(arriving.copy(body = "Edited")))
            window.value = window.value.copy(width = 300)
            view.layoutChat()
            assertNull(cache.cached(arriving))
            assertEquals(0, cache.retainedTexts)
            cache.prepare(arriving)
            window.value = window.value.copy(fontScale = 1.5f)
            view.layoutChat()
            assertEquals(0, cache.retainedRows)
            assertEquals(0, cache.retainedTexts)
            assertEquals(
                1.5f,
                cache
                    .prepare(arriving)
                    .body.layoutInput.density.fontScale,
            )
        }
    }
}
