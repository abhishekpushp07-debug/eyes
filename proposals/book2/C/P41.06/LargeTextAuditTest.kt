package studio.app.audit

import java.nio.file.Files
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.TextScale
import studio.ui.hub.fixture
import studio.ui.hub.settings.Opener
import studio.ui.hub.settings.Section
import studio.ui.kit.jvmType
import studio.ui.kit.type.Block
import studio.ui.testkit.audit.*

private val small = AuditPhone(320, 568, 1f)

private fun stack(phone: AuditPhone, scale: Float, blocks: List<Pair<Block, Boolean>>): AuditLayout {
    var top = 0
    val nodes = blocks.mapIndexed { index, (block, clickable) ->
        val clipped = block.lines.any {
            it.x < 0 || it.x + it.width > block.width ||
                it.baseline < it.ascent || it.baseline + it.descent > block.height
        }
        val bottom = top + block.height + 24
        val node = LargeTextNode("row$index", 24, top, 24 + block.width, bottom, clickable, clipped)
        top = bottom
        node
    }
    return AuditLayout(phone, scale, maxOf(0, top - phone.height), nodes.last { it.clickable }.id, nodes)
}

private fun regressions() {
    val phone = AuditPhone(640, 1136, 2f)
    val first = LargeTextNode("first", 0, 0, 96, 96, true, false)
    val next = first.copy(id = "next", left = 96, right = 192)
    val photo = LargeTextNode("photo", 0, 96, 900, 600, horizontal = HorizontalScroll.PicturePan)
    val primary = first.copy(id = "primary", top = 1100, bottom = 1196)
    val base = AuditLayout(phone, 2f, 60, primary.id, listOf(first, next, photo, primary))
    fun run(layout: AuditLayout) = auditLargeText(listOf("test"), phone) { _, _, _ -> layout }
    fun reject(layout: AuditLayout, issue: String) {
        val report = run(layout)
        check(issue in report.violations.getValue("test"))
        check(runCatching { report.assertPassed() }.exceptionOrNull() is IllegalStateException)
    }
    fun changed(node: LargeTextNode) = base.copy(nodes = base.nodes.map { if (it.id == node.id) node else it })

    run(base).assertPassed()
    val label = LargeTextNode("label", 0, 96, 100, 1196, visualOverflow = false)
    run(base.copy(nodes = base.nodes + label)).assertPassed()
    for (clipped in listOf(label.copy(bottom = 1197), label.copy(top = -1), label.copy(right = 0),
        label.copy(bottom = 96))) {
        reject(base.copy(nodes = base.nodes + clipped), "label text outside scroll range")
    }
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
        check(waived.exceptions.size == 1 && waived.violations.getValue("sample") ==
            listOf("primary text outside scroll range", unreachable))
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

fun main() = fixture(Opener.Hub) { home, phone, store, applied, _ ->
    val type = jvmType()
    val pages = listOf(Section.Reading, Section.Sound, Section.Motion, Section.Time, Section.Touch)
    val ids = listOf("Choices", "Home") + pages.map { it.name }
    fun press(label: String) = home.view.value.rows.single { it.label == label }.activate()
    press(Section.Reading.label)
    check(applied.last().fontScale == 1f)
    press("Text size")
    check(store.get(TextScale) == 1.25f && applied.last().fontScale == 1.25f)
    phone.value = ComfortSnapshot(fontScale = 1.6f)
    check(applied.last().fontScale == 2f && !applied.last().bold)
    home.back()

    for (size in listOf(small, small.copy(width = 224))) {
        val seen = mutableListOf<String>()
        val report = auditLargeText(ids, size) { scene, viewport, scale ->
            seen += scene
            check(viewport == size && scale == 2f)
            val width = viewport.width - 48
            val page = pages.singleOrNull { it.name == scene }
            if (page != null) press(page.label)
            fun capture(): AuditLayout {
                val screen = home.view.value
                val (current, bold) = screen.session
                check(screen.session == applied.last() && screen.section == page && screen.rows.isNotEmpty())
                if (scene == "Choices") {
                    return stack(viewport, current, listOf(
                        type.text("Pinned sample\nABCDEFGHIJKL", minOf(192, width), current, bold) to false,
                        type.bubble("Sample preview text for a narrow display", 160, width, current, bold) to false,
                        type.row("Next action", "Choose option", width, current, bold) to true,
                        type.row("Other action", "Second option", width, current, bold) to true
                    ))
                }
                val blocks = screen.rows.flatMap { row ->
                    check(row.sample == null || row.sample == screen.session)
                    val header = type.row(row.label, row.value, width, current, bold)
                    val label = listOfNotNull(row.effect, row.source, row.sample?.let { "Aa 123" }).joinToString("\n")
                    val detail = type.text(label, width, current, bold)
                    check(row.spoken.contains(row.effect) && row.spoken.contains(row.value))
                    listOf(header to true, detail to false)
                }
                return stack(viewport, current, blocks)
            }
            phone.value = ComfortSnapshot()
            val before = capture()
            check(before.fontScale == 1.25f && !applied.last().bold)
            phone.value = ComfortSnapshot(fontScale = scale, boldText = true)
            val after = capture()
            check(after.fontScale == scale && applied.last().bold && after.nodes.last().bottom > before.nodes.last().bottom)
            if (scene == "Home") check(after.maxScrollY > 0)
            if (page != null) home.back()
            after
        }
        report.assertPassed()
        check(seen == ids && report.sceneIds == ids && report.scenes == ids.size && report.exceptions.isEmpty())
        println("P41.06 synthetic | ${size.width} px, ${report.scenes} scenes, 0 exceptions, " +
            "${report.assertions} assertions after live scale and bold changes")
    }
    check(store.get(TextScale) == 1.25f)
    regressions()
    println("P41.06 synthetic | scroll boundaries, exception, mutation and negative controls passed")
}
