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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundHour
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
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
    internal val rooms: @Composable () -> RoomSounds,
    internal val pictures: BenchPictures,
    internal val titleSilent: @Composable () -> Boolean,
    internal val words: @Composable () -> BenchWords,
)

/** What stays while the episode is played: every recording as it was left, and what was shown and asked. One for each playback. */
@Stable
public class BenchMemory {
    private val desks = mutableMapOf<AssetId, BenchDesk>()
    private val rooms = mutableMapOf<AssetId, RoomsDesk>()
    private val forms = mutableMapOf<Int, Bench.Form>()
    private var shown = SoundTable(emptyList(), emptyList())

    /** A locked or paused phone shows nothing new and takes nothing away. */
    internal fun shown(now: SoundTable?): SoundTable = (now ?: shown).also { shown = it }

    internal fun desk(note: AssetId): BenchDesk? =
        desks[note] ?: shown.benches
            .firstOrNull { it.note == note }
            ?.let(::BenchDesk)
            ?.also { desks[note] = it }

    internal fun rooms(here: BenchDesk): RoomsDesk = rooms.getOrPut(here.bench.note) { RoomsDesk(here) }

    internal fun beside(here: BenchDesk): List<BenchDesk> =
        here.bench.beside(shown.benches).mapNotNull { desk(it.note) }

    /** A question keeps its kind of answer, whatever the frame says while it is on its way. */
    internal fun form(
        question: Int,
        now: Bench.Form?,
    ): Bench.Form? = forms[question] ?: now?.also { forms[question] = it }
}

/**
 * The bench: the recording above, what sounds in it below, and everything a thumb moves at the bottom, where it never shifts.
 * The question itself stands in the bar of the phone, and [bar] answers it. Known [hours] can be laid on any recording at any
 * time: a player may date one that nobody asks about. Only where the question [asksHour] do they stand before the faders.
 */
@Composable
internal fun benchScreen(
    desk: BenchDesk,
    phone: BenchPhone,
    hours: PersistentList<SoundHour>,
    asksHour: Boolean = false,
    bar: @Composable () -> Unit,
) {
    val sounds = phone.sounds()
    DisposableEffect(desk, sounds) {
        desk.open(sounds)
        onDispose { desk.close() }
    }
    LaunchedEffect(desk.audio) { desk.audio?.let { desk.follow(it) } }
    val words = phone.words()
    val reasons =
        rememberWordReasons(
            phone.titleSilent(),
            words,
        ).copy(broken = desk.run == BenchRun.BROKEN || desk.mute)
    SideEffect { desk.byWords = reasons.unheard }
    val scene = rememberScene(desk.bench, desk.reel, phone.pictures)
    val side = Modifier.padding(horizontal = Studio.dimens.space16)
    val parts =
        Shelves(
            recording = { tape(desk, scene) },
            words = { if (reasons.shown) sounding(desk, reasons, side.padding(vertical = Studio.dimens.space8)) },
            map = {
                Column(side) {
                    whySilent(reasons.why(desk.run == BenchRun.BROKEN, desk.mute))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        playKey(desk)
                        Column(Modifier.weight(WHOLE)) {
                            stripMap(scene, desk.reel, { desk.hands }) { desk.mark }
                            if (hours.isNotEmpty()) hourAxis(desk.clock, desk.bench.lengthMs, asked = asksHour)
                        }
                        wordsSwitch(reasons, { words.ask(!reasons.shown) })
                    }
                }
            },
            tools = { tools(desk, hours, asksHour, side) },
            key = { Column(side.padding(bottom = Studio.dimens.space8)) { bar() } },
        )
    val slip = figuresHigh() + Studio.dimens.space8
    shelves(figuresHigh() + maxOf(LEAST.dp, slip), parts, Modifier.fillMaxSize().background(Studio.colors.surface0))
}

@Composable
private fun tape(
    desk: BenchDesk,
    scene: StripScene,
) {
    val next = Studio.lexicon.text(P62Words.NEXT_SOUND)
    val reader = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(next, desk::next)) }
    strip(scene, desk.reel, { desk.hands }, Modifier.fillMaxSize().then(reader)) { desk.mark }
    laidHour(desk.clock, desk.reel, desk.bench.lengthMs, Modifier.fillMaxSize().padding(top = figuresHigh()))
}

/** What the thumb moves: known hours and the faders. */
@Composable
private fun tools(
    desk: BenchDesk,
    hours: PersistentList<SoundHour>,
    asksHour: Boolean,
    side: Modifier,
) {
    val kinds =
        remember(desk) {
            desk.bench.layers
                .map { it.kind }
                .sorted()
                .toPersistentList()
        }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        val space = Modifier.padding(top = Studio.dimens.space8)
        if (asksHour) hourRail(hours, desk.clock, desk::lay, space)
        faders(kinds, { desk.hands }, desk::set, side.padding(vertical = Studio.dimens.space8).edgesAreOurs())
        if (!asksHour && hours.isNotEmpty()) {
            slipsSay(side)
            hourRail(hours, desk.clock, desk::lay, space)
        }
    }
}

@Composable
internal fun rememberScene(
    bench: SoundBench,
    reel: Reel,
    pictures: BenchPictures,
): StripScene {
    val inks = rememberInks(bench, reel, pictures)
    val colors = Studio.colors
    return remember(inks, colors) { StripScene(bench, inks, colors.surface1, colors.outline) }
}

/** Read apart from the screen: while the strip runs only these words are written anew, and only when they change. */
@Composable
private fun sounding(
    desk: BenchDesk,
    reasons: WordReasons,
    modifier: Modifier,
) {
    val page by remember(desk) {
        derivedStateOf { desk.caught.page(desk.reel.placeMs, desk.run == BenchRun.RUNS, desk.hands.mix()) }
    }
    val aloud = desk.run != BenchRun.RUNS || reasons.unheard
    writtenSound(desk.bench, page, aloud, modifier, desk.said)
}

/** The ear gets nothing. Without this line a listener would think that there is nothing to hear. */
@Composable
internal fun whySilent(
    why: String?,
    modifier: Modifier = Modifier,
) {
    if (why == null) return
    Text(
        Studio.lexicon.text(why),
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        Studio.type.label,
        Studio.colors.onSurfaceHigh,
    )
}

@Composable
private fun playKey(desk: BenchDesk) {
    if (desk.run == BenchRun.BROKEN) return
    val runs = desk.run == BenchRun.RUNS
    Pressable(desk::press, description = Studio.lexicon.text(if (runs) P62Words.PAUSE else P62Words.PLAY)) {
        Icon(if (runs) Icons.Pause else Icons.Play, null, Modifier.size(Studio.dimens.space24), Studio.colors.accent)
    }
}

/** The running time stands above the picture, and nothing is laid on it. */
@Composable
private fun figuresHigh() =
    with(LocalDensity.current) {
        Studio.type.label.lineHeight
            .toDp()
    }

/** So much of the picture can still be read, and a slip that is laid on it needs its own height. */
private const val LEAST = 40
