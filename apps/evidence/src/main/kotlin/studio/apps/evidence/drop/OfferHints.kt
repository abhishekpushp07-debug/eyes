package studio.apps.evidence.drop

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.delay
import studio.engine.query.earlierMessageGrant
import studio.engine.query.infoGrant
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.InfoTarget
import studio.ui.kit.Studio

/** One clock per live offer. Scrolling out of sight resets the wait but never repeats a completed sweep. */
@Stable
internal class OfferHints(
    private val owner: TitleSession,
    private val enabled: Boolean,
) {
    private val selectors = owner.selectors
    private val clocks = mutableStateMapOf<PinId, ManualPin<PinId>>()

    fun update(active: Set<PinId>) {
        if (!enabled) return
        for (id in clocks.keys - active) clocks.remove(id)?.expire()
        for (id in active) {
            if (id !in clocks) clocks[id] = ManualPin(id, true)
        }
    }

    private fun match(
        thread: ThreadId,
        seq: Int?,
    ): PinId? =
        if (seq == null) {
            val frame = owner.state.value
            frame.infoGrant(InfoTarget(thread, "created")) ?: frame.earlierMessageGrant(thread)
        } else {
            selectors.matchingOffer(thread, seq)
        }

    @Composable
    fun hint(
        thread: ThreadId,
        seq: Int?,
    ): Modifier {
        if (!enabled || clocks.isEmpty() || Studio.reduceMotion) return Modifier
        val id = match(thread, seq) ?: return Modifier
        val clock = clocks[id] ?: return Modifier
        return sweep(clock) { match(thread, seq) == id }
    }
}

@Composable
private fun sweep(
    clock: ManualPin<PinId>,
    current: () -> Boolean,
): Modifier {
    var visible by remember(clock) { mutableStateOf(false) }
    val progress = remember(clock) { Animatable(END) }
    val spec = Studio.motion.pinDrop.spec
    val center = Studio.colors.pin.copy(alpha = GLEAM)
    val edge = center.copy(alpha = START)
    LaunchedEffect(clock, visible) {
        if (visible) {
            progress.snapTo(END)
            clock.glint(START_MS, true)
            try {
                delay(ManualPin.WAIT_MS)
                if (current() && clock.glint(ManualPin.WAIT_MS, true)) {
                    progress.snapTo(START)
                    progress.animateTo(END, spec)
                }
            } finally {
                clock.glint(START_MS, false)
            }
        }
    }
    return Modifier
        .onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
        .drawWithContent {
            drawContent()
            if (visible && progress.value < END) {
                val width = size.width * BAND
                val x = (size.width + width + width) * progress.value - width
                val brush =
                    Brush.linearGradient(
                        listOf(edge, center, edge),
                        Offset(x - width, size.height),
                        Offset(x + width, START),
                    )
                drawRect(brush)
            }
        }
}

private const val GLEAM = 0.14f
private const val BAND = 0.12f
private const val START = 0f
private const val END = 1f
private const val START_MS = 0L
