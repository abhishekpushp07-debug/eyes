package studio.app.audit

import java.nio.file.Files
import studio.platform.a11y.ComfortSnapshot
import studio.ui.hub.fixture
import studio.ui.hub.settings.Opener
import studio.ui.hub.settings.Section
import studio.ui.kit.jvmType
import studio.ui.kit.type.Block
import studio.ui.testkit.audit.*

private val small = AuditPhone(320, 568, 1f)

private fun stack(phone: AuditPhone, scale: Float, blocks: List<Block>, firstControl: Int = 0): AuditLayout {
    var top = 0
    val nodes = blocks.mapIndexed { index, block ->
        val clipped = block.lines.any {
            it.x < 0 || it.x + it.width > block.width ||
                it.baseline < it.ascent || it.baseline + it.descent > block.height
        }
        val bottom = top + block.height + 24
        val node = AuditNode("row$index", 24, top, 24 + block.width, bottom, index >= firstControl, clipped)
        top = bottom
        node
    }
    return AuditLayout(phone, scale, maxOf(0, top - phone.height), nodes.last().id, nodes)
}

private fun regressions() {
    val phone = AuditPhone(640, 1136, 2f)
    val first = AuditNode("first", 0, 0, 96, 96, true, false)
    val next = first.copy(id = "next", left = 96, right = 192)
    val photo = AuditNode("photo", 0, 96, 900, 600, horizontal = HorizontalScroll.PicturePan)
    val primary = first.copy(id = "primary", top = 1100, bottom = 1196)
    val base = AuditLayout(phone, 2f, 60, primary.id, listOf(first, next, photo, primary))
    fun run(layout: AuditLayout) = auditLargeText(listOf("test"), phone) { _, _, _ -> layout }
    fun reject(layout: AuditLayout, issue: String) {
        val report = run(layout)
        check(issue in report.violations.getValue("test"))
        check(runCatching { report.assertPassed() }.exceptionOrNull() is IllegalStateException)
    }
    fun changed(node: AuditNode) = base.copy(nodes = base.nodes.map { if (it.id == node.id) node else it })

    run(base).assertPassed()
    reject(changed(first.copy(visualOverflow = true)), "first text overflow")
    reject(changed(first.copy(right = 95)), "first width below 48 dp")
    reject(changed(first.copy(bottom = 95)), "first height below 48 dp")
    reject(changed(next.copy(left = 95)), "next overlaps first")
    reject(changed(photo.copy(horizontal = HorizontalScroll.None)), "photo horizontal scroll")
    reject(changed(first.copy(horizontal = HorizontalScroll.Required)), "first horizontal scroll")
    reject(changed(first.copy(horizontal = HorizontalScroll.PicturePan)), "first horizontal scroll")
    val unreachable = "primary unreachable by vertical scrolling"
    reject(base.copy(maxScrollY = 59), unreachable)
    reject(changed(primary.copy(clickable = false)), unreachable)
    reject(changed(primary.copy(left = -1)), unreachable)
    reject(changed(primary.copy(top = 59)), unreachable)
    check(runCatching { run(base.copy(fontScale = 1f)) }.isFailure)
    check(runCatching { run(base.copy(phone = small)) }.isFailure)
    check(runCatching { run(base.copy(nodes = base.nodes + first)) }.isFailure)
    for (ids in listOf(emptyList(), listOf("x", "x"))) {
        check(runCatching { auditLargeText(ids, phone) { _, _, _ -> base } }.isFailure)
    }
    val registry = mutableListOf("first", "second")
    val rendered = mutableListOf<String>()
    val snapshot = auditLargeText(registry, phone) { id, _, _ ->
        rendered += id
        if (id == "first") registry[1] = "replacement" else registry.clear()
        base
    }
    check(rendered == listOf("first", "second") && snapshot.sceneIds == rendered && snapshot.scenes == 2)
    check(runCatching { (snapshot.sceneIds as MutableList).clear() }.isFailure)
    val file = Files.createTempFile("audit", ".tsv")
    try {
        fun withException(text: String, ids: List<String> = listOf("sample")): LargeTextAudit {
            Files.writeString(file, text)
            return auditLargeText(ids, phone, file) { _, _, _ -> base.copy(maxScrollY = 59) }
        }
        val entry = "sample\tSynthetic negative control"
        val waived = withException(entry)
        waived.assertPassed()
        check(waived.exceptions.size == 1 && waived.violations.getValue("sample") == listOf(unreachable))
        val partial = withException(entry, listOf("sample", "another"))
        check(runCatching { (partial.exceptions as MutableMap)["another"] = "bypass" }.isFailure)
        check(runCatching { (partial.violations as MutableMap).clear() }.isFailure)
        check(runCatching { (partial.violations.getValue("another") as MutableList).clear() }.isFailure)
        check(runCatching { partial.assertPassed() }.isFailure)
        for (bad in listOf("sample", "sample\t   ", "absent\treason", "$entry\n$entry")) {
            check(runCatching { withException(bad) }.exceptionOrNull() is IllegalArgumentException)
        }
    } finally {
        Files.deleteIfExists(file)
    }
}

fun main() = fixture(Opener.Hub) { home, phone, _, _, _ ->
    val type = jvmType()
    val pages = listOf(Section.Reading, Section.Sound, Section.Motion, Section.Time, Section.Touch)
    val ids = listOf("Choices", "Home") + pages.map { it.name }
    val seen = mutableListOf<String>()
    val report = auditLargeText(ids, small) { scene, viewport, scale ->
        seen += scene
        check(viewport == small && scale == 2f)
        val width = viewport.width - 48
        if (scene == "Choices") {
            stack(viewport, scale, listOf(
                type.text("Pinned sample\nABCDEFGHIJKL", 192, scale, true),
                type.bubble("Sample preview text for a narrow display", 160, width, scale),
                type.row("Next action", "Choose option", width, scale),
                type.row("Other action", "Second option", width, scale)
            ), firstControl = 2)
        } else {
            phone.value = ComfortSnapshot(fontScale = scale, boldText = true)
            val page = pages.singleOrNull { it.name == scene }
            if (page != null) home.view.value.rows.single { it.label == page.label }.activate()
            val screen = home.view.value
            check(screen.section == page && screen.rows.isNotEmpty())
            val blocks = screen.rows.map { row ->
                val label = listOfNotNull(row.label, row.effect, row.value, row.source,
                    row.sample?.let { "Aa 123" }).joinToString("\n")
                type.text(label, width, screen.session.fontScale, screen.session.bold)
            }
            if (page != null) home.back()
            stack(viewport, screen.session.fontScale, blocks).also {
                if (page == null) check(it.maxScrollY > 0)
            }
        }
    }
    report.assertPassed()
    check(seen == ids && report.sceneIds == ids && report.scenes == ids.size && report.exceptions.isEmpty())
    regressions()
    println("P41.06 synthetic | ${report.scenes} scenes, ${report.exceptions.size} exceptions, " +
        "${report.assertions} assertions | separate negative and exception checks passed")
}
