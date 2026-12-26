package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import studio.kernel.ThreadId

private const val NO_VIEWERS = 0
private const val NO_DOCK_WIDTH = 0
private const val NO_DOCK_TAB = 0L

public val LocalEvidenceAnchors: ProvidableCompositionLocal<EvidenceAnchors?> = staticCompositionLocalOf { null }

/** One phone playback. Only placed rows and group pages can supply a flight origin. */
@Stable
public class EvidenceAnchors(
    private val hint: @Composable (ThreadId, Int?) -> Modifier = { _, _ -> Modifier },
) {
    private val sources = mutableMapOf<Pair<ThreadId, Int?>, Source>()
    private var dockGeneration = NO_DOCK_TAB
    private var measuredDock = NO_DOCK_TAB
    private var measuredDockWidth by mutableIntStateOf(NO_DOCK_WIDTH)
    internal var viewers by mutableIntStateOf(NO_VIEWERS)
    public val viewing: Boolean get() = viewers > NO_VIEWERS

    /** Width of the most recent placed dock tab's touch target in pixels. */
    public val dockWidthPx: Int get() = measuredDockWidth

    /** Attach to the outer dock tab so the reported width includes its touch target. */
    @Composable
    public fun dockAnchor(): Modifier = remember(this) { DockAnchor(this) }

    public fun source(
        thread: ThreadId,
        seq: Int?,
    ): LayoutCoordinates? = sources[thread to seq]?.placed?.takeIf { it.isAttached }

    @Composable
    internal fun anchor(
        thread: ThreadId,
        seq: Int?,
    ): Modifier {
        val key = remember(thread, seq) { thread to seq }
        val holder = remember(this, key) { Source() }
        DisposableEffect(holder) {
            sources[key] = holder
            onDispose {
                if (sources[key] === holder) sources.keys.remove(key)
            }
        }
        return Modifier.onPlaced { holder.placed = it }.then(if (viewing) Modifier else hint(thread, seq))
    }

    private class Source {
        var placed: LayoutCoordinates? = null
    }

    private data class DockAnchor(
        val anchors: EvidenceAnchors,
    ) : ModifierNodeElement<DockNode>() {
        override fun create(): DockNode = DockNode(anchors)

        override fun update(node: DockNode) = node.update(anchors)

        override fun InspectorInfo.inspectableProperties() {
            name = "dockAnchor"
        }
    }

    private class DockNode(
        private var anchors: EvidenceAnchors,
    ) : Modifier.Node(),
        LayoutAwareModifierNode {
        private var generation = NO_DOCK_TAB
        private var placed: LayoutCoordinates? = null

        override fun onAttach() {
            generation = ++anchors.dockGeneration
        }

        override fun onPlaced(coordinates: LayoutCoordinates) {
            if (!isAttached || !coordinates.isAttached) return
            placed = coordinates
            publish(coordinates.size.width)
        }

        override fun onRemeasured(size: IntSize) {
            if (isAttached && placed?.isAttached == true) publish(size.width)
        }

        override fun onDetach() {
            retire()
            placed = null
        }

        fun update(next: EvidenceAnchors) {
            if (anchors === next) return
            if (isAttached) retire()
            anchors = next
            if (!isAttached) return
            generation = ++anchors.dockGeneration
            placed?.takeIf { it.isAttached }?.let { publish(it.size.width) }
        }

        private fun publish(width: Int) {
            if (generation < anchors.measuredDock) return
            anchors.measuredDock = generation
            anchors.measuredDockWidth = width
        }

        private fun retire() {
            // Leave the generation claimed so an older tab cannot return after this one detaches.
            if (generation == anchors.measuredDock) anchors.measuredDockWidth = NO_DOCK_WIDTH
        }
    }
}

@Composable
public fun Modifier.evidenceSource(
    thread: ThreadId,
    seq: Int? = null,
): Modifier = then(LocalEvidenceAnchors.current?.anchor(thread, seq) ?: Modifier)

@Composable
public fun evidenceViewer() {
    val anchors = LocalEvidenceAnchors.current ?: return
    DisposableEffect(anchors) {
        anchors.viewers++
        onDispose { anchors.viewers-- }
    }
}
