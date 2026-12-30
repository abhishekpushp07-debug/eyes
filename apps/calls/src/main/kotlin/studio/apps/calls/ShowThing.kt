package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.kernel.PinId
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.TypeTokens

private const val WIDTH = 132
private const val HEIGHT = 84
private const val LINES = 2
private const val HALF = 2f
private const val PLAIN = 1f
private const val PALE = 0.4f
private const val LIFTED = "ui.tap"
private const val SEEN = "soft"

/** Something he can hold up to the camera. [shown]: the other end has seen it already. */
@Immutable
internal data class Thing(
    val pin: PinId,
    val name: String,
    val shown: Boolean = false,
)

/** A thing on its way from the table to the camera. A finger carries it, or two taps do. */
@Stable
internal class ThingHand(
    private val cue: (String) -> Unit,
    private val show: (PinId) -> Unit,
) {
    var held by mutableStateOf<Thing?>(null)
        private set

    /** It is in the air, under the finger. Otherwise it is only picked out. */
    var flies by mutableStateOf(false)
        private set

    /** She can see it now. */
    var near by mutableStateOf(false)
        private set
    var finger by mutableStateOf(Offset.Zero)
        private set
    var camera: Rect = Rect.Zero

    fun pick(thing: Thing) {
        if (thing.shown || flies) return
        held = thing.takeIf { it != held }
        if (held != null) cue(LIFTED)
    }

    fun lift(
        thing: Thing,
        at: Offset,
    ): Boolean {
        if (thing.shown || flies) return false
        held = thing
        flies = true
        finger = at
        cue(LIFTED)
        return true
    }

    fun move(by: Offset) {
        finger += by
        val now = finger in camera
        if (now && !near) cue(SEEN)
        near = now
    }

    /** In front of the camera she has it. Anywhere else it stays picked out, and a tap finishes what the finger began. */
    fun letGo(cancelled: Boolean = false) {
        val seen = near && !cancelled
        flies = false
        near = false
        if (seen) give()
    }

    /** The question is over, or another one has come. */
    fun drop() {
        held = null
        flies = false
        near = false
    }

    fun give() {
        val thing = held ?: return
        held = null
        show(thing.pin)
    }
}

/** His things below the picture. With a camera he holds one up, and on a voice call he tells her about it. */
@Composable
internal fun ColumnScope.things(
    turn: Turn.Show,
    hand: ThingHand,
    camera: Boolean,
    last: @Composable (Modifier) -> Unit,
) {
    val space = Studio.dimens
    val lex = Studio.lexicon
    Box(
        Modifier.fillMaxWidth().padding(top = space.space12).heightIn(min = space.minTouchTarget),
        Alignment.Center,
    ) {
        if (hand.held != null && !hand.flies) {
            PrimaryButton(lex.text(if (camera) P64Words.SHOW_IT else P64Words.TELL_IT), hand::give)
        } else {
            val style = Studio.type.label.copy(textAlign = TextAlign.Center)
            Text(lex.text(whatToShow(turn.things, camera)), style = style, color = Studio.colors.onSurfaceMedium)
        }
    }
    rolls(turn.question, PaddingValues(vertical = space.space12)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = space.space16),
            Arrangement.spacedBy(space.space8, Alignment.CenterHorizontally),
        ) {
            for (thing in turn.things) onTheTable(thing, hand)
        }
        last(Modifier.padding(horizontal = space.space16))
    }
}

internal fun whatToShow(
    things: List<Thing>,
    camera: Boolean,
): String =
    when {
        things.isEmpty() -> P64Words.SHOW_NOTHING
        camera -> P64Words.SHOW_WHAT
        else -> P64Words.TELL_WHAT
    }

@Composable
private fun onTheTable(
    thing: Thing,
    hand: ThingHand,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val picked = hand.held == thing
    val gone = picked && hand.flies
    val before = if (thing.shown) Studio.lexicon.text(P64Words.SHOWN_BEFORE) else null
    Pressable(
        { hand.pick(thing) },
        Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(thing, hand) { carry(thing, hand) { origin } }
            .semantics {
                selected = picked
                before?.let { stateDescription = it }
            }.graphicsLayer { alpha = if (thing.shown || gone) PALE else PLAIN },
        enabled = !thing.shown,
    ) { card(thing, picked) }
}

/** Upwards it is a thing, sideways it is a table with more on it. */
private suspend fun PointerInputScope.carry(
    thing: Thing,
    hand: ThingHand,
    origin: () -> Offset,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
    if (start == null || !hand.lift(thing, origin() + start.position)) return@awaitEachGesture
    val finished =
        drag(start.id) { change ->
            hand.move(change.positionChange())
            change.consume()
        }
    hand.letGo(cancelled = !finished)
}

@Composable
private fun card(
    thing: Thing,
    lit: Boolean,
) {
    val space = Studio.dimens
    val shape = Studio.shapes.card
    val edge = if (lit) Studio.colors.accent else Studio.colors.outline
    // As many letters in a line as with small ones, so that a name still says which thing it is.
    val widest =
        WIDTH.dp *
            Studio.type.label
                .grown(TypeTokens.Default.label)
                .coerceAtLeast(PLAIN)
    Column(
        Modifier
            .widthIn(WIDTH.dp, widest)
            .heightIn(min = HEIGHT.dp)
            .background(Studio.colors.surface2, shape)
            .border(space.outline, edge, shape)
            .padding(space.space12),
        Arrangement.SpaceBetween,
    ) {
        Icon(Icons.PinFilled, null, tint = Studio.colors.onSurfaceMedium)
        Text(thing.name, style = Studio.type.label, maxLines = LINES)
    }
}

/** The thing under his finger, above everything in the room. It moves without a new composition. */
@Composable
internal fun lifted(hand: ThingHand) {
    val thing = hand.held?.takeIf { hand.flies } ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.clearAndSetSemantics {}) {
        Box(
            Modifier.graphicsLayer {
                translationX = hand.finger.x - origin.x - size.width / HALF
                translationY = hand.finger.y - origin.y - size.height
            },
        ) { card(thing, hand.near) }
    }
}

/** Where she can see it: his own small picture, or, when she has only his voice, hers. */
@Composable
internal fun Modifier.camera(hand: ThingHand): Modifier {
    val waits = hand.held != null
    val edge = if (hand.near) Studio.colors.accent else Studio.colors.outline
    val here = onGloballyPositioned { hand.camera = it.boundsInRoot() }
    if (!waits) return here
    return here
        .border(Studio.dimens.outline, edge, Studio.shapes.card)
        .pointerInput(hand) { detectTapGestures { hand.give() } }
}
