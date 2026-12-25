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
import kotlinx.coroutines.flow.Flow
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

private const val NO_RESULTS = 0
private const val SINGLE = 1
private const val INTERVAL_MS = 1_000L

/** Keep the displayed count current and announce only the latest completed response in a burst. */
@Composable
internal fun resultCount(count: Int?) {
    val current by rememberUpdatedState(count)
    var spoken by remember { mutableStateOf(count) }
    LaunchedEffect(Unit) {
        announceCounts(snapshotFlow { current }) { spoken = it }
    }
    if (count == null) return
    val words = Studio.lexicon
    val announcement = spoken?.let(words::results)
    val live =
        Modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            if (announcement != null) contentDescription = announcement
        }
    // Use one live region across both branches so a zero response cannot start a second announcement.
    val empty = count == NO_RESULTS
    val label =
        if (empty) {
            words.text(LexKeys.SEARCH_EMPTY)
        } else {
            words.results(count)
        }
    Text(
        label,
        if (empty) live.padding(Studio.dimens.space16) else live,
        style = if (empty) Studio.type.body else Studio.type.meta,
    )
}

internal fun Lexicon.results(count: Int): String =
    if (count == SINGLE) text(LexKeys.SEARCH_COUNT_ONE) else text(LexKeys.SEARCH_COUNT, "count" to count.toString())

/** The source keeps the newest response while the screen reader is speaking. */
internal suspend fun announceCounts(
    counts: Flow<Int?>,
    announce: (Int?) -> Unit,
) {
    counts.collect { latest ->
        announce(latest)
        if (latest != null) delay(INTERVAL_MS)
    }
}
