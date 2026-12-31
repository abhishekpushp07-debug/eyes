package studio.surfaces.paper

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.Job
import studio.ui.phone.shell.writtenList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The held piece never moves. The loose one is moved, turned and pushed up against it. */
@Stable
internal class TornTable(
    val held: TornPiece,
    val loose: TornPiece,
    opened: TornPose = TornPose.DROPPED,
) {
    private val fit = TornFit(held.edge, loose.edge)
    private val first = if (held.first) held else loose
    private val second = if (held.first) loose else held

    /** Across the tear, in parts of its length: where the second piece begins when both are one sheet, and that sheet. */
    private val joint = first.line - second.line
    val whole = joint + second.depth
    private var moving: Job? = null
    private var over = false
    var pose by mutableStateOf(fit.moved(opened))
        private set
    val lies by derivedStateOf { fit.lies(pose) }
    val closed by derivedStateOf { fit.closed(pose) }
    val light by derivedStateOf { fit.light(pose) }
    val crooked by derivedStateOf { fit.crooked(pose) }

    fun place(piece: TornPiece): Float = if (piece.first) START else joint

    /** One movement at a time. A hand on the piece stops it where it is. */
    fun moves(next: Job?) {
        moving?.cancel()
        moving = next
    }

    /** Whether it was this [move] that closed the tear. */
    suspend fun closes(move: suspend TornTable.() -> Unit): Boolean {
        val open = !closed
        move()
        return open && closed
    }

    suspend fun lay(milliseconds: Int) = settle(fit.laid(), milliseconds)

    suspend fun release(
        reach: Float,
        milliseconds: Int,
    ) = settle(fit.released(fit.moved(pose), reach), milliseconds)

    /** A piece from the tray is in the hand, upright, and may be over anything. */
    fun lift() {
        moves(null)
        over = true
        pose = pose.copy(lean = TornPose.NONE)
    }

    /** [by] is how far the hand has it from its place. Where paper can lie beside paper it comes down, and pushes from there on. */
    fun carry(
        by: Offset,
        size: Size,
    ) {
        val (along, across) = if (loose.level) by / size.width else (by / size.height).run { Offset(y, x) }
        val to = pose.copy(slip = along, away = if (held.first) across else -across)
        val lain = fit.moved(to)
        if (lain == to) over = false
        pose = if (over) to else lain
    }

    /** [length] is the tear in pixels. The first of two pieces is the upper or the left one. */
    fun drag(
        event: PointerEvent,
        length: Float,
    ) {
        moves(null)
        // The piece feels the finger in its own frame, and that is turned with it.
        val turned = pose.lean * turnSign() * RADIANS
        val pan = event.calculatePan().turned(turned) / length
        val along = if (loose.level) pan.x else pan.y
        val across = if (loose.level) pan.y else pan.x
        val side = if (held.first) across else -across
        pose = fit.moved(pose, along, side, event.calculateRotation() * turnSign())
    }

    /** A turn to the right takes the end of a level tear down, and the end of an upright one to the left. */
    fun turnSign(): Float = if (loose.level) FORWARD else -FORWARD

    private suspend fun settle(
        goal: TornPose,
        milliseconds: Int,
    ) {
        val from = pose
        if (goal != from) {
            animate(START, FORWARD, animationSpec = tween(milliseconds)) { part, _ ->
                pose =
                    TornPose(
                        lerp(from.slip, goal.slip, part),
                        lerp(from.away, goal.away, part),
                        lerp(from.lean, goal.lean, part),
                    )
            }
        }
        pose = goal
    }

    companion object {
        private const val START = 0f
        private const val FORWARD = 1f

        /** The piece lies where it lay when the game is opened again, if that is on the table. */
        fun saver(
            held: TornPiece,
            loose: TornPiece,
        ): Saver<TornTable, *> =
            writtenList(
                { table -> table.pose.let { listOf(it.slip, it.away, it.lean) } },
                { kept -> kept.pose()?.let { TornTable(held, loose, it) } },
            )

        private fun List<Any?>.pose(): TornPose? {
            val (slip, away, lean) =
                filterIsInstance<Float>().takeIf { it.size == PARTS && it.size == size }
                    ?: return null
            return TornPose(slip, away, lean).takeIf { abs(slip) <= FAR && abs(away) <= FAR && abs(lean) <= HALF_TURN }
        }

        private const val PARTS = 3

        /** In lengths of the tear. Farther off than this the piece is on no phone. */
        private const val FAR = 4f
        private const val HALF_TURN = 180f
    }
}

/** Only the layer moves while the hand does. */
internal fun Modifier.tornPose(
    table: TornTable,
    length: Float,
    hand: TornHand,
): Modifier =
    graphicsLayer {
        val pose = table.pose
        val away = (if (table.held.first) pose.away else -pose.away) * length
        val slip = pose.slip * length
        val pivot = table.loose.line / table.loose.depth
        val middle = if (table.loose.level) Offset(HALF, pivot) else Offset(pivot, HALF)
        val grown = hand.shift(size, middle)
        translationX = grown.x + if (table.loose.level) slip else away
        translationY = grown.y + if (table.loose.level) away else slip
        transformOrigin = TransformOrigin(middle.x, middle.y)
        scaleX = hand.part(size.width)
        scaleY = scaleX
        rotationZ = pose.lean * table.turnSign()
    }

internal fun Modifier.tornHands(
    table: TornTable,
    length: Float,
    hand: TornHand,
    released: (reach: Float) -> Unit,
): Modifier =
    pointerInput(table, length) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            table.moves(null)
            do {
                val event = awaitPointerEvent()
                if (!hand.holds) table.drag(event, length)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (event.changes.any { it.pressed })
            released(REACH.dp.toPx() / length)
        }
    }

private fun Offset.turned(angle: Float): Offset =
    Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))

private const val HALF = 0.5f
private const val RADIANS = (PI / 180).toFloat()

/** Half a fingertip. A wider reach would find the place for the player, and no reach makes a stranger fit. */
internal const val REACH: Int = 14
