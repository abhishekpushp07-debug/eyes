package studio.ui.testkit

import studio.ui.kit.touch.TargetSize
import studio.ui.testkit.robot.*
import studio.ui.testkit.robot.A11yProblem.Kind.*
import studio.ui.testkit.robot.ReaderAction.*

private fun group(name: String, vararg nodes: MergedNode) =
    MergedNode("Group", name, container = true, children = nodes.toList())

private class Host(var root: MergedNode) : MergedSemantics {
    val speech = mutableListOf<String>()
    val visits = mutableListOf<MergedNode>()
    val calls = mutableListOf<ReaderAction>()
    var order = root.children
    var retained: (MergedNode, MergedNode) -> MergedNode? = { _, _ -> null }
    override fun retainedFocus(previous: MergedNode, root: MergedNode) = retained(previous, root)
    var onFocus: (MergedNode) -> Unit = {}
    var submit: (MergedNode?, ReaderAction) -> Boolean = { _, _ -> true }
    override fun merged() = root
    override fun announcements() = speech

    override fun advance(root: MergedNode, after: MergedNode?): MergedNode? {
        check(root === this.root)
        val node = order.getOrNull(if (after == null) 0 else order.indexOf(after) + 1) ?: return null
        visits.add(node)
        onFocus(node)
        return node
    }

    override fun dispatch(root: MergedNode, focused: MergedNode?, action: ReaderAction): Boolean {
        check(root === this.root && focused === (if (action == Back) null else visits.last()))
        calls.add(action)
        return submit(focused, action)
    }
}

private fun failure(robot: ScreenReaderRobot, input: IntendedInput, kind: A11yProblem.Kind, vararg paths: String) {
    val error = runCatching { robot.perform(input) }.exceptionOrNull()
    check(error is AssertionError && paths.all { it in error.message.orEmpty() })
    check(robot.problems.last() == A11yProblem(kind, paths.toList()))
}

private val open = IntendedInput(Activate, SpokenTarget("Button", "Open", "Ready"))
private const val resultPath = "/Group[0]/Row[0]/Button[0]"

private fun route(label: String?, duplicate: Boolean = false) {
    val field = MergedNode("Field", "Search")
    val result = MergedNode("Button", "Result", customActions = listOf(" View  details "))
    val list = MergedNode("List", "Rows")
    val choice = MergedNode("Button", label, "Ready")
    val confirm = MergedNode("Button", "Confirm", "Armed")
    val host = Host(group("Start", field))
    val robot = ScreenReaderRobot(host)
    var complete = false
    host.submit = { node, action ->
        when {
            node === field && action == SetText("x") -> {
                host.root = group("Results", field, result)
                host.order = listOf(field, result)
                host.speech.addAll(listOf("Updated", "One result"))
            }
            node === result && action == Custom(" View  details ") -> {
                host.root = group("Details")
                host.order = emptyList()
                host.speech.add("Details")
            }
            node == null && action == Back -> {
                host.root = group("Page", list)
                host.order = listOf(list)
                host.speech.add("Updated")
            }
            node === list && action == Scroll(true) -> {
                val rows = mutableListOf(MergedNode("Row", children = listOf(choice)))
                if (duplicate) rows.add(MergedNode("Row", children = listOf(MergedNode("Button", " Open ", "Read"))))
                host.root = group("Page", group("Choices", *rows.toTypedArray()), list)
                host.order = listOf(list, choice)
            }
            node === choice && action == Activate -> {
                host.root = group("Second press", confirm)
                host.order = listOf(confirm)
                host.speech.add("Armed")
            }
            node === confirm && action == Activate -> {
                complete = true
                host.speech.add("Finished")
            }
            else -> error("Unexpected action")
        }
        true
    }
    val search = SpokenTarget("Field", "Search")
    listOf(
        IntendedInput(Focus, search),
        IntendedInput(SetText("x"), search),
        IntendedInput(Custom("View details"), SpokenTarget("Button", "Result")),
        IntendedInput(Back),
        IntendedInput(Scroll(true), SpokenTarget("List", "Rows")),
    ).forEach(robot::perform)
    val before = robot.heard
    when {
        label.isNullOrBlank() -> failure(robot, open, Unlabelled, resultPath)
        duplicate -> failure(robot, open, Ambiguous, resultPath, "/Group[0]/Row[1]/Button[0]")
        else -> {
            robot.perform(open)
            robot.perform(IntendedInput(Activate, SpokenTarget("Button", "Confirm", "Armed")))
            check(complete && robot.problems.isEmpty())
            check(host.visits == listOf(field, field, field, result, list, list, choice, confirm))
            check(robot.heard == before + listOf("Armed", "Finished"))
        }
    }
    if (!complete) check(host.calls.size == 4 && choice !in host.visits)
    check(before == listOf("Updated", "One result", "Details", "Updated"))
}

