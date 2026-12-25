package studio.ui.kit.components

import android.os.SystemClock
import androidx.compose.animation.core.animate
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.registerOnLayoutRectChanged
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.spatial.RelativeLayoutBounds
import androidx.compose.ui.unit.round
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.MotionSpec

/** Clickable owns its delegated node's pointer dispatch and delays presses inside a scroller.
 * Observe just the initial down at the theme boundary and yield to any consuming drag.
 */
internal class PressIndication(
    private val motion: MotionSpec,
) : IndicationNodeFactory {
    private val nodes = mutableListOf<PressNode>()
    private val status = ClickStatus()
    private var origin: LayoutCoordinates? = null

    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = System.identityHashCode(this)

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressNode(interactionSource, motion, nodes)

    val observer =
        Modifier
            .onPlaced { origin = it }
            .pointerInput(this) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val point = origin?.localToRoot(down.position) ?: return@awaitEachGesture
                    val target = hit(point) ?: return@awaitEachGesture
                    target.holdAt =
                        if (status.hasLongClick) {
                            down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
                        } else {
                            Long.MAX_VALUE
                        }
                    target.preview = FULL
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        target.preview = REST
                    }
                }
            }

    private fun hit(point: Offset): PressNode? {
        var best: PressNode? = null
        var area = Float.MAX_VALUE
        for (node in nodes) {
            val bounds = node.requireLayoutCoordinates().boundsInRoot()
            val size = bounds.width * bounds.height
            if (size <= area && bounds.contains(point) && !node.covered(point)) {
                best = node
                area = size
            }
        }
        return best?.takeUnless { status.disabled(it) }
    }
}

/** Disabled controls also consume down. Read only the clickable's own enabled state, without walking the tree. */
private class ClickStatus : SemanticsPropertyReceiver {
    private var off = false
    var hasLongClick = false
        private set

    override fun <T> set(
        key: SemanticsPropertyKey<T>,
        value: T,
    ) {
        if (key == SemanticsProperties.Disabled) off = true
        if (key == SemanticsActions.OnLongClick) hasLongClick = true
    }

    fun disabled(press: PressNode): Boolean {
        val owner = press.node as? SemanticsModifierNode ?: return false
        off = false
        hasLongClick = false
        with(owner) { this@ClickStatus.applySemantics() }
        return off
    }
}

private class PressNode(
    private val source: InteractionSource,
    private val motion: MotionSpec,
    private val nodes: MutableList<PressNode>,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    var preview by mutableFloatStateOf(REST)
    var holdAt = Long.MAX_VALUE
    private var position: RelativeLayoutBounds? = null
    private var watch: DelegatableNode.RegistrationHandle? = null
    private var depth by mutableFloatStateOf(REST)
    private var animation: Job? = null
    private val fade by lazy { Paint() }
    private var bounds = Rect.Zero

    override fun onAttach() {
        nodes.add(this)
        watch = registerOnLayoutRectChanged(IMMEDIATE, IMMEDIATE) { position = it }
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            source.interactions.collect { event ->
                if (event is PressInteraction) respond(event)
            }
        }
    }

    override fun onDetach() {
        nodes.remove(this)
        watch?.unregister()
        position = null
        preview = REST
        depth = REST
    }

    fun covered(point: Offset): Boolean = position?.calculateOcclusions()?.any { it.contains(point.round()) } == true

    private fun respond(event: PressInteraction) {
        animation?.cancel()
        when (event) {
            is PressInteraction.Press -> depth = FULL
            is PressInteraction.Cancel -> depth = REST
            is PressInteraction.Release -> release()
        }
    }

    private fun release() {
        // CombinedClickable already signalled the long action before the finger came up.
        if (SystemClock.uptimeMillis() < holdAt) tick()
        holdAt = Long.MAX_VALUE
        animation =
            coroutineScope.launch {
                animate(depth, REST, animationSpec = motion.spec) { value, _ -> depth = value }
            }
    }

    private fun tick() {
        val player = currentValueOf(LocalHapticPlayer)
        if (player == null) {
            currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.SegmentTick)
        } else {
            player(Haptics.tick)
        }
    }

    override fun ContentDrawScope.draw() {
        val amount = maxOf(preview, depth)
        if (amount == REST) {
            drawContent()
            return
        }
        if (bounds.size != size) bounds = Rect(Offset.Zero, size)
        fade.alpha = FULL - amount * DIM
        scale(FULL - amount * (FULL - motion.fromScale)) {
            drawContext.canvas.withSaveLayer(bounds, fade) { this@draw.drawContent() }
        }
    }
}

private const val IMMEDIATE = 0L
private const val REST = 0f
private const val FULL = 1f
private const val DIM = 0.18f
