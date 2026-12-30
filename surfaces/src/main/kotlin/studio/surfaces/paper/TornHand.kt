package studio.surfaces.paper

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toSize

/** Where a piece belongs on the table: its [corner] on the screen and its [size], before the hand moves it. */
internal class TornPlace(
    val piece: String,
    val table: TornTable,
    val corner: Offset,
    val size: Size,
    val letGo: () -> Unit,
)

/**
 * One finger takes a piece off the tray and carries it to the table. The piece is as large as in the tray when it is taken and
 * grows to its size on the table around the point the finger holds, so the finger never loses it.
 */
@Stable
internal class TornHand {
    /** Which piece is held, and where: in parts of its width and height. */
    private var piece: String? = null
    private var grip = Offset.Zero
    private var finger = Offset.Zero
    private var small = WHOLE
    private var place: TornPlace? = null
    private var fresh = false
    private var grown by mutableFloatStateOf(WHOLE)
    internal val tray = mutableMapOf<String, LayoutCoordinates>()
    val aside: TornAside = TornAside()

    private var above by mutableStateOf(false)

    /** From the tray until it has come to rest the piece is over everything else. */
    val height: Float get() = if (above) WHOLE else NONE

    /** As long as a finger carries a piece from the tray, no other finger moves, lays or changes one. */
    val holds: Boolean get() = piece != null

    /** One hand carries one piece. */
    fun take(
        piece: String,
        at: Offset,
    ): Boolean {
        val thumb = tray[piece]?.takeIf { !holds } ?: return false
        val size = thumb.size.toSize()
        this.piece = piece
        grip = Offset(at.x / size.width, at.y / size.height)
        small = size.width
        fresh = true
        above = true
        return true
    }

    fun move(to: Offset) {
        val piece = piece ?: return
        finger = tray[piece]?.takeIf { it.isAttached }?.localToRoot(to) ?: finger
        follow()
    }

    /** The table says where the piece belongs. It may come to know it only when the piece is on its way. */
    fun lies(at: TornPlace) {
        place = at
        follow()
    }

    fun letGo() {
        val table = place?.takeIf { it.piece == piece }
        piece = null
        if (table == null) above = false else table.letGo()
    }

    /** Let go, it slides to where it stays. */
    suspend fun rest(slide: suspend () -> Unit) =
        try {
            slide()
        } finally {
            // The next piece may be in the hand already.
            if (piece == null) above = false
        }

    suspend fun grow(milliseconds: Int) {
        if (milliseconds > NOW) animate(NONE, WHOLE, animationSpec = tween(milliseconds)) { part, _ -> grown = part }
        grown = WHOLE
    }

    /** How large the piece is now that will be as wide as [width]. Read it while drawing. */
    fun part(width: Float): Float = small / width + (WHOLE - small / width) * grown

    /** What the piece must go so that it grows around the finger and not around its [pivot]. */
    fun shift(
        size: Size,
        pivot: Offset,
    ): Offset = Offset((grip.x - pivot.x) * size.width, (grip.y - pivot.y) * size.height) * (WHOLE - part(size.width))

    private fun follow() {
        val place = place?.takeIf { it.piece == piece } ?: return
        if (fresh) place.table.lift()
        fresh = false
        val held = Offset(grip.x * place.size.width, grip.y * place.size.height)
        place.table.carry(finger - place.corner - held, place.size)
    }

    private companion object {
        const val NOW = 0
        const val NONE = 0f
        const val WHOLE = 1f
    }
}

/** A finger that sets out upwards takes the piece with it. One that goes to the side moves a long tray. */
internal fun Modifier.tornTaken(
    hand: TornHand,
    piece: String,
    taken: () -> Unit,
): Modifier =
    onGloballyPositioned { hand.tray[piece] = it }
        .pointerInput(hand, piece) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                if (start == null || start.id != down.id || !hand.take(piece, down.position)) return@awaitEachGesture
                try {
                    taken()
                    hand.move(start.position)
                    follow(down.id) {
                        it.consume()
                        hand.move(it.position)
                    }
                } finally {
                    hand.letGo()
                }
            }
        }

/** Nobody knows yet whether the finger will take the paper, move the tray or only touch. The paper goes with its first steps. */
@Composable
internal fun Modifier.tornLed(): Modifier {
    val slip = rememberSlip()
    return pointerInput(slip) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            try {
                do {
                    awaitPointerEvent()
                    // When all the others have seen the step, it is clear whether one of them took it.
                    val step = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                    val free = step != null && step.pressed && !step.isConsumed
                    if (free) slip.go(step.position - down.position)
                } while (free)
            } finally {
                slip.home()
            }
        }
    }.liesWith(slip)
}
