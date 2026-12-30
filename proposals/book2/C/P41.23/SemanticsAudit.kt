package studio.ui.testkit.audit

import java.nio.file.Files
import java.nio.file.Path
import java.text.Normalizer
import java.util.Collections
import studio.ui.testkit.robot.MergedNode

/** Describe the intended label, state and heading independently of the observed merged node. */
data class SemanticsItem(
    val node: MergedNode,
    val interactive: Boolean,
    val visibleLabel: String? = null,
    val expectedState: String? = null,
    val heading: Boolean = false,
    val markedHeading: Boolean = false,
    val id: String? = null,
    val focusable: Boolean = true
)

/** The root is a structural envelope. Supply every descendant once and actual traversal stops by identity. */
data class SemanticsCapture(
    val root: MergedNode, val readingOrder: List<SemanticsItem>, val traversal: List<MergedNode>
)

enum class SemanticsRule { Name, InternalName, Duplicate, Label, State, Heading, Order }
data class SemanticsIssue(val scene: String, val rule: SemanticsRule, val position: Int)

class SemanticsAudit internal constructor(
    val sceneIds: List<String>, val nodes: Int, val violations: List<SemanticsIssue>,
    val exceptions: Map<Pair<String, SemanticsRule>, String>
) {
    val scenes get() = sceneIds.size
    val stale = Collections.unmodifiableSet(exceptions.keys - violations.map { it.scene to it.rule })
    val failures = Collections.unmodifiableList(violations.filter { (it.scene to it.rule) !in exceptions })

    fun assertPassed() {
        check(stale.isEmpty() && failures.isEmpty()) { "Stale $stale, violations $failures" }
    }
}

private val gaps = Regex("[\\s\\p{Z}]+")
private fun String?.normalized() = Normalizer.normalize(orEmpty(), Normalizer.Form.NFC)
    .replace(gaps, " ").trim().lowercase()

private val internalName = Regex(
    """(?:@?(?:[\w.]+:)?id/\S+|(?:file|content)://.+|[^/\s]+(?:/[^/\s]+)+|""" +
        """.+\.[a-z][a-z0-9]{0,9}|[a-z0-9]+(?:_[a-z0-9]+)+|[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})"""
)

fun auditSemantics(
    registered: List<String>, exceptionsFile: Path? = null, capture: (String) -> SemanticsCapture
): SemanticsAudit {
    val ids = Collections.unmodifiableList(registered.toList())
    require(ids.isNotEmpty() && ids.none { it.isBlank() } && ids.distinct().size == ids.size)
    val exceptions = mutableMapOf<Pair<String, SemanticsRule>, String>()
    if (exceptionsFile != null) for (line in Files.readAllLines(exceptionsFile)) {
        if (line.isBlank() || line == "# Accessibility exceptions") continue
        if (line.startsWith("<!--") && line.endsWith("-->") && '\t' !in line) continue
        val fields = line.split('\t')
        require(fields.size == 3 && fields[0] in ids && fields[2].isNotBlank()) { "Invalid exception" }
        val key = fields[0] to SemanticsRule.valueOf(fields[1])
        require(exceptions.put(key, fields[2].trim()) == null) { "Duplicate exception for $key" }
    }

    val issues = mutableListOf<SemanticsIssue>()
    var nodes = 0
    for (scene in ids) {
        val (root, items, traversal) = capture(scene)
        val containers = mutableMapOf<MergedNode, MergedNode>()
        fun index(parent: MergedNode, container: MergedNode) {
            for (node in parent.children) {
                require(node !== root && containers.put(node, container) == null) { "Repeated node in $scene" }
                index(node, if (node.container) node else container)
            }
        }
        index(root, root)
        val captured = items.map { it.node }.toSet()
        require(items.isNotEmpty() && items.size == containers.size && captured == containers.keys) {
            "Missing or duplicate metadata in $scene"
        }
        nodes += items.size
        val names = mutableSetOf<Pair<MergedNode, String>>()
        val stops = mutableListOf<MergedNode>()
        for ((position, item) in items.withIndex()) {
            fun issue(rule: SemanticsRule) { issues += SemanticsIssue(scene, rule, position) }
            val node = item.node
            val name = node.name.normalized()
            val control = item.interactive || node.customActions.isNotEmpty()
            if (item.focusable) stops += node
            if ((control || item.heading) && !item.focusable) issue(SemanticsRule.Order)
            if ((control || item.heading) && name.isEmpty()) issue(SemanticsRule.Name)
            if (name.isNotEmpty()) {
                if (name == item.id.normalized() || internalName.matches(name)) issue(SemanticsRule.InternalName)
                if (!names.add(containers.getValue(node) to name)) issue(SemanticsRule.Duplicate)
            }
            if (control && item.visibleLabel.normalized() !in name) issue(SemanticsRule.Label)
            if (item.heading && !item.markedHeading) issue(SemanticsRule.Heading)
            val state = item.expectedState.normalized()
            if (item.expectedState != null) {
                val spoken = name.replaceFirst(item.visibleLabel.normalized(), "")
                val folded = Regex("""(?<![\p{L}\p{N}])${Regex.escape(state)}(?![\p{L}\p{N}])""")
                if (state.isEmpty() || state != node.state.normalized() || folded.containsMatchIn(spoken)) {
                    issue(SemanticsRule.State)
                }
            }
        }
        if (stops != traversal) {
            val first = (0 until minOf(stops.size, traversal.size)).firstOrNull { stops[it] !== traversal[it] }
            issues += SemanticsIssue(scene, SemanticsRule.Order, first ?: minOf(stops.size, traversal.size))
        }
    }
    return SemanticsAudit(ids, nodes, Collections.unmodifiableList(issues), Collections.unmodifiableMap(exceptions))
}
