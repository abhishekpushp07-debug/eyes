package studio.ui.phone.clock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.kernel.Lexicon
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text

private const val SECOND_MS = 1_000L
private const val MINUTE = 60
private const val STILL_SECONDS = 120
private const val TWO_DIGITS = 2
private const val THREE_TIMES = 3

/**
 * Beside the first countdown of a title the player says how time shall run for him. The clock stands until he has.
 * Closing the sheet takes the one that stands first. Whoever needs time finds it given, and here the way back.
 */
@Composable
public fun FirstCountdown(
    time: PlayerTime,
    state: DirectorState,
    choose: (TimePolicy) -> Unit,
    content: @Composable () -> Unit,
) {
    val written = state.countdownMs?.takeIf { !time.met }
    val take by rememberUpdatedState(choose)
    val lex = Studio.lexicon
    val sheet =
        remember(written, time, lex) {
            written?.let { ms -> BottomSheet(lex.text(time.heading)) { threeWays(time, ms, lex) { take(it) } } }
        }
    OverlayHost(sheet, { take(time.suggested) }, content = content)
}

private val PlayerTime.heading: String
    get() = if (needsTime && chosen == null) P64Words.CLOCK_STANDS else P64Words.CLOCK_RUNS

@Composable
private fun threeWays(
    time: PlayerTime,
    written: Long,
    lex: Lexicon,
    choose: (TimePolicy) -> Unit,
) {
    val space = Studio.dimens
    Column(
        Modifier.padding(space.space16),
        Arrangement.spacedBy(space.space8),
    ) {
        for (policy in TimePolicy.entries.sortedByDescending { it == time.suggested }) {
            val mine = Modifier.semantics { selected = policy == time.suggested }
            OptionChip(policy.described(written, lex), { choose(policy) }, mine)
        }
        Text(lex.text(P64Words.CLOCK_LATER), style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
    }
}

/** Named by what it means here and now: twenty seconds, sixty, or no clock at all. */
internal fun TimePolicy.described(
    writtenMs: Long,
    lex: Lexicon,
): String =
    when (this) {
        TimePolicy.Standard -> lex.text(P64Words.CLOCK_STANDARD, "time" to lex.length(writtenMs))
        TimePolicy.Extended -> lex.text(P64Words.CLOCK_EXTENDED, "time" to lex.length(writtenMs * THREE_TIMES))
        TimePolicy.Untimed -> lex.text(P64Words.CLOCK_UNTIMED)
    }

private fun Lexicon.length(ms: Long): String {
    val seconds = (ms + SECOND_MS.dec()) / SECOND_MS
    if (seconds <= STILL_SECONDS) return text(P64Words.CLOCK_SECONDS, "count" to seconds.toString())
    val rest = (seconds % MINUTE).toString().padStart(TWO_DIGITS, '0')
    return text(P64Words.CLOCK_MINUTES, "count" to "${seconds / MINUTE}:$rest")
}
