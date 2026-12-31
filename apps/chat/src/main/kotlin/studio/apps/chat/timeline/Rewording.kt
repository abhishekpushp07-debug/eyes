package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.util.lerp
import studio.apps.chat.live.ChatPlayback
import studio.engine.edit.editedAt
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import studio.engine.query.Timeline as Frame

private const val REWORD_MS = 180
private const val OLD = 0f
private const val NEW = 1f
private const val ORIGIN = 0
private const val DAY_MINUTES = 1440L

/** The last change of a message. A story need not give it a minute. */
@Immutable
internal data class Reworded(
    val at: StoryInstant?,
)

internal fun Frame.rows(
    before: Before,
    playback: ChatPlayback?,
    thread: ThreadId,
): RevealedRows {
    val view =
        playback
            ?.session
            ?.state
            ?.value
            ?.view
    val said = view?.let { before.echoes?.tonight(it) }.orEmpty()
    return RevealedRows(this, before.rows, view?.editedAt(OpContext.InThread(thread)).orEmpty(), said, before.echoes)
}

/** After [sent]. A minute of the same day stands alone, as on any clock. */
internal fun Lexicon.edited(
    change: Reworded,
    sent: StoryInstant?,
): String {
    val at = change.at ?: return text(P63Words.EDITED)
    val time = if (at.far(sent)) "${at.date.format()}, ${at.clock.format()}" else at.clock.format()
    return text(P63Words.MESSAGE_EDITED, "time" to time)
}

internal fun Lexicon.spokenEdit(
    change: Reworded,
    sent: StoryInstant?,
): String {
    val at = change.at ?: return text(P63Words.EDITED)
    val key = if (at.far(sent)) P63Words.MESSAGE_EDITED_AT else P63Words.A11Y_EDITED
    return text(key, "time" to at.clock.format(), "date" to at.date.format())
}

private fun StoryInstant.far(sent: StoryInstant?) = sent != null && this - sent >= DAY_MINUTES

/**
 * New words push what follows down, and every line above them stays where it is. At the newest edge there is no room below:
 * there it comes from above, or the last line would slip under the composer.
 */
@Stable
internal class RowGrowth(
    private val state: LazyListState,
    private val rows: () -> Timeline<*>,
    private val held: () -> Boolean,
) {
    /** In the callback of a frame: the rows are the ones that stand there, and the list moves with them. */
    fun step(
        key: Long,
        by: Int,
    ) {
        if (moves(key, by)) state.dispatchRawDelta(by.toFloat())
    }

    /**
     * While the new words are composed. New rows can come with them, so the first line in sight is known by its key alone.
     * To ask for a place stops a list that runs on by itself, so there nothing is asked. A list that he holds stays in his hand.
     */
    fun atOnce(
        key: Long,
        by: Int,
    ) {
        val runsOn = state.isScrollInProgress && !held()
        if (runsOn || !moves(key, by)) return
        val first = state.layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size > ORIGIN } ?: return
        val now = rows()
        val index = (first.index until now.size).firstOrNull { now.key(it) == first.key } ?: return
        state.requestScrollToItem(index, by - first.offset)
    }

    /** A bubble whose top is out of sight grows out of sight, and what he sees stands still by itself. */
    private fun moves(
        key: Long,
        by: Int,
    ): Boolean {
        if (by == ORIGIN || !state.canScrollBackward) return false
        val layout = state.layoutInfo
        return layout.visibleItemsInfo.any { it.key == key && it.offset + it.size <= layout.viewportEndOffset }
    }
}

internal val LocalRowGrowth = staticCompositionLocalOf<RowGrowth?> { null }

/** The words that stood there before, for as long as they are still going. */
@Stable
internal class Rewording(
    val before: PreparedBubble<TextLayoutResult>,
    still: Boolean,
) {
    private val amount = Animatable(if (still) NEW else OLD)
    val share: Float get() = amount.value
    val over: Boolean get() = share == NEW

    suspend fun run(
        height: Int,
        grown: (Int) -> Unit,
    ) {
        val start = before.layout.size.height
        var last = start
        amount.animateTo(NEW, MotionTokens.timed(REWORD_MS)) {
            val next = lerp(start, height, value)
            grown(next - last)
            last = next
        }
    }
}

private class Standing {
    var bubble: PreparedBubble<TextLayoutResult>? = null
}

/** Null until the words of a bubble change while it stands there. A row that comes into sight has its last words at once. */
@Composable
internal fun rememberRewording(next: PreparedBubble<TextLayoutResult>): Rewording? {
    val still = Studio.reduceMotion
    val growth = LocalRowGrowth.current
    val row = next.input.key
    val standing = remember(row) { Standing() }
    val change = remember(standing, next.input.body) { standing.bubble?.let { Rewording(it, still) } }
    SideEffect {
        val old = standing.bubble
        if (still && old != null && old.input.body != next.input.body) {
            growth?.atOnce(row, next.layout.size.height - old.layout.size.height)
        }
        standing.bubble = next
    }
    if (change != null) {
        LaunchedEffect(change) { if (!change.over) change.run(next.layout.size.height) { growth?.step(row, it) } }
    }
    return change
}

/** As large as the words need, on the way from the old ones to the new ones. */
internal fun Modifier.bubbleSize(
    size: PixelSize,
    change: Rewording?,
): Modifier =
    layout { content, limits ->
        val from = change?.before?.layout?.size ?: size
        val share = change?.share ?: NEW
        val width = limits.constrainWidth(lerp(from.width, size.width, share))
        val height = limits.constrainHeight(lerp(from.height, size.height, share))
        val child = content.measure(Constraints.fixed(width, height))
        layout(width, height) { child.place(ORIGIN, ORIGIN) }
    }
