package studio.surfaces

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.delay
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

private const val INTERVAL_MS = 1_000L

/** Keep the displayed count current and announce only the latest completed response in a burst. */
@Composable
internal fun resultCount(count: Int?) {
    val current by rememberUpdatedState(count)
    var spoken by remember { mutableStateOf(count) }
    LaunchedEffect(Unit) {
        snapshotFlow { current }.collect { latest ->
            spoken = latest
            if (latest != null) delay(INTERVAL_MS)
        }
    }
    if (count == null) return
    val words = Studio.lexicon
    val announcement = spoken?.let { words.text(LexKeys.SEARCH_COUNT, "count" to it.toString()) }
    val live =
        Modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            if (announcement != null) contentDescription = announcement
        }
    // Use one live region across both branches so a zero response cannot start a second announcement.
    val empty = count == 0
    val label = if (empty) words.text(LexKeys.SEARCH_EMPTY) else words.text(LexKeys.SEARCH_COUNT, "count" to count.toString())
    Text(
        label,
        if (empty) live.padding(Studio.dimens.space16) else live,
        style = if (empty) Studio.type.body else Studio.type.meta,
    )
}

/** Call poll at the next allowed announcement time to deliver the most recent count in a burst. */
internal class ToolsA11y {
    private var previousMs: Long? = null
    private var pending: Int? = null

    fun update(
        count: Int,
        nowMs: Long,
    ): Int? {
        pending = count
        return poll(nowMs)
    }

    fun poll(nowMs: Long): Int? {
        val value = pending ?: return null
        val last = previousMs
        if (last != null && nowMs - last < INTERVAL_MS) return null
        previousMs = nowMs
        pending = null
        return value
    }
}
