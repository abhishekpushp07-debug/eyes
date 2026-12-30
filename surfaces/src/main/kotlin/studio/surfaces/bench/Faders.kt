package studio.surfaces.bench

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import studio.script.model.story.LayerKind
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import kotlin.math.roundToInt

/**
 * The faders of [desk]. Whoever never moved one is shown once that he can: the voice goes a little down and comes back. With still
 * pictures or a [reader] nothing moves by itself. Still pictures say it in words, until a hand has moved one. A reader tells by
 * himself that a plate has steps, and under his hand a slide goes to the next thing.
 */
@Composable
internal fun benchFaders(
    desk: BenchDesk,
    coach: PullCoach,
    reader: Boolean,
    modifier: Modifier = Modifier,
) {
    val kinds =
        remember(desk) {
            desk.bench.layers
                .map { it.kind }
                .sorted()
                .toPersistentList()
        }
    val still = reader || Studio.reduceMotion
    LaunchedEffect(desk, coach.due, still) {
        if (!coach.due || still) return@LaunchedEffect
        delay(REST_MS)
        if (desk.sway()) coach.known()
    }
    val hand = { next: Hands ->
        coach.known()
        desk.set(next)
    }
    faders(kinds, { desk.hands }, hand, modifier, says = coach.due && Studio.reduceMotion && !reader)
}

/** One wide fader for each layer that exists, the voice on top. A fader has the light of its layer in the strip. */
@Composable
internal fun faders(
    kinds: PersistentList<LayerKind>,
    hands: () -> Hands,
    change: (Hands) -> Unit,
    modifier: Modifier = Modifier,
    says: Boolean = false,
) {
    val now by rememberUpdatedState(hands)
    val latest by rememberUpdatedState(change)
    val feel by rememberUpdatedState(LocalHapticPlayer.current)
    val tick = Studio.haptics.tick
    val read = remember { { now() } }
    val set =
        remember(tick) {
            { next: Hands ->
                val before = now()
                latest(next)
                if (LayerKind.entries.any {
                        before.level(
                            it,
                        ) > Hands.NONE && next.level(it) == Hands.NONE
                    }
                ) {
                    feel?.invoke(tick)
                }
            }
        }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        for (kind in kinds) fader(kind, read, set, says && kind == LayerKind.VOICE)
    }
}

@Composable
private fun fader(
    kind: LayerKind,
    hands: () -> Hands,
    set: (Hands) -> Unit,
    says: Boolean,
) {
    val light = layerLight(kind)
    val ground = Studio.colors.surface2
    val gone by remember(kind, hands) { derivedStateOf { hands().level(kind) == Hands.NONE } }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = plateHigh())
            .clip(Studio.shapes.card)
            .drawBehind {
                val end = size.width * hands().ink(kind)
                val grip = GRIP.dp.toPx()
                drawRect(ground)
                drawRect(light, Offset.Zero, Size(end, size.height), alpha = FILL)
                drawRect(light, Offset((end - grip).coerceAtLeast(ORIGIN), ORIGIN), Size(grip, size.height))
            }.spoken(kind, hands, set)
            // The pull lies inside and sees the finger first. Once it has it, no tap is left.
            .pointerInput(kind, hands, set) { detectTapGestures(onDoubleTap = { set(hands().toggled(kind)) }) }
            .pointerInput(kind, hands, set) {
                var from = Hands.NONE
                pulled({ hands().level(kind) }, { from = it }) { set(hands().moved(kind, it, from)) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            Studio.lexicon.text(P62Words.of(kind)),
            // The fader says its name itself, and is one stop for the reader.
            Modifier.padding(horizontal = Studio.dimens.space16).clearAndSetSemantics {},
            Studio.type.label,
            if (gone) Studio.colors.onSurfaceLow else Studio.colors.onSurfaceHigh,
        )
        if (says) saysItSlides(Modifier.align(Alignment.CenterEnd))
    }
}

/** Large letters need the room elsewhere, and a thumb finds a target of this height as well. */
@Composable
private fun plateHigh(): Dp = if (LocalDensity.current.fontScale > WHOLE) Studio.dimens.minTouchTarget else HEIGHT.dp

/** So many plates, with the space between, above and below them. */
@Composable
internal fun fadersHigh(count: Int): Dp = (plateHigh() + Studio.dimens.space8) * count + Studio.dimens.space8

/** The reader says of every fader how it is moved. */
@Composable
private fun saysItSlides(modifier: Modifier) =
    Text(
        Studio.lexicon.text(P62Words.SLIDE),
        modifier.padding(horizontal = Studio.dimens.space16).clearAndSetSemantics {},
        Studio.type.label,
        Studio.colors.onSurfaceMedium,
        NEXT,
    )

/** One pull between 0 and 100, from the level that [now] gives when it begins. */
internal suspend fun PointerInputScope.pulled(
    now: () -> Float,
    begins: (Float) -> Unit = {},
    to: (Float) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val start =
        awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
    val from = now()
    begins(from)
    val pull = FaderPull(from, start.position.x, size.width.toFloat(), LEAST_PULL.dp.toPx())
    horizontalDrag(start.id) { change ->
        to(pull.at(change.position.x))
        change.consume()
    }
}

/** The reader says layer and level, moves in tens, and its double tap does what a double tap does for everybody. */
@Composable
private fun Modifier.spoken(
    kind: LayerKind,
    hands: () -> Hands,
    set: (Hands) -> Unit,
): Modifier {
    val words = Studio.lexicon
    val level by remember(kind, hands) { derivedStateOf { hands().level(kind).roundToInt() } }
    return semantics {
        contentDescription = words.text(P62Words.of(kind))
        stateDescription = words.text(P62Words.LEVEL, "level" to level.toString())
        progressBarRangeInfo =
            ProgressBarRangeInfo(level.toFloat(), Hands.NONE..Hands.FULL, Hands.STEPS - NEXT)
        setProgress { to ->
            if (to.isFinite()) set(hands().stepped(kind, to))
            to.isFinite()
        }
        onClick(words.text(if (level > FIRST) P62Words.MUTE else P62Words.BRING_BACK)) {
            set(hands().toggled(kind))
            true
        }
    }
}

private const val HEIGHT = 56
private const val GRIP = 4
private const val FILL = 0.26f
private const val LEAST_PULL = 72

/** A page that has just come is left alone first. */
private const val REST_MS = 700L
