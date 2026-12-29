package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** All visible copy and actions in reading order, including disabled controls. Take a fresh snapshot each time. */
internal data class EdgeView(
    val lines: List<String>,
    val actions: List<String> = emptyList(),
    val media: List<String> = emptyList(),
    val panes: List<String> = listOf("phone"),
    val busy: Boolean = false,
    val disabled: Set<Int> = emptySet(), // Zero-based positions in actions.
)

internal interface EdgeUi {
    fun view(): EdgeView
    fun tap(label: String)
    fun advance(milliseconds: Long)
    fun resize(widthDp: Int)
    fun back()
}

private fun EdgeView.readable() =
    !busy && lines.isNotEmpty() && panes.isNotEmpty() && disabled.all { it in actions.indices } &&
        (lines + actions).all { it.isNotBlank() && it.none { c -> c in "<>{}" } }

/** Supply independent, reviewed copy and a fresh session. No release verdict is produced. */
internal fun walkEdge(ui: EdgeUi, path: List<String>, expected: EdgeView, wide: Boolean = false) {
    require(path.isNotEmpty() && expected.readable())
    val parents = path.map { label ->
        val before = ui.view()
        assertTrue("Unreadable parent", before.readable())
        val target = before.actions.indices.singleOrNull { before.actions[it] == label }
        assertTrue("Need one enabled action", target != null && target !in before.disabled)
        ui.tap(label)
        before
    }
    val target = if (wide) expected.copy(panes = listOf("phone-in-wide-window")) else expected
    if (wide) {
        assertEquals(expected, ui.view())
        ui.resize(1024)
    }
    assertEquals(target, ui.view())
    ui.advance(30_000)
    assertEquals(target, ui.view())
    if (wide) {
        ui.resize(360)
        assertEquals(expected, ui.view())
    }
    for (parent in parents.asReversed()) {
        ui.back()
        assertEquals(parent, ui.view())
    }
}
