package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Use the mounted chat modifier, including its placement callbacks. No More or message action may be invoked.
@OptIn(InternalComposeApi::class)
internal fun checkHeaderHistory(mount: ((SemanticsOwner) -> Unit, @Composable () -> Unit) -> Unit) {
    checkReplacements()
    val type = Class.forName("studio.apps.chat.timeline.PhotoRoutes")
    val create = type.declaredConstructors.single { !it.isSynthetic }.apply { isAccessible = true }
    val more = type.declaredMethods.single { it.name == "more" }
    val bounds = Class.forName("studio.apps.chat.PressBounds").constructors.single { it.parameterCount == ONE }
    val history = HeaderHistory()
    var active = false
    val rows = create.newInstance("synthetic", { active })
    val other = create.newInstance("synthetic", { false })
    val twin = create.newInstance("synthetic", { false })

    fun verify(tree: SemanticsOwner) {
        val raw = tree.getAllSemanticsNodes(false)
        val placed = raw.filter { SemanticsActions.OnClick in it.config && it.layoutInfo.isPlaced }
        val node = placed.first { it.shortSide() == null }
        val sibling = placed.single { it.id != node.id && it.boundsInRoot == node.boundsInRoot }
        val cached = raw.single { SemanticsActions.OnClick in it.config && !it.layoutInfo.isPlaced }
        checkHeaderOwners(node, cached, sibling)
        checkHeaderOwners(sibling, cached, node)
        check(history.sample(rows, node, ONE, raw) == "1 1 1 1 1 1 -1 -1 -1 1 1 1")
        check(history.sample(rows, cached, ONE, raw) == "0 1 1 1 1 1 -1 -1 -1 1 1 1")
        check(history.sample(other, node, ONE, raw) == "1 1 1 0 1 0 -1 -1 -1 1 1 1")
        active = true
        check(history.sample(rows, node, TWO, raw) == null)
        active = false
        check(history.sample(rows, node, THREE, raw) == "1 1 1 1 1 1 0 0 0 1 1 1")
        check(history.sample(other, node, THREE, raw) == "1 1 1 0 1 0 -1 -1 -1 1 1 1")
    }

    mount(::verify) {
        for ((route, height) in listOf(rows to FULL, other to CUT, twin to FULL)) {
            val press = bounds.newInstance(mutableStateOf<Any?>(null))
            val target = Modifier.size(FULL.dp, height.dp).semantics { onClick { error("invoked") } }
            Box(more.invoke(route, target, press, currentComposer, ZERO) as Modifier)
        }
        Layout(content = {
            Box(Modifier.size(FULL.dp).semantics { onClick { error("invoked") } })
        }) { children, constraints ->
            val child = children.single().measure(constraints)
            layout(child.width, child.height) {}
        }
    }
}

private fun checkHeaderOwners(
    node: SemanticsNode,
    cached: SemanticsNode,
    sibling: SemanticsNode,
) {
    val frame = node.layoutInfo.coordinates
    val detached =
        object : LayoutCoordinates by frame {
            override val isAttached = false
        }
    val sample = HeaderHistory.Sample(Any(), null, Any())
    val unknown = "1 -1 -1 0 1 0 0 0"
    check(sample.fields(null, listOf(node), true, sample) == "$unknown 0 -1 -1")
    check(sample.fields(detached, listOf(node), true, sample) == "$unknown 1 0 0")
    check(sample.fields(frame, emptyList(), true, sample) == "$unknown 1 1 0")
    check(sibling.layoutInfo.coordinates !== frame)
    check(sample.fields(frame, listOf(sibling), true, sample) == "$unknown 1 1 0")
    check(sample.fields(frame, listOf(node, sibling), true, sample) == "1 1 1 0 1 0 0 0 1 1 1")
    check(sample.fields(frame, listOf(sibling, node), true, sample) == "1 1 1 0 1 0 0 0 1 1 1")
    check(sample.fields(frame, listOf(node, node), true, sample) == "$unknown 1 1 2")
    check(sample.fields(cached.layoutInfo.coordinates, listOf(cached), true, sample) == "1 0 -1 0 1 0 0 0 1 1 1")
}

private fun checkReplacements() {
    val press = Any()
    val token = Any()
    val interval = Any()
    val before = HeaderHistory.Sample(press, token, interval)
    check(HeaderHistory.Sample(Any(), Any(), Any()).changes(before) == "1 1 1")
    check(HeaderHistory.Sample(press, token, Any()).changes(before) == "0 0 1")
    check(HeaderHistory.Sample(press, null, interval).changes(before) == "0 1 0")
}

private const val ZERO = 0
private const val ONE = 1
private const val TWO = 2
private const val THREE = 3
private const val CUT = 47
private const val FULL = 48
