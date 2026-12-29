package studio.ui.testkit.robot

/** A publication uses distinct node identities. Only spoken groups set container. */
class MergedNode(
    val role: String,
    val name: String? = null,
    val state: String? = null,
    val container: Boolean = false,
    customActions: List<String> = emptyList(),
    children: List<MergedNode> = emptyList(),
) {
    val customActions = customActions.toList()
    val children = children.toList()
}

sealed interface ReaderAction {
    object Focus : ReaderAction
    object Activate : ReaderAction
    object Back : ReaderAction
    data class Scroll(val forward: Boolean) : ReaderAction
    data class SetText(val text: String) : ReaderAction
    data class Custom(val name: String) : ReaderAction {
        init { require(name.isNotBlank()) }
    }
}

data class SpokenTarget(
    val role: String,
    val name: String,
    val state: String? = null,
    val group: String? = null,
) {
    init {
        require(role.isNotBlank() && name.isNotBlank())
        require(state?.isBlank() != true && group?.isBlank() != true)
    }
}

data class IntendedInput(val action: ReaderAction, val target: SpokenTarget? = null) {
    init { require((action == ReaderAction.Back) == (target == null)) }
}

data class A11yProblem(val kind: Kind, val paths: List<String>) {
    enum class Kind { Unlabelled, Missing, Ambiguous, Unreachable, Cycle, Changed, Rejected }
}

/** Serial host. Reuse the root until content or host changes, including across focus-only updates. */
interface MergedSemantics {
    fun merged(): MergedNode

    /** Actual traversal focus. Across roots certify layout-only reflow with unchanged actions, or return null. */
    fun retainedFocus(previous: MergedNode, root: MergedNode): MergedNode? = null

    /** Null starts traversal. Return the actual new focus, or null at the end. */
    fun advance(root: MergedNode, after: MergedNode?): MergedNode?

    /** Atomically reject a stale publication, lost focus or unavailable action. Only Back has no target. */
    fun dispatch(root: MergedNode, focused: MergedNode?, action: ReaderAction): Boolean

    /** Ordered, non-consuming transcript for this observation, across screen replacements. */
    fun announcements(): List<String>
}

private val spaces = Regex("[\\s\\p{Z}]+")
private fun String.spoken() = trim().replace(spaces, " ")

class ScreenReaderRobot(private val rule: MergedSemantics) {
    private val failures = mutableListOf<A11yProblem>()
    val problems: List<A11yProblem> get() = failures.toList()
    val heard: List<String> get() = rule.announcements().toList()

    private fun fail(kind: A11yProblem.Kind, paths: List<String>): Nothing {
        val problem = A11yProblem(kind, paths)
        failures.add(problem)
        throw AssertionError(problem)
    }

    private class Stop(val node: MergedNode, val group: MergedNode, val path: String)

    private fun select(stops: Collection<Stop>, target: SpokenTarget): Stop {
        val candidates = stops.filter {
            it.node.role == target.role && (target.group == null || it.group.name?.spoken() == target.group.spoken())
        }
        fun matchesState(stop: Stop) = target.state == null || stop.node.state?.spoken() == target.state.spoken()
        val named = candidates.filter { it.node.name?.spoken() == target.name.spoken() }
        val matches = named.filter(::matchesState)
        if (matches.isEmpty()) {
            val blank = candidates.filter { it.node.name.isNullOrBlank() && matchesState(it) }
            if (blank.isNotEmpty()) fail(A11yProblem.Kind.Unlabelled, blank.map { it.path })
            fail(A11yProblem.Kind.Missing, named.map { it.path }.ifEmpty { listOf("/") })
        }
        // State can narrow a search across containers, never excuse duplicate names within one.
        val groups = matches.map { it.group }.toSet()
        val conflicts = named.filter { it.group in groups }
        if (conflicts.size > 1) fail(A11yProblem.Kind.Ambiguous, conflicts.map { it.path })
        return matches.single()
    }

    private fun indexTree(root: MergedNode): Map<MergedNode, Stop> {
        val stops = linkedMapOf<MergedNode, Stop>()
        fun index(node: MergedNode, group: MergedNode, path: String) {
            val previous = stops.put(node, Stop(node, group, path))
            if (previous != null) fail(A11yProblem.Kind.Ambiguous, listOf(previous.path, path))
            node.children.forEachIndexed { i, child ->
                index(child, if (node.container) node else group, "${path.removeSuffix("/")}/${child.role}[$i]")
            }
        }
        index(root, root, "/")
        return stops
    }

    fun perform(input: IntendedInput) {
        var root = rule.merged()
        val target = input.target
        if (target == null) {
            if (!rule.dispatch(root, null, input.action)) fail(A11yProblem.Kind.Rejected, listOf("/"))
            return
        }

        var stops = indexTree(root)
        val chosen = select(stops.values, target)
        var path = listOf(chosen.path)
        val offered = when (val action = input.action) {
            is ReaderAction.Custom -> {
                val names = chosen.node.customActions.filter { it.spoken() == action.name.spoken() }
                when (names.size) {
                    0 -> fail(A11yProblem.Kind.Missing, path)
                    1 -> ReaderAction.Custom(names.single())
                    else -> fail(A11yProblem.Kind.Ambiguous, path)
                }
            }
            else -> action
        }

        val visited = mutableSetOf<MergedNode>()
        var focus = rule.retainedFocus(root, root)?.takeIf { it === chosen.node }
        if (rule.merged() !== root) fail(A11yProblem.Kind.Changed, path)
        while (focus !== chosen.node) {
            val next = rule.advance(root, focus)
            val current = rule.merged()
            if (next == null || next !in stops) {
                fail(if (current === root) A11yProblem.Kind.Unreachable else A11yProblem.Kind.Changed, path)
            }
            // Reader completion can move focus without publishing a different tree.
            val actual = rule.retainedFocus(root, current)
            if (actual !== next && (actual != null || current !== root)) fail(A11yProblem.Kind.Changed, path)
            if (rule.merged() !== current) fail(A11yProblem.Kind.Changed, path)
            if (current !== root) {
                val updated = indexTree(current)
                val selected = select(updated.values, target)
                if (selected.node !== chosen.node || next !in updated ||
                    selected.group.name?.spoken() != chosen.group.name?.spoken()) {
                    fail(A11yProblem.Kind.Changed, path)
                }
                root = current
                stops = updated
                path = listOf(selected.path)
            }
            if (!visited.add(next)) fail(A11yProblem.Kind.Cycle, path + stops.getValue(next).path)
            focus = next
        }
        if (offered != ReaderAction.Focus && !rule.dispatch(root, focus, offered)) {
            fail(A11yProblem.Kind.Rejected, path)
        }
    }
}
