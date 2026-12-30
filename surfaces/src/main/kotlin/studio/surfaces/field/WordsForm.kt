package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import studio.engine.query.Field
import studio.kernel.Lexicon
import studio.script.model.story.RadioCall
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/** One line of a scene in words: when, and what. A line with a [mark] is one he has kept. */
private class Entry(
    val time: String,
    val line: String,
    val mark: Boolean = false,
)

/**
 * The watch as a list. Each line can be kept as long as it is the newest: what is over is over here too. So nobody
 * reads the whole evening first and chooses then.
 */
@Composable
internal fun watchWords(
    watch: Watch,
    prompt: String,
    calls: List<RadioCall>,
    hands: Hands,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Text(prompt, Modifier.padding(Studio.dimens.space16), Studio.type.body)
        val words = Studio.lexicon
        val seen =
            watch.line.seen(watch.elapsedMs).map { sight ->
                val time = watch.line.clock(sight)
                val kept = sight.frame in watch.roll.kept
                Entry(if (kept) words.text(P65Words.KEPT, "time" to time) else time, sight.line, kept)
            }
        list(seen, Modifier.weight(FULL))
        when {
            watch.given != null -> afterWatch(calls, hands.next)
            watch.asking -> enough(watch)
            else -> choices(watch, hands)
        }
    }
}

/** Keep this line, ask for the next one, or lay the camera down. */
@Composable
private fun choices(
    watch: Watch,
    hands: Hands,
) {
    val words = Studio.lexicon
    val keep = words.text(P65Words.KEEP)
    val press: () -> Unit = { watch.press()?.let(hands.feel) }
    Column(
        Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        replyLine(watch)
        if (watch.ending) {
            QuietButton(keep, press, Modifier.fillMaxWidth())
        } else {
            PrimaryButton(keep, press, Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
            hands.next?.takeUnless { watch.over }?.let {
                QuietButton(words.text(P65Words.WATCH), it, Modifier.weight(FULL))
            }
            layDown(watch, Modifier.weight(FULL))
        }
    }
}

/** The run as lines with their minutes. The order itself is the oldest of them. */
@Composable
internal fun runWords(
    draft: RaidDraft,
    run: Field.Run,
    next: (() -> Unit)?,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        list(draft.told(run, Studio.lexicon), Modifier.weight(FULL))
        runBar(draft.clock, more = true, next)
    }
}

/** What happened stands before what was said about it. */
private fun RaidDraft.told(
    run: Field.Run,
    words: Lexicon,
): List<Entry> {
    val calls = run.calls().take(voices.said)
    val steps = run.moments.map { it.step }
    val seen = run.moments.filter { it.step.minute <= clock.minute }.groupBy { it.step.minute }
    return listOf(Entry(words.minutes(NONE), sentence(words))) +
        seen.flatMap { (minute, moments) ->
            val time = words.minutes(minute)
            val said = moments.flatMap { it.calls }.filter(calls::contains)
            val line = words.minute(moments.map { it.step }, brief, steps.filter { it.minute < minute })
            listOf(Entry(time, line)) + said.map { Entry(time, it.words) }
        }
}

/** The newest stands on top and is read out by itself. Whoever wants to know what was before goes down. */
@Composable
private fun list(
    entries: List<Entry>,
    modifier: Modifier,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(entries.size) { scroll.scrollTo(NONE) }
    Column(
        modifier.fillMaxWidth().verticalScroll(scroll).padding(Studio.dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
    ) {
        entries.asReversed().forEachIndexed { age, entry -> line(entry, newest = age == NONE) }
    }
}

@Composable
private fun line(
    entry: Entry,
    newest: Boolean,
) {
    val colors = Studio.colors
    val spoken = Modifier.semantics(mergeDescendants = true) {}
    Column(if (newest) spoken.liveRegion(polite = true) else spoken) {
        Text(entry.time, style = Studio.type.mono, color = if (entry.mark) colors.accent else colors.onSurfaceMedium)
        Text(
            entry.line,
            style = Studio.type.body,
            color = if (newest) colors.onSurfaceHigh else colors.onSurfaceMedium,
        )
    }
}

private const val FULL = 1f
private const val NONE = 0
