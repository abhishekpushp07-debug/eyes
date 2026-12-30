package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text

/** A recording as it lies beside another one, with its own place under the line. [name] says who sent it and when. */
@Stable
internal class RoomSide(
    val name: String,
    val bench: SoundBench,
    val scene: StripScene,
    val reel: Reel,
) {
    /** All that is said of it here, and what a reader's swipe stops at: its room, and nobody who talks in it. */
    val room: SoundBench =
        with(bench) { SoundBench(note, file, lengthMs, layers, marks.filter { layer(it)?.kind == LayerKind.ROOM }) }
}

/** What this recording can be laid against: whatever else has been shown and has a room of its own to hear. */
internal fun SoundBench.beside(shown: List<SoundBench>): List<SoundBench> =
    shown.filter { it.note != note && it.layers.any { layer -> layer.kind == LayerKind.ROOM } }

/** Only the room, as loud for the one as for the other. The ear, the picture and the words are all made from this. */
internal val RoomOnly: Hands = Hands(voice = Hands.NONE, behind = Hands.NONE)

/** The room that the ear does not have just now steps back. */
private val Waiting = RoomOnly.copy(room = WAITING)

/** Which of the two the ear has: each for as long as the other, this recording first. */
internal enum class Heard {
    HERE,
    OTHER,
    ;

    companion object {
        const val TURN_MS: Long = 2_000L

        fun at(elapsedMs: Long): Heard = entries[(elapsedMs / TURN_MS % entries.size).toInt()]
    }
}

/**
 * Two recordings, both without their voices. This one runs up to the line and the [other] one goes on from there, so their two
 * hums touch: from one room they run on through the seam, from two they break. Nothing here says which of it is so.
 * [heard] is null while nothing plays. Time runs to the right in every language, or the two would not meet at the line.
 */
@Composable
internal fun twoRooms(
    here: RoomSide,
    other: RoomSide?,
    heard: () -> Heard?,
    words: Boolean,
    modifier: Modifier = Modifier,
) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(modifier.fillMaxWidth()) {
        pair { left ->
            val side = if (left) here else other
            name(side?.name.orEmpty(), left)
        }
        pictures(here, other, heard, Modifier.weight(WHOLE).heightIn(min = LEAST.dp))
        if (words) {
            pair { left -> (if (left) here else other)?.let { said(it, left, aloud = heard() == null) } }
        }
    }
}

/** The line stands only above and below: over the hums it would hide the very place that counts. */
@Composable
private fun pictures(
    here: RoomSide,
    other: RoomSide?,
    heard: () -> Heard?,
    modifier: Modifier,
) {
    val line = Studio.colors.accent
    Row(
        modifier.fillMaxWidth().drawBehind {
            val x = size.width / HALF
            val tooth = density * TOOTH
            drawLine(line, Offset(x, -tooth), Offset(x, ORIGIN), density * TOOTH_WIDTH)
            drawLine(line, Offset(x, size.height), Offset(x, size.height + tooth), density * TOOTH_WIDTH)
        },
    ) {
        room(here, true, { heard() == Heard.OTHER }, Modifier.weight(WHOLE))
        if (other == null) {
            Box(Modifier.weight(WHOLE).fillMaxHeight().padding(Studio.dimens.space16), Alignment.Center) {
                Text(
                    Studio.lexicon.text(P62Words.OTHER),
                    style = Studio.type.body.copy(textAlign = TextAlign.Center),
                    color = Studio.colors.onSurfaceMedium,
                )
            }
        } else {
            room(other, false, { heard() == Heard.HERE }, Modifier.weight(WHOLE))
        }
    }
}

/** Both halves are as wide, and what stands in them leans on the seam. */
@Composable
private fun pair(content: @Composable (left: Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space8)) {
        for (left in listOf(true, false)) {
            Box(
                Modifier.weight(WHOLE).padding(horizontal = Studio.dimens.space12),
                if (left) Alignment.TopEnd else Alignment.TopStart,
            ) { content(left) }
        }
    }
}

