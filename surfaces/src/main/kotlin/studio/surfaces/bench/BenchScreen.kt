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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundHour
import studio.script.model.story.SoundMark
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.components.rememberTick
import studio.ui.kit.icons.Icons

/**
 * What the app remembers of the player, for every later day and every title: whether "Aa" was [asked] for or sent away, null
 * while it was never touched, and whether a voice note was ever read instead of played. [ask] keeps a new choice. [faders] and
 * [head] tell him once that they can be moved.
 */
@Immutable
public class BenchWords(
    internal val asked: Boolean?,
    internal val readsNotes: Boolean,
    internal val faders: PullCoach = PullCoach.Over,
    internal val head: PullCoach = PullCoach.Over,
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
    bar: @Composable (BenchWords) -> Unit,
) {
    val sounds = phone.sounds()
    DisposableEffect(desk, sounds) {
        desk.open(sounds)
        onDispose { desk.close() }
    }
    LaunchedEffect(desk.audio) { desk.audio?.let { desk.follow(it) } }
    val words = phone.words()
    val reasons =
        rememberWordReasons(phone.titleSilent(), words)
            .copy(broken = desk.run == BenchRun.BROKEN || desk.mute)
    SideEffect { desk.by = reasons.by }
    val scene = rememberScene(desk.bench, desk.reel, phone.pictures)
    val side = Modifier.padding(horizontal = Studio.dimens.space16)
    val parts =
        Shelves(
            recording = { tape(desk, scene) },
            words = { if (reasons.shown) sounding(desk, reasons, side.padding(vertical = Studio.dimens.space8)) },
            map = {
                map(
                    desk,
                    scene,
                    reasons,
                    side,
                    { words.ask(!reasons.shown) },
                    asksHour,
                )
            },
            tools = {
                tools(desk, hours, asksHour, side) {
                    val place = side.padding(vertical = Studio.dimens.space8).edgesAreOurs()
                    benchFaders(desk, words.faders, reasons.phone.reader, place)
                }
            },
            key = { Column(side.padding(bottom = Studio.dimens.space8)) { bar(words) } },
        )
    val high = figuresHigh() + maxOf(LEAST.dp, figuresHigh() + Studio.dimens.space8)
    shelves(high, parts, Modifier.fillMaxSize().background(Studio.colors.surface0))
}

/** The whole recording between its play key and the switch for the words. */
@Composable
@Suppress("LongParameterList")
private fun map(
    desk: BenchDesk,
    scene: StripScene,
    reasons: WordReasons,
    side: Modifier,
    ask: () -> Unit,
    asksHour: Boolean,
) = Column(side) {
    whySilent(reasons.why(desk.run == BenchRun.BROKEN, desk.mute))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        playKey(desk)
        Column(Modifier.weight(WHOLE)) {
            stripMap(scene, desk.reel, { desk.hands }) { desk.mark }
            if (asksHour) hourAxis(desk.clock, desk.bench.lengthMs)
        }
        wordsSwitch(reasons, ask)
    }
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
    putBack(desk)
}

/**
 * What the thumb moves: known hours and the faders. Hours that nobody asks for lie below the faders, with what comes of them.
 * Where the glass is too low for them the recording keeps its height, and they stand in the edge like cards in a drawer: a pull
 * upwards brings them.
 */
@Composable
private fun tools(
    desk: BenchDesk,
    hours: PersistentList<SoundHour>,
    asksHour: Boolean,
    side: Modifier,
    faders: @Composable () -> Unit,
) {
    val drawer = if (asksHour || hours.isEmpty()) Modifier else Modifier.drawer(fadersHigh(desk.bench.layers.size))
    val scroll = rememberScrollState()
    Column(drawer.goesOn(scroll).verticalScroll(scroll)) {
        val space = Modifier.padding(top = Studio.dimens.space8)
        if (asksHour) hourRail(hours, desk.clock, desk::lay, space)
        faders()
        if (!asksHour && hours.isNotEmpty()) {
            hourRail(hours, desk.clock, desk::lay)
            hourAxis(desk.clock, desk.bench.lengthMs, side)
        }
    }
}

/** At least as high as the [faders] and the edge of what lies below them, and higher where the recording has enough. */
private fun Modifier.drawer(faders: Dp): Modifier =
    layout { tools, room ->
        val high = maxOf(room.maxHeight - WISHED.dp.roundToPx(), (faders + EDGE.dp).roundToPx())
        val shown = tools.measure(room.copy(maxHeight = high.coerceAtMost(room.maxHeight)))
        layout(shown.width, shown.height) { shown.place(FIRST, FIRST) }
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
    touch(page, desk.run == BenchRun.RUNS && reasons.by != By.EAR)
    writtenSound(desk.bench, page, aloud, modifier, desk.said)
}

/** Whoever goes by words feels new ones come, as an ear hears a sound begin. What is still covered no hand is told either. */
@Composable
private fun touch(
    page: Page,
    runs: Boolean,
) {
    val tick by rememberUpdatedState(rememberTick())
    val read = remember { mutableSetOf<SoundMark>() }
    LaunchedEffect(page, runs) {
        if (runs && page.plain.any { it !in read }) tick()
        read.clear()
        read += page.plain
    }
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
internal fun figuresHigh() =
    with(LocalDensity.current) {
        Studio.type.label.lineHeight
            .toDp()
    }

/** So much of the picture can still be read, and a slip that is laid on it needs its own height. */
private const val LEAST = 40

/** So much more than the least of it the recording gets before cards that nobody asks for are laid out whole. */
private const val WISHED = 100
private const val EDGE = 28
