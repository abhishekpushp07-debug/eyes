package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.AssetId
import studio.script.model.story.SoundBench
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons

/**
 * What the app remembers of the player, for every later day and every title: whether "Aa" was [asked] for or sent away, null
 * while it was never touched, and whether a voice note was ever read instead of played. [ask] keeps a new choice.
 */
@Immutable
public class BenchWords(
    internal val asked: Boolean?,
    internal val readsNotes: Boolean,
    internal val ask: (Boolean) -> Unit,
)

/** What the phone lends to a bench. [titleSilent] is true while the player has turned off the voices of the game. */
@Stable
public class BenchPhone(
    internal val sounds: @Composable () -> BenchSounds,
    internal val pictures: BenchPictures,
    internal val titleSilent: @Composable () -> Boolean,
    internal val words: @Composable () -> BenchWords,
)

/** What stays while the episode is played: every recording as it was left. */
@Stable
internal class BenchMemory {
    private val desks = mutableMapOf<AssetId, BenchDesk>()

    /** [shown] is asked only for a recording that was never on the bench. What was shown once stays shown. */
    fun desk(
        note: AssetId,
        shown: () -> List<SoundBench>,
    ): BenchDesk? = desks[note] ?: shown().firstOrNull { it.note == note }?.let(::BenchDesk)?.also { desks[note] = it }
}

/** What a question adds to the bench: something [over] the strip, a [rail] below the map as wide as it, and the [bar] that answers. */
@Immutable
internal class BenchForm(
    val over: @Composable () -> Unit = {},
    val rail: @Composable () -> Unit = {},
    val bar: @Composable () -> Unit,
)

/**
 * The bench: the recording above, what sounds in it below, and everything a thumb moves at the bottom, where it never shifts.
 * The question itself stands in the bar of the phone.
 */
@Composable
internal fun benchScreen(
    desk: BenchDesk,
    phone: BenchPhone,
    form: BenchForm,
) {
    val sounds = phone.sounds()
    DisposableEffect(desk, sounds) {
        desk.open(sounds)
        onDispose { desk.close() }
    }
    LaunchedEffect(desk.audio) { desk.audio?.let { desk.follow(it) } }
    val words = phone.words()
    val reasons = rememberWordReasons(phone.titleSilent(), words)
    val scene = rememberScene(desk, phone.pictures)
    val hands = { desk.hands }
    val kinds =
        remember(desk) {
            desk.bench.layers
                .map { it.kind }
                .sorted()
                .toPersistentList()
        }
    val side = Modifier.padding(horizontal = Studio.dimens.space16)
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        recording(Modifier.weight(WHOLE), {
            strip(scene, desk.reel, hands, Modifier.fillMaxSize()) { desk.mark }
            form.over()
        }) { if (reasons.shown) sounding(desk, reasons, side.padding(vertical = Studio.dimens.space8)) }
        Row(side.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            playKey(desk)
            Column(Modifier.weight(WHOLE)) {
                stripMap(scene, desk.reel, hands) { desk.mark }
                form.rail()
            }
            wordsSwitch(reasons, { words.ask(!reasons.shown) })
        }
        faders(kinds, hands, desk::set, side.padding(vertical = Studio.dimens.space8).edgesAreOurs())
        Column(side.padding(bottom = Studio.dimens.space12)) { form.bar() }
    }
}

/** The strip takes what the words leave, but never less than a finger needs. Then the two of them scroll, and only they. */
@Composable
private fun recording(
    modifier: Modifier,
    strip: @Composable () -> Unit,
    words: @Composable () -> Unit,
) = Layout(
    {
        Box { strip() }
        Box { words() }
    },
    modifier.verticalScroll(rememberScrollState()),
) { (above, below), room ->
    val said = below.measure(Constraints.fixedWidth(room.maxWidth))
    val high = (room.minHeight - said.height).coerceAtLeast(LEAST.dp.roundToPx())
    val tape = above.measure(Constraints.fixed(room.maxWidth, high))
    layout(room.maxWidth, high + said.height) {
        tape.place(FIRST, FIRST)
        said.place(FIRST, high)
    }
}

@Composable
private fun rememberScene(
    desk: BenchDesk,
    pictures: BenchPictures,
): StripScene {
    val inks = rememberInks(desk.bench, desk.reel, pictures)
    val colors = Studio.colors
    return remember(inks, colors) { StripScene(desk.bench, inks, colors.surface1, colors.outline) }
}

/** Read apart from the screen: while the strip runs only these words are written anew, and only when they change. */
@Composable
private fun sounding(
    desk: BenchDesk,
    reasons: WordReasons,
    modifier: Modifier,
) {
    val page by remember(desk) {
        derivedStateOf { desk.bench.page(desk.reel.placeMs, desk.run == BenchRun.RUNS, desk.hands.mix()) }
    }
    val aloud = desk.run != BenchRun.RUNS || reasons.titleSilent || reasons.phone.silent
    writtenSound(desk.bench, page, aloud, modifier)
}

@Composable
private fun playKey(desk: BenchDesk) {
    if (desk.run == BenchRun.BROKEN) return
    val runs = desk.run == BenchRun.RUNS
    Pressable(desk::press, description = Studio.lexicon.text(if (runs) P62Words.PAUSE else P62Words.PLAY)) {
        Icon(if (runs) Icons.Pause else Icons.Play, null, Modifier.size(Studio.dimens.space24), Studio.colors.accent)
    }
}

private const val LEAST = 112