@Composable
private fun name(
    text: String,
    left: Boolean,
) = Text(text, Modifier, Studio.type.label.leaning(left), Studio.colors.onSurfaceMedium, NAME_LINES)

/**
 * What the room sounds like where it stands, beside the words of the other one. [aloud] lets the reader say at once what a swipe
 * has changed; into a sound that somebody hears he does not talk.
 */
@Composable
private fun said(
    side: RoomSide,
    left: Boolean,
    aloud: Boolean,
) {
    val text by remember(side) {
        derivedStateOf {
            side.room
                .page(side.reel.placeMs, RoomOnly.mix())
                .plain
                .joinToString("\n") { it.text }
        }
    }
    val live = if (aloud) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    Text(text, live, Studio.type.body.leaning(left), layerLight(LayerKind.ROOM))
}

private fun TextStyle.leaning(left: Boolean) = copy(textAlign = if (left) TextAlign.Right else TextAlign.Left)

/** One half: the picture of a room up to the seam. The finger finds a quiet place in it as on the strip. */
@Composable
private fun room(
    side: RoomSide,
    left: Boolean,
    waits: () -> Boolean,
    modifier: Modifier,
) {
    val density = LocalDensity.current.density
    val tape = remember(density, side) { Tape.strip(density, side.bench.lengthMs) }
    val scope = rememberCoroutineScope()
    Spacer(
        modifier
            .fillMaxHeight()
            .clipToBounds()
            .semantics { contentDescription = side.name }
            .place(side.reel, side.bench.lengthMs, Studio.lexicon) { here, there ->
                side.room.stop(here, there, RoomOnly.mix())
            }.pointerInput(tape, side.reel) { slide(tape, side.reel, scope) }
            .drawWithCache {
                val brush = TapeBrush(side.scene, tape, density, ORIGIN)
                onDrawBehind {
                    val seam = if (left) size.width else ORIGIN
                    with(brush) { tape(seam - tape.px(side.reel.placeMs), if (waits()) Waiting else RoomOnly) }
                }
            },
    )
}

/** One of the recordings that can be laid beside this one. It was the answer once and was [wrong]: that stays to be seen. */
@Immutable
internal data class RoomChoice(
    val name: String,
    val wrong: Boolean = false,
)

/** The other recordings by their names, for as long as there is a choice. */
@Composable
internal fun roomNames(
    names: PersistentList<RoomChoice>,
    chosen: Int?,
    choose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (names.size == NEXT && chosen != null) return
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space16),
        Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        names.forEachIndexed { at, name -> roomName(name, at == chosen) { choose(at) } }
    }
}

@Composable
private fun roomName(
    room: RoomChoice,
    chosen: Boolean,
    choose: () -> Unit,
) {
    val colors = Studio.colors
    val tried = Studio.lexicon.text(P62Words.TRIED)
    val face = if (chosen) Modifier.background(colors.surface3, Studio.shapes.pill) else Modifier
    val style =
        if (room.wrong) {
            Studio.type.label.copy(
                textDecoration = TextDecoration.LineThrough,
            )
        } else {
            Studio.type.label
        }
    Pressable(
        choose,
        Modifier
            .semantics {
                selected = chosen
                if (room.wrong) stateDescription = tried
            }.then(face)
            .border(Studio.dimens.outline, colors.outline, Studio.shapes.pill),
    ) {
        Text(room.name, Modifier.padding(Studio.dimens.space16, Studio.dimens.space8), style)
    }
}

/** Lets the ear go from one room to the other and back, until it has had enough. */
@Composable
internal fun turnKey(
    plays: Boolean,
    press: () -> Unit,
    modifier: Modifier = Modifier,
) = SecondaryButton(Studio.lexicon.text(if (plays) P62Words.STOP else P62Words.IN_TURN), press, modifier)

private const val WAITING = 40f
private const val TOOTH = 6f
private const val TOOTH_WIDTH = 2f
private const val NAME_LINES = 2

/** So high a picture still shows whether the hums run on. */
private const val LEAST = 72
