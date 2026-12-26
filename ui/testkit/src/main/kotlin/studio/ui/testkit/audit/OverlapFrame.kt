package studio.ui.testkit.audit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import java.util.IdentityHashMap

/** One observation only. The ordinal is the visible unmerged semantics index within the root. */
internal class OverlapFrame(
    private val observation: Int,
    private val coordinates: (Rect) -> String,
) {
    private class Site(
        val root: Int,
        val ordinal: Int,
        val node: SemanticsNode,
    )

    private val sites = IdentityHashMap<AuditNode, Site>()

    fun record(
        root: Int,
        ordinal: Int,
        node: SemanticsNode,
        text: List<AuditNode>,
    ) {
        for (item in text) sites[item] = Site(root, ordinal, node)
    }

    // Only called for an existing failure. Show the first pair of clipped line boxes in audit order.
    fun describe(
        first: AuditNode,
        second: AuditNode,
    ): String {
        val a = sites.getValue(first)
        val b = sites.getValue(second)
        val line = first.lines.first { second.lines.any(it::overlaps) }
        val hit = second.lines.first(line::overlaps)
        return "overlap=${first.tag},${second.tag} root=${a.root} observation=$observation " +
            a.detail("first", first.bounds, line) + " " + b.detail("second", second.bounds, hit) +
            " noticeInset=unknown paintOrder=unknown"
    }

    private fun Site.detail(
        key: String,
        clip: Bounds,
        line: Bounds,
    ): String {
        val placed = generateSequence(node.layoutInfo) { it.parentInfo }.all { it.isPlaced }
        val viewport =
            generateSequence(node.parent) { it.parent }
                .firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config }
        val scroll = viewport?.boundsInRoot?.let(coordinates) ?: "none"
        return "$key.ordinal=$ordinal $key.placed=$placed $key.clip.dp=${clip.box()} " +
            "$key.viewport.dp=$scroll $key.line.dp=${line.box()}"
    }

    private fun Bounds.box(): String = "$left,$top,${right - left},${bottom - top}"
}
