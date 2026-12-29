package studio.apps.files.doc

import java.nio.file.Files
import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.*
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.ui.hub.settings.*
import studio.ui.kit.jvmType
import studio.ui.phone.pick.WordConfirmation

/** The same directory entry and line are published unchanged, edited, then rolled back. */
fun main() {
    val folder = Files.createTempDirectory("marked")
    val path = folder.resolve("settings")
    try {
        SettingsV2(path).apply {
            set(TextScale, 2f)
            set(LineSpacing, SpacingChoice.Widest)
            set(PlainBubbles, true)
            set(AlwaysShowTime, true)
            set(ReadingPace, PaceChoice.Slow)
        }
        val saved = SettingsV2(path)
        val sample = saved.settingsSample(ComfortSnapshot(boldText = true), null)
        val comfort = saved.readingComfort()
        check(sample.bold && sample.fontScale == 2f && comfort.spacing == ReadingComfort.Spacing.Widest)
        val type = jvmType()
        val templates = TemplateEngine(mapOf("table" to TemplateParams(
            "register", Margins(0, 0, 0, 0), FontRole.SANS_SERIF, Numbering.FULL_STOP
        )), TextHeight { slot, scale ->
            type.text(slot.text.ifEmpty { " " }, slot.width.toInt(), scale, sample.bold).height
        })
        val file = AssetId("directory")
        val item = Target.Line(file, 2)
        val attempt = WordConfirmation.Attempt(1, 0)
        lateinit var live: WordConfirmation.Source
        val sent = mutableListOf<Phrase>()
        val writer = WordConfirmation({ live }) { child, owner, phrase ->
            check(child.attempt === attempt && owner === attempt)
            sent.add(phrase)
        }
        val other = object : LineActions {
            override fun available(target: LineTarget) = emptySet<LineAction>()
            override fun dispatch(target: LineTarget, action: LineAction) = error("unexpected action")
        }
        val labels = PapersA11y.Lexicon("blank", "different hand", { "$it more" }) { it.name }
        var previous: ReadingComfort.Presentation<ReaderLine>? = null
        var previousMark: DocWords.Mark? = null
        var stale: () -> Unit = {}
        var plans = 0
        val versions = listOf("echo", "echo", "edited", "echo")
        for ((version, token) in versions.withIndex()) {
            val multiline = version >= 2
            val cell = if (multiline) "$token\n\ne\u0301" else "$token e\u0301"
            val cells = listOf(cell, "", cell, "😀 tail")
            val doc = Document("doc", "table", listOf(Page(listOf(
                Row(listOf("A", "B", "C", "D")), Row(cells)
            ))), DocMeta())
            val transcript = ScanLines(doc, 1, emptyList())
            val line = transcript.lines.last()
            live = WordConfirmation.Source(attempt, item, line.words)
            val words = DocWords(file, transcript, null, false, other, writer,
                { if (it == line.target) live else null },
                { text -> Regex("\\S+").findAll(text).map { it.range }.toList() },
                { error("implicit save") })
            val host = PaperReadingHost(labels, { error("unexpected speech") }, words)
            val page = ReaderView(sample.fontScale, true).Page(words.page)
            val row = page.lines.last()
            val source = live
            fun read(width: Int) = host.document(listOf(page),
                templates.measure(doc, width * cells.size, sample.fontScale), emptyMap()) { live === source }.last()
            fun PapersA11y.Node.pick() = actions.single { it.kind == PapersA11y.Action.MARK_WORDS }.invoke()
            var node = read(240)
            check(node.pick())
            val picker = checkNotNull(words.picker)
            picker.state.tap(4)
            picker.state.tap(2)
            val mark = checkNotNull(picker.preview())
            check(mark.words == "$cell\t😀" && mark.offsets.first == cell.length + 2)
            stale()
            val old = previous
            if (old != null) words.forEachHighlight(old, mark) { _, _ -> error("retired row") }
            for (width in listOf(240, 16, 72, 240)) {
                val restored = SettingsV2(path)
                val settings = restored.settingsSample(ComfortSnapshot(boldText = true), null)
                val reading = restored.readingComfort()
                check(settings == sample && reading == comfort)
                val before = node
                node = read(width)
                check(!before.pick() && picker.preview() === mark)
                check(node.utterances == listOf("A", cell, "B", "blank", "C", cell, "D", "😀 tail"))
                row.forEachReadingRun(101, 33, "12:00") { index, entry ->
                    val plan = reading.present(entry, type, width, settings)
                    check(plan.gapMs == 152L && plan.solid && plan.spoken == cells[index] + "\n12:00")
                    val parts = mutableListOf<String>()
                    words.forEachHighlight(plan, mark) { wrapped, range ->
                        check(wrapped.width <= width && wrapped.baseline + wrapped.descent <= plan.block.height)
                        check(!range.isEmpty() && wrapped.text.isNotEmpty())
                        parts.add(wrapped.text.substring(range))
                    }
                    val expected = when (index) {
                        2 -> cell.replace("\n", "")
                        3 -> "😀"
                        else -> ""
                    }
                    check(parts.joinToString("") == expected)
                    if (index == 2) {
                        if (width == 16) check(parts.size > 2)
                        if (multiline) {
                            val gap = mark.offsets.first + token.length + 1
                            val blank = plan.block.lines.single { it.text.isEmpty() }
                            plan.forEachLine { wrapped, offset ->
                                if (wrapped === blank) check(offset == gap)
                                if (wrapped.text == "e\u0301") check(offset == gap + 1)
                            }
                            check(parts.last() == "e\u0301")
                        }
                        previousMark?.let { words.forEachHighlight(plan, it) { _, _ -> error("retired mark") } }
                        previous = plan
                    }
                    plans++
                }
                check(restored.changes.value == 0L && picker.preview() === mark)
            }
            check(sent.isEmpty() && writer.outstanding == null && picker.preview() === mark)
            if (version == 0) {
                val narrow = comfort.present(checkNotNull(previous).entry, type, 16, sample)
                var calls = 0
                words.forEachHighlight(narrow, mark) { _, _ ->
                    calls++
                    picker.state.tap(0)
                }
                check(calls == 1 && picker.preview() !== mark)
            }
            previousMark = mark
            stale = {
                check(!node.pick() && !picker.confirm(mark) && !picker.save(mark))
                host.close()
            }
            if (version == versions.lastIndex) {
                host.close()
                check(!node.pick())
                for (end in listOf(mark.words.indexOf('\u0301'), mark.words.lastIndex)) {
                    val cut = mark.offsets.first until mark.offsets.first + end
                    check(!words.reopen(mark.copy(offsets = cut, words = mark.words.take(end))))
                    check(picker.preview() === mark)
                }
                liveReflow(path, words, labels, mark)
                check(sent == listOf(Phrase(item, "echo\n\ne\u0301\t😀")))
                val child = checkNotNull(writer.outstanding)
                check(writer.terminal(child, true) && writer.acknowledge(child, true))
            }
        }
        check(saved.changes.value == 0L)
        println("ReaderSelection OK • ${versions.size} publications, $plans plans, 3 widths, 1 confirmed phrase")
    } finally {
        folder.toFile().deleteRecursively()
    }
}
