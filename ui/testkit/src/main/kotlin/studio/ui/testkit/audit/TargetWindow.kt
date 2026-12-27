package studio.ui.testkit.audit

import android.graphics.Matrix
import android.graphics.RectF
import android.view.View
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.InteroperableComposeUiNode
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes

// The AndroidView slot can be clipped in its parent's composition even when the child
// still reports its full size. Bind the slot by View identity, never by labels or position.
@OptIn(InternalComposeUiApi::class)
internal fun RootForTest.outerWindow(): TargetWindow? {
    val child = (this as? ViewRootForTest)?.view ?: return null
    val ancestors = generateSequence(child.parent) { it.parent }
    val parent = ancestors.filterIsInstance<ViewRootForTest>().firstOrNull() ?: return null
    val path = ancestors.takeWhile { it !== parent.view }.toList()
    val bridge =
        parent.semanticsOwner.getAllSemanticsNodes(false).firstNotNullOfOrNull { node ->
            val view = (node.layoutInfo as? InteroperableComposeUiNode)?.getInteropView()
            if (view != null && path.any { it === view }) view to node else null
        }
    val (host, slot) = checkNotNull(bridge) { "Missing enclosing AndroidView slot" }
    val outer = parent.outerWindow()
    val clip =
        if (outer == null) {
            slot.boundsInWindow
        } else {
            slot.boundsInRoot.intersect(parent.semanticsOwner.rootSemanticsNode.boundsInRoot)
        }
    val (matrix, dispatch) = child.toHost(host)
    return TargetWindow(matrix, dispatch, slot.layoutInfo.coordinates, clip, outer)
}

// Stop at the host. Its placement and graphics layers are already in the slot coordinates.
private fun View.toHost(host: View): Pair<Matrix, RectF> {
    val dispatch = RectF(ORIGIN, ORIGIN, width.toFloat(), height.toFloat())
    val matrix = Matrix()
    var current = this
    while (current !== host) {
        val container = current.parent as View
        val dx = (current.left - container.scrollX).toFloat()
        val dy = (current.top - container.scrollY).toFloat()
        matrix.postConcat(current.matrix)
        matrix.postTranslate(dx, dy)
        // clipChildren affects drawing. Default touch dispatch still checks every container.
        if (!dispatch.isEmpty) {
            current.matrix.mapRect(dispatch)
            dispatch.offset(dx, dy)
            if (!dispatch.intersect(ORIGIN, ORIGIN, container.width.toFloat(), container.height.toFloat())) {
                dispatch.setEmpty()
            }
        }
        current = container
    }
    return matrix to dispatch
}

/** Short-lived projection for one observation. The audit retains only numbers. */
internal class TargetWindow(
    private val toHost: Matrix,
    private val dispatch: RectF,
    private val slot: LayoutCoordinates,
    private val clip: Rect,
    private val outer: TargetWindow?,
) {
    private fun project(point: Offset): Offset =
        if (outer == null) slot.localToWindow(point) else slot.localToRoot(point)

    private fun project(
        bounds: Rect,
        forTouch: Boolean = false,
    ): Rect {
        if (bounds.isEmpty) return Rect.Zero
        val box = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
        toHost.mapRect(box)
        if (forTouch && (dispatch.isEmpty || !box.intersect(dispatch))) return Rect.Zero
        val a = project(Offset(box.left, box.top))
        val b = project(Offset(box.right, box.bottom))
        return Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    }

    private fun hit(bounds: Rect): Rect {
        val cut = project(bounds, forTouch = true).intersect(clip)
        if (cut.isEmpty) return Rect.Zero
        return outer?.hit(cut) ?: cut
    }

    private fun bounds(rect: Rect): Rect {
        val mapped = project(rect)
        return outer?.bounds(mapped) ?: mapped
    }

    // Retain the root-relative diagnostic origin while counting physical pixels.
    fun relativeHit(
        touch: Rect,
        root: Rect,
    ): Rect {
        val actual = hit(touch)
        if (actual.isEmpty) return Rect.Zero
        val local = actual.translate(-bounds(root).topLeft)
        // Magnification cannot excuse a target already too small inside its own root.
        return Rect(
            local.left,
            local.top,
            local.left + minOf(touch.width, local.width),
            local.top + minOf(touch.height, local.height),
        )
    }

    fun describe(
        node: SemanticsNode,
        root: Rect,
        density: Float,
    ): String {
        val slotBounds = outer?.hit(clip) ?: clip
        val touch = node.touchBoundsInRoot
        return "owner.dp=${bounds(root).coordinates(density)} slot.dp=${slotBounds.coordinates(density)} " +
            "paint.dp=${bounds(node.boundsInRoot).coordinates(density)} " +
            "touch.dp=${bounds(touch).coordinates(density)} " +
            "hit.dp=${hit(touch.intersect(root)).coordinates(density)}"
    }
}

private const val ORIGIN = 0f
