package studio.apps.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.artPlaceholderView
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.TextRole
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TimelineAnchor
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberEmojiTypography
import studio.apps.chat.timeline.rememberRowLayouts
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import java.util.concurrent.ForkJoinPool

private const val ROWS = 2_000
private const val MIDDLE = 1_000L
private const val LIST_ID = "chat_timeline"
private const val OFFSET = 0
private const val PLAIN = 0L
private const val MEDIA_WIDTH = 640
private const val MEDIA_HEIGHT = 360
private const val MEDIA_FRACTION = 0.72f
private const val LAYOUTS = 36
private const val TEXTS = 128

/** Synthetic data only. No account, title loading, network or saved state participates in this run. */
internal class ScrollSample(
    val input: BubbleInput,
    val kind: RowKind,
    val outgoing: Boolean,
)

@Suppress("MagicNumber") // Fixed distribution, variant counts and timestamp cycle for the device trace.
internal fun scrollSamples(): Timeline<ScrollSample> {
    val rows =
        (1..ROWS).map { id ->
            val kind =
                when {
                    id % 17 == 0 -> RowKind.MEDIA
                    id % 13 == 0 -> RowKind.PILL
                    else -> RowKind.BUBBLE
                }
            val body =
                when {
                    kind == RowKind.MEDIA -> "Photo"
                    kind == RowKind.PILL -> "Member joined"
                    id % 11 == 0 -> "🙂 👋"
                    else -> "Message ${id % 120}. " + "We can meet by the station. ".repeat(id % 5)
                }
            val minute = (id % 60).toString().padStart(2, '0')
            ScrollSample(BubbleInput(id.toLong(), body, null, "09:$minute"), kind, id % 2 == 0)
        }
    return Timeline(rows, { it.input.key }, { it.kind })
}

/** Start in the middle so all ten flings have room to move a reversed conversation. */
@Composable
public fun BenchmarkConversation() {
    StudioTheme {
        val app = LocalContext.current.packageName
        val screen =
            Modifier
                .fillMaxSize()
                .background(
                    Studio.colors.surface0,
                ).padding(horizontal = Studio.dimens.space12)
        BoxWithConstraints(screen.semantics { testTagsAsResourceId = true }) {
            val width = constraints.maxWidth
            mediaTheme { scrollingRows(width, Modifier.testTag("$app:id/$LIST_ID")) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun scrollingRows(
    width: Int,
    modifier: Modifier,
) {
    val rows = remember { scrollSamples() }
    val list =
        remember(rows) {
            val initial = checkNotNull(rows.resolve(TimelineAnchor(MIDDLE, OFFSET)))
            LazyListState(initial.index, initial.offsetPx)
        }
    val paths = rememberBubblePaths()
    val type = Studio.type
    val emoji = rememberEmojiTypography(ForkJoinPool.commonPool()::execute)
    val cache =
        rememberRowLayouts(width, PLAIN, RowCacheBudget(LAYOUTS, TEXTS), style = { key ->
            if (key.role == TextRole.META) type.meta else emoji.measurement(key, type.body)
        })
    val incoming = benchmarkStyle(false)
    val outgoing = benchmarkStyle(true)
    conversationTimeline(rows, list, modifier) { sample ->
        val input = sample.input
        val align = if (sample.outgoing) Alignment.CenterEnd else Alignment.CenterStart
        Box(Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4), contentAlignment = align) {
            when (sample.kind) {
                RowKind.PILL -> {
                    Pill(input.body)
                }

                RowKind.MEDIA -> {
                    val card =
                        remember(
                            input,
                        ) { ArtPlaceholder(input.key.toString(), MEDIA_WIDTH, MEDIA_HEIGHT, input.body, input.meta) }
                    artPlaceholderView(card, false, Modifier.fillMaxWidth(MEDIA_FRACTION))
                }

                else -> {
                    val style = if (sample.outgoing) outgoing else incoming
                    conversationBubble(cache.prepare(input), emoji.bubble(input, style), paths)
                }
            }
        }
    }
}

@Composable
private fun benchmarkStyle(outgoing: Boolean): BubbleStyle {
    val ink = Studio.colors
    val density = LocalDensity.current.density
    return remember(ink, density, outgoing) {
        val accent = ink.accent.value.toLong()
        val body = if (outgoing) ink.onBubbleOut else ink.onBubbleIn
        val background = if (outgoing) ink.bubbleOut else ink.bubbleIn
        val paint =
            BubbleInk(background.value.toLong(), accent, body.value.toLong(), ink.onSurfaceLow.value.toLong(), accent)
        BubbleStyle(BubbleSpec.corners(outgoing, true, density), paint, "Message")
    }
}
