package studio.apps.evidence.drop

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import studio.engine.director.ItemsPrefix
import studio.engine.world.Item
import studio.kernel.PinId
import studio.ui.kit.Studio
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.MotionPath
import studio.ui.kit.tokens.MotionSpec
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.roundToLong

/** One instance per playback. Restore both the last accepted sequence and the visible count. */
@Stable
internal class EvidenceDock(
    lastSequence: Long,
    initialCount: Int,
    private val feedback: (HapticSpec) -> Unit,
) {
    private val cursor = PinDrop(lastSequence, initialCount)
    var count by mutableIntStateOf(initialCount)
        private set
    var arrival by mutableStateOf<DockArrival?>(null)
        private set

    /** Feed revealed grants in sequence order. A missing on-screen source has no flight. */
    fun receive(
        rows: ItemsPrefix,
        row: Item.PinDrop,
        visibleCount: Int,
        flight: Flight?,
        motion: MotionTokens,
    ): Boolean {
        if (rows.getOrNull(rows.binarySearchBy(row.seq) { it.seq }) !== row) return false
        return cursor.accept(row.seq.toLong(), visibleCount, flight) { path ->
            count = cursor.count
            arrival = path?.takeIf { it.usable() }?.let { DockArrival(row.pin, it, motion.pinDrop) }
            // The director owns pin.saved, including authored overrides and silence.
            feedback(Haptics.confirm)
        }
    }

    /** The source action already emitted the personal save cue, so this layer handles only travel. */
    fun personal(
        pin: PinId,
        flight: Flight?,
        motion: MotionTokens,
    ) {
        arrival = flight?.takeIf { it.usable() }?.let { DockArrival(pin, it, motion.sendFly, personal = true) }
    }

    fun finish(previous: DockArrival) {
        if (arrival === previous) arrival = null
    }
}

private fun Flight.usable(): Boolean =
    source.x.isFinite() && source.y.isFinite() && dock.x.isFinite() && dock.y.isFinite() &&
        lift.isFinite() && lift >= ZERO

internal class DockArrival(
    val pin: PinId,
    private val flight: Flight,
    val token: MotionSpec,
    private val personal: Boolean = false,
) {
    /** The animation spec supplies eased progress. Reduced motion fades at the dock without travel. */
    fun frame(progress: Float): DockFrame {
        val t = progress.coerceIn(ZERO, ONE)
        if (token.path != MotionPath.Arc && (!personal || token.fade)) return DockFrame(flight.dock, ONE - t)
        return DockFrame(flight.position((t * Flight.DURATION).roundToLong()), ONE)
    }
}

internal data class DockFrame(
    val center: Point,
    val alpha: Float,
)

/** Supply source and dock centres in this overlay's pixel coordinates. The persistent row owns accessibility. */
@Composable
internal fun PinFlightLayer(
    dock: EvidenceDock,
    title: (PinId) -> String,
    style: TextStyle,
) {
    val current = dock.arrival ?: return
    val progress = remember(current) { Animatable(ZERO) }
    DisposableEffect(dock, current) {
        onDispose { dock.finish(current) }
    }
    LaunchedEffect(current) {
        progress.animateTo(ONE, current.token.spec)
        dock.finish(current)
    }
    FlyingTitle(title(current.pin), style) { current.frame(progress.value) }
}

@Composable
internal fun FlyingTitle(
    title: String,
    style: TextStyle,
    position: () -> DockFrame,
) {
    val ink = if (Studio.dark) Studio.colors.onPaper else Studio.colors.onAccent
    BasicText(
        text = title,
        style = style.copy(color = ink),
        maxLines = MAX_TITLE_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .clearAndSetSemantics {}
                .graphicsLayer {
                    val frame = position()
                    translationX = frame.center.x - size.width * HALF
                    translationY = frame.center.y - size.height * HALF
                    alpha = frame.alpha
                }.background(Studio.colors.pin, Studio.shapes.card)
                .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
    )
}

private const val MAX_TITLE_LINES = 1
private const val ZERO = 0f
private const val HALF = 0.5f
private const val ONE = 1f
