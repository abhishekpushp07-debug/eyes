package studio.apps.files.doc

import java.nio.file.Files
import studio.apps.files.scan.*
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.*
import studio.script.model.ir.*
import studio.ui.hub.settings.*
import studio.ui.kit.jvmType

/** Compile with the reader in a joint JVM test. Keep the files app out of the hub. */
fun main() {
    val folder = Files.createTempDirectory("offsets")
    val path = folder.resolve("settings")
    try {
        SettingsV2(path).apply {
            set(TextScale, 2f)
            set(LineSpacing, SpacingChoice.Widest)
            set(PlainBubbles, true)
            set(AlwaysShowTime, true)
        }
        val saved = SettingsV2(path)
        val sample = saved.settingsSample(ComfortSnapshot(boldText = true), null)
        val comfort = saved.readingComfort()
        check(sample.bold && sample.fontScale == 2f && comfort.spacing == ReadingComfort.Spacing.Widest)
        val type = jvmType()
        val doc = Document("x", "typed", listOf(Page(listOf(Para(listOf("a", "b")))), Page(listOf(
            Field("AB", "AB"), Row(listOf("xyz", "", "xyz", "e\u0301 A")), Para(listOf("A\n\nB"))
        ))), DocMeta())
        val targets = mutableListOf<LineTarget>()
        val actions = object : LineActions {
            override fun available(target: LineTarget) = setOf(LineAction.MARK_WORDS)
            override fun dispatch(target: LineTarget, action: LineAction) = targets.add(target)
        }
        val original = ScanPage(ScanLines(doc, 2, emptyList()), null, false, actions)
        val viewer = ReaderView(sample.fontScale, false)
        val page = viewer.Page(original)
        val other = viewer.Page(original)
        var runs = 0
        for (width in listOf(14, 72, 240)) for ((index, row) in page.lines.withIndex()) {
            check(row.marginNumber == index + 3 && !page.select(other.lines[index]) && page.select(row))
            val words = row.source.words
            var start = 0
            for (run in row.runs) {
                check(words.startsWith(run.text, start))
                if (run.text.isNotEmpty()) {
                    val entry = ReadingComfort.Entry(row, run.text, 100, 50, "12:00", sourceStart = start)
                    val preview = comfort.present(entry, type, width, sample)
                    check(preview.solid && preview.entry.source === row && preview.spoken == run.text + "\n12:00")
                    var next = start
                    var time = false
                    preview.forEachLine { line, offset ->
                        if (offset < 0) {
                            check(offset == -1)
                            time = true
                        } else {
                            check(!time && offset == next && words.startsWith(line.text, offset))
                            next += line.text.length
                            if (words.getOrNull(next) == '\n') next++
                        }
                    }
                    check(time && next == start + run.text.length)
                    runs++
                }
                start += run.text.length + 1
            }
            check(start == words.length + 1 && original.perform(LineAction.MARK_WORDS))
            check(targets.last() === row.source.target)
        }
        for (invalid in listOf(-1, Int.MAX_VALUE)) {
            check(runCatching { ReadingComfort.Entry(Unit, "a", 0, 0, sourceStart = invalid) }.isFailure)
        }
        println("ReaderOffsets: $runs runs, ${targets.size} original targets, 3 widths, saved 2x, stale rows rejected")
    } finally {
        folder.toFile().deleteRecursively()
    }
}
