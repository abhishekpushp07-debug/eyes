package studio.app.audit

import java.nio.file.Files
import java.nio.file.Path
import studio.platform.a11y.ComfortSnapshot
import studio.ui.hub.fixture
import studio.ui.hub.settings.*
import studio.ui.testkit.audit.*
import studio.ui.testkit.audit.SemanticsRule.*
import studio.ui.testkit.robot.MergedNode

private fun sampledSettings(exceptions: Path) {
    for (opener in Opener.entries) fixture(opener) { home, phone, _, _, _ ->
        phone.value = ComfortSnapshot(fontScale = 2f, screenReader = true)
        val pages = listOf(null, Section.Reading, Section.Sound, Section.Motion, Section.Time, Section.Touch)
        val samples = pages.associateBy { it?.label ?: "Settings" }
        val report = auditSemantics(samples.keys.toList(), exceptions) { name ->
            val page = samples.getValue(name)
            if (page != null) home.view.value.rows.single { it.label == name }.activate()
            val screen = home.view.value
            check(screen.section == page && screen.session.fontScale == 2f)
            val title = MergedNode("Heading", name)
            val controls = screen.rows.map { row ->
                MergedNode("Button", "${row.label}. ${row.effect}", row.value)
            }
            val root = MergedNode("Group", container = true, children = listOf(title) + controls)
            val heading = SemanticsItem(title, false, heading = true, markedHeading = title.role == "Heading")
            val visual = screen.rows.mapIndexed { index, row ->
                SemanticsItem(controls[index], true, row.label, row.value.takeIf { page != null })
            }
            if (page != null) check(home.back(screen))
            SemanticsCapture(root, listOf(heading) + visual, root.children)
        }
        check(report.sceneIds == samples.keys.toList() && report.nodes == 22 && report.exceptions.isEmpty())
        report.assertPassed()
        println("P41.23 $opener sample at 2x | ${report.scenes} settings views, ${report.nodes} nodes, 0 exceptions")
    }
}

private fun challenges() {
    fun scene(items: List<SemanticsItem>): SemanticsCapture {
        val root = MergedNode("Group", container = true, children = items.map { it.node })
        return SemanticsCapture(root, items, root.children)
    }
    fun button(name: String?, state: String? = null) = SemanticsItem(MergedNode("Button", name, state), true)
    fun inspect(snapshot: SemanticsCapture, path: Path? = null) = auditSemantics(listOf("sample"), path) { snapshot }
    fun expect(rule: SemanticsRule, snapshot: SemanticsCapture) {
        val report = inspect(snapshot)
        check(report.violations.map { it.rule } == listOf(rule)) { report.violations }
        check(runCatching { report.assertPassed() }.exceptionOrNull() is IllegalStateException)
    }
    val good = scene(listOf(button("Reading"), button("Contrast", "On").copy(expectedState = "On")))
    inspect(good).assertPassed()
    val unnamed = scene(listOf(button("  ")))
    expect(Name, unnamed)
    expect(InternalName, scene(listOf(button("button_7"))))
    for (name in listOf("photo.png", "Phone Settings.png", "écran.webp")) {
        expect(InternalName, scene(listOf(button(name))))
    }
    expect(InternalName, scene(listOf(button("R42").copy(id = "r42"))))
    expect(Duplicate, scene(listOf(button("Read more"), button(" READ\u00a0 more  "))))
    expect(Label, scene(listOf(button("Listen").copy(visibleLabel = "Sound"))))
    expect(State, scene(listOf(button("Contrast").copy(expectedState = "On"))))
    expect(State, scene(listOf(button("Contrast. On", "On").copy(expectedState = "On"))))
    expect(Heading, scene(listOf(SemanticsItem(MergedNode("Text", "Reading"), false, heading = true))))
    expect(Order, good.copy(traversal = good.traversal.reversed()))
    expect(Order, good.copy(traversal = listOf(MergedNode("Button", "Reading"), good.traversal.last())))
    val left = button("Open")
    val right = button("Open")
    fun group(label: String, item: SemanticsItem) =
        SemanticsItem(MergedNode("Group", label, container = true, children = listOf(item.node)),
            false, focusable = false)
    val a = group("First", left)
    val b = group("Second", right)
    val root = MergedNode("Group", container = true, children = listOf(a.node, b.node))
    inspect(SemanticsCapture(root, listOf(a, left, b, right), listOf(left.node, right.node))).assertPassed()
    fun invalid(check: () -> Unit) {
        require(runCatching(check).exceptionOrNull() is IllegalArgumentException)
    }
    invalid { inspect(good.copy(readingOrder = good.readingOrder.drop(1))) }
    invalid { inspect(scene(listOf(left, left))) }
    invalid { auditSemantics(emptyList()) { good } }
    invalid { auditSemantics(listOf("test", "test")) { good } }
    val file = Files.createTempFile("audit-", ".md")
    try {
        val exception = "sample\tName\tSynthetic test only"
        Files.writeString(file, exception)
        val waived = inspect(unnamed, file)
        check(waived.violations.single().rule == Name && waived.exceptions.size == 1)
        waived.assertPassed()
        val repaired = inspect(good, file)
        check(repaired.stale == setOf("sample" to Name))
        check(runCatching { repaired.assertPassed() }.exceptionOrNull() is IllegalStateException)
        val other = inspect(good.copy(traversal = emptyList()), file)
        check(other.failures.single().rule == Order && other.stale == repaired.stale)
        for (line in listOf("unknown\tName\tWhy", "sample\tInvalid\tWhy", "sample\tName\t ", "sample\tName",
                "$exception\n$exception")) {
            Files.writeString(file, line)
            invalid { inspect(unnamed, file) }
        }
    } finally {
        Files.deleteIfExists(file)
    }
    println("P41.23 7 rules, 14 negative captures, 4 malformed inputs, 5 invalid exceptions, stale waiver rejected")
}

fun main() {
    val exceptions = listOf("a11y-exceptions.md", "src/P41.23/a11y-exceptions.md", "docs/book2/a11y-exceptions.md")
        .map { Path.of(it) }.first { Files.isRegularFile(it) }
    sampledSettings(exceptions)
    challenges()
}
