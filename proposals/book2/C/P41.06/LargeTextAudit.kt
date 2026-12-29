package studio.ui.testkit.audit

import java.nio.file.Files
import java.nio.file.Path
import java.util.Collections

data class AuditPhone(val width: Int, val height: Int, val density: Float) {
    init { require(width > 0 && height > 0 && density.isFinite() && density > 0) }
}

enum class HorizontalScroll { None, Required, PicturePan }

// Unclipped content coordinates in pixels. A null visualOverflow denotes a non-text node.
data class LargeTextNode(
    val id: String, val left: Int, val top: Int, val right: Int, val bottom: Int,
    val clickable: Boolean = false, val visualOverflow: Boolean? = null,
    val horizontal: HorizontalScroll = HorizontalScroll.None
) {
    init { require(id.isNotBlank() && right >= left && bottom >= top) }

    fun intersects(other: LargeTextNode) =
        maxOf(left, other.left) < minOf(right, other.right) && maxOf(top, other.top) < minOf(bottom, other.bottom)
}

data class AuditLayout(
    val phone: AuditPhone, val fontScale: Float, val maxScrollY: Int,
    val primary: String, val nodes: List<LargeTextNode>
)

class LargeTextAudit internal constructor(
    val sceneIds: List<String>, val exceptions: Map<String, String>, val assertions: Int,
    val violations: Map<String, List<String>>
) {
    val scenes get() = sceneIds.size

    fun assertPassed() {
        val failures = violations - exceptions.keys
        check(failures.isEmpty()) { failures.toString() }
    }
}

fun auditLargeText(
    registered: List<String>, small: AuditPhone, exceptionsFile: Path? = null,
    render: (String, AuditPhone, Float) -> AuditLayout
): LargeTextAudit {
    val ids = Collections.unmodifiableList(registered.toList())
    require(ids.isNotEmpty() && ids.none { it.isBlank() })
    require(ids.distinct().size == ids.size)
    val exceptions = mutableMapOf<String, String>()
    if (exceptionsFile != null) for (line in Files.readAllLines(exceptionsFile)) {
        val id = line.substringBefore('\t')
        val reason = line.substringAfter('\t', "").trim()
        require(id in ids && reason.isNotEmpty() && id !in exceptions) { "Invalid exception for $id" }
        exceptions[id] = reason
    }

    var assertions = 0
    val violations = mutableMapOf<String, MutableList<String>>()
    val minimum = 48.0 * small.density
    for (scene in ids) {
        val layout = render(scene, small, 2f)
        require(layout.phone == small && layout.fontScale == 2f && layout.maxScrollY >= 0) {
            "Wrong capture for $scene"
        }
        require(layout.nodes.distinctBy { it.id }.size == layout.nodes.size) { "Duplicate node in $scene" }

        fun verify(ok: Boolean, problem: String) {
            assertions++
            if (!ok) violations.getOrPut(scene) { mutableListOf() } += problem
        }

        val controls = mutableListOf<LargeTextNode>()
        val contentBottom = small.height.toLong() + layout.maxScrollY
        for (node in layout.nodes) {
            val id = node.id
            if (node.visualOverflow != null) {
                verify(!node.visualOverflow, "$id text overflow")
                verify(node.right > node.left && node.bottom > node.top && node.top >= 0 &&
                    node.bottom <= contentBottom, "$id text outside scroll range")
            }
            val pan = node.horizontal == HorizontalScroll.PicturePan && node.visualOverflow == null
            verify(pan || (node.horizontal == HorizontalScroll.None && node.left >= 0 && node.right <= small.width),
                "$id horizontal scroll")
            if (!node.clickable) continue
            verify(node.right.toLong() - node.left >= minimum, "$id width below 48 dp")
            verify(node.bottom.toLong() - node.top >= minimum, "$id height below 48 dp")
            for (other in controls) verify(!node.intersects(other), "$id overlaps ${other.id}")
            controls += node
        }
        val primary = controls.singleOrNull { it.id == layout.primary }
        verify(primary != null && primary.left >= 0 && primary.right <= small.width && primary.top >= 0 &&
            primary.bottom.toLong() - primary.top <= small.height &&
            primary.bottom <= contentBottom,
            "${layout.primary} unreachable by vertical scrolling")
    }
    val frozen = violations.mapValues { Collections.unmodifiableList(it.value) }
    return LargeTextAudit(ids, Collections.unmodifiableMap(exceptions), assertions, Collections.unmodifiableMap(frozen))
}