private fun reflow() {
    val buttons = listOf("Left", "Right", "Up", "Down", "Zoom in", "Zoom out").map { MergedNode("Button", it) }
    val measurements = buttons.map { TargetSize.Area(30, 24) }
    fun rows(width: Int, large: Boolean, items: List<MergedNode> = buttons): MergedNode {
        val bounds = checkNotNull(TargetSize(1f, large).rows(width, measurements))
        val lines = items.zip(bounds).groupBy({ it.second.top }, { it.first })
        return group("Picture", *lines.values.map { MergedNode("Row", children = it) }.toTypedArray())
    }

    var actions = 0
    for (button in buttons) for (width in listOf(56, 119, 120, 184)) {
        val host = Host(rows(320, false))
        check(host.root.children.size == 1)
        host.order = buttons
        val robot = ScreenReaderRobot(host)
        val target = SpokenTarget("Button", checkNotNull(button.name), group = "Picture")
        var old = host.root
        host.retained = { previous, current ->
            if (current === host.root && (previous === current || previous === old)) host.visits.lastOrNull() else null
        }
        host.onFocus = {
            if (host.visits.size == 1) host.root = rows(width, true)
        }
        robot.perform(IntendedInput(Focus, target))
        val expectedRows = when (width) {
            184 -> 2
            120 -> 3
            else -> 6
        }
        check(host.root.children.size == expectedRows)
        old = host.root
        host.root = rows(320, false)
        host.submit = { node, action -> node === button && action == Activate }
        robot.perform(IntendedInput(Activate, target))
        check(host.visits == buttons.take(buttons.indexOf(button) + 1))
        check(host.calls == listOf(Activate) && robot.problems.isEmpty())
        actions++
    }

    val zoom = IntendedInput(Activate, SpokenTarget("Button", "Zoom out"))
    for (mode in 0..2) {
        val host = Host(rows(320, false))
        host.order = buttons
        host.retained = { _, _ -> if (mode == 0) null else host.visits.lastOrNull() }
        host.onFocus = {
            val changed = buttons.toMutableList()
            if (mode == 1) changed[5] = MergedNode("Button", "Zoom out")
            if (mode == 2) changed[4] = MergedNode("Button", " Zoom  out ")
            host.root = rows(120, true, changed)
        }
        val robot = ScreenReaderRobot(host)
        if (mode == 2) failure(robot, zoom, Ambiguous, "/Row[2]/Button[0]", "/Row[2]/Button[1]")
        else failure(robot, zoom, Changed, "/Row[0]/Button[5]")
        check(host.calls.isEmpty())
    }
    println("Reader reflow: $actions focused activations, 3 rejected changes")
}

private fun readerCompletion() {
    val target = SpokenTarget("Button", "Reading", group = "Settings")
    for (action in listOf(Focus, Activate)) for (replace in listOf(false, true)) {
        val reading = MergedNode("Button", "Reading")
        val sound = MergedNode("Button", "Sound")
        val host = Host(group("Settings", reading, sound))
        val robot = ScreenReaderRobot(host)
        var actual: MergedNode? = null
        host.onFocus = { actual = it }
        host.retained = { _, _ ->
            val observed = actual
            if (observed === reading && host.speech.isEmpty()) {
                host.speech.add("Finished")
                if (replace) {
                    host.root = group("Settings", MergedNode("Button", "Reading"), sound)
                    host.order = host.root.children
                    actual = null
                    observed // read started on the previous publication
                } else {
                    actual = sound
                    actual
                }
            } else observed
        }
        failure(robot, IntendedInput(action, target), Changed, "/Button[0]")
        check(host.calls.isEmpty() && host.visits == listOf(reading))
        host.submit = { node, _ -> node === actual && node === host.order.first() }
        robot.perform(IntendedInput(Activate, target))
        check(host.calls == listOf(Activate) && robot.heard == listOf("Finished"))
    }
    println("Reader completion: 2 focus moves, 2 replaced targets, 0 stale dispatches, 4 fresh activations")
}

fun main() {
    reflow()
    readerCompletion()
    for (label in listOf("Open", null, "", "   ")) route(label)
    route("Open", duplicate = true)

    val a = MergedNode("Button", "Open", "Ready")
    val b = MergedNode("Button", "Open", "Read")
    val screen = group("Page", group("First", a), group("Second", b))
    val host = Host(screen)
    host.order = listOf(b, a)
    val robot = ScreenReaderRobot(host)
    val any = IntendedInput(Activate, SpokenTarget("Button", "Open"))
    failure(robot, any, Ambiguous, "/Group[0]/Button[0]", "/Group[1]/Button[0]")
    robot.perform(open)
    check(host.visits.last() === a)
    robot.perform(IntendedInput(Activate, SpokenTarget("Button", "Open", group = " Second ")))
    check(host.visits.last() === b)

    val path = "/Group[0]/Button[0]"
    host.order = listOf(b)
    failure(robot, open, Unreachable, path)
    host.order = listOf(b, b)
    failure(robot, open, Cycle, path, "/Group[1]/Button[0]")
    host.order = listOf(MergedNode("Button", "Open", "Ready"))
    failure(robot, open, Unreachable, path)
    host.order = listOf(a)
    host.onFocus = {
        host.root = group("Page", group("First", MergedNode("Button", "Open", "Ready")))
        host.speech.add("Replaced")
    }
    failure(robot, open, Changed, path)
    check(robot.heard == listOf("Replaced") && host.calls == listOf(Activate, Activate))

    for (labels in listOf(emptyList(), listOf("View details", " View\u00a0 details "))) {
        val node = MergedNode("Button", "Open", "Ready", customActions = labels)
        val custom = Host(group("Page", node))
        val input = open.copy(action = Custom("View details"))
        failure(ScreenReaderRobot(custom), input, if (labels.isEmpty()) Missing else Ambiguous, "/Button[0]")
        check(custom.calls.isEmpty() && custom.visits.isEmpty())
    }

    val rejected = Host(group("Page", a))
    rejected.submit = { _, _ -> false }
    failure(ScreenReaderRobot(rejected), open, Rejected, "/Button[0]")
    check(rejected.calls == listOf(Activate))
    println("ScreenReaderRobotTest OK • 7 steps, 6 notices, 4 route mutations, 8 more failures, 2 scoped selections")
}
