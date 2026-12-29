package studio.apps.files.doc

import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.SettingsV2
import studio.ui.hub.settings.*
import studio.ui.kit.jvmType
import studio.ui.testkit.robot.*

/** Same source and picker, two display owners. The fixture observes no accessibility focus across roots. */
internal fun liveReflow(path: Path, words: DocWords, labels: PapersA11y.Lexicon, mark: DocWords.Mark) {
    val original = Files.readAllBytes(path)
    val scope = CoroutineScope(Dispatchers.Unconfined)
    val input = MutableStateFlow(ComfortSnapshot(fontScale = .75f, boldText = false))
    val phone = ComfortPort(scope, input)
    val picker = checkNotNull(words.picker)
    val doc = words.page.transcript.fallback
    val type = jvmType()
    val table = TemplateParams("register", Margins(0, 0, 0, 0), FontRole.SANS_SERIF, Numbering.FULL_STOP)
    val stores = mutableListOf<SettingsV2>()
    val samples = mutableListOf<Pair<Float, Boolean>>()
    var root = MergedNode("Page")
    lateinit var node: PapersA11y.Node
    lateinit var control: ReadingComfort.Control<ReaderLine>
    lateinit var mounted: () -> Boolean

    fun attach(width: Int): Job = scope.launch {
        val job = coroutineContext.job
        val host = PaperReadingHost(labels, { error("unexpected speech") }, words)
        val store = SettingsV2(path).also { stores += it }
        val page = ReaderView(store.settingsSample(phone.reported.value, null).fontScale, true).Page(words.page)
        val row = page.lines.last()
        lateinit var entry: ReadingComfort.Entry<ReaderLine>
        row.forEachReadingRun(101, 33, "12:00") { index, run -> if (index == 2) entry = run }
        try {
            store.observeReadingControls(entry, type, width, phone).collect { controls ->
                control = controls.first()
                val plan = control.preview
                val sample = checkNotNull(control.row.sample)
                val comfort = store.readingComfort()
                val templates = TemplateEngine(mapOf("table" to table), TextHeight { slot, scale ->
                    check(scale == sample.fontScale)
                    val time = entry.timestamp.takeIf { slot.part == Part.CELL }
                    val text = ReadingComfort.Entry(slot, slot.text.ifEmpty { " " }, 0, 0, time)
                    comfort.present(text, type, slot.width.toInt(), sample).block.height
                })
                val layout = templates.measure(doc, width * row.runs.size, sample.fontScale)
                check(plan.block.height <= layout.sheets.single().lines.last().height)
                node = host.document(listOf(page), layout, emptyMap()) { job.isActive }.last()
                val target = MergedNode("Row", node.utterances.joinToString(" "),
                    customActions = node.actions.map { it.label })
                root = MergedNode("Page", children = listOf(target))
                val published = root
                mounted = { job.isActive && root === published }
                samples += sample.fontScale to sample.bold
                check(plan.entry === entry && plan.gapMs == 152L && plan.solid)
                val ink = buildString {
                    words.forEachHighlight(plan, mark, mounted) { line, range ->
                        check(line.width <= width && line.text.isNotEmpty())
                        append(line.text.substring(range))
                    }
                }
                check(ink == "echoe\u0301" && picker.preview() === mark)
                val blank = mark.offsets.first + "echo\n".length
                plan.forEachLine { line, start -> if (line.text.isEmpty()) check(start == blank) }
                check(plan.block.lines.count { it.text.isEmpty() } == 1)
            }
        } finally {
            host.close()
        }
    }

    fun retiredProbe(): () -> Unit {
        val old = control
        val visible = mounted
        val actions = node.actions
        return {
            check(!visible() && actions.none { it.invoke() })
            old.row.activate()
            words.forEachHighlight(old.preview, mark, visible) { _, _ -> error("retired display drew ink") }
            check(picker.preview() === mark && stores.all { it.changes.value == 0L })
        }
    }

    try {
        var owner = attach(72)
        val normal = control.preview.block
        var drawn = 0
        words.forEachHighlight(control.preview, mark, mounted) { _, _ ->
            drawn++
            input.value = input.value.copy(boldText = true)
        }
        check(drawn == 1 && control.preview.block != normal)
        val bold = control.preview.block
        input.value = input.value.copy(fontScale = 1f)
        check(control.preview.block.height > bold.height)
        val old = retiredProbe()
        val oldRow = control.preview.entry.source
        val oldRoot = root
        var actual: MergedNode? = null
        var dispatches = 0
        val semantics = object : MergedSemantics {
            override fun merged() = root
            override fun announcements() = emptyList<String>()
            override fun advance(root: MergedNode, after: MergedNode?): MergedNode {
                check(after == null)
                val next = root.children.single()
                actual = next
                if (root === oldRoot) {
                    owner.cancel()
                    actual = null
                    owner = attach(16)
                }
                return next
            }
            override fun dispatch(root: MergedNode, focused: MergedNode?, action: ReaderAction): Boolean {
                if (root !== merged() || actual !== focused || focused !== root.children.single()) return false
                dispatches++
                return node.actions.single { it.label == (action as ReaderAction.Custom).name }.invoke()
            }
        }
        val robot = ScreenReaderRobot(semantics)
        val select = node.actions.single { it.kind == PapersA11y.Action.SELECT }
        val command = IntendedInput(ReaderAction.Custom(select.label), SpokenTarget("Row", oldRoot.children.single().name!!))
        check(runCatching { robot.perform(command) }.exceptionOrNull() is AssertionError)
        check(robot.problems.single().kind == A11yProblem.Kind.Changed && dispatches == 0)
        check(root !== oldRoot && control.preview.entry.source !== oldRow && actual == null)
        check(control.preview.entry.source.source === oldRow.source && words.picker === picker)
        old()
        input.value = input.value.copy(fontScale = .75f, boldText = false)
        old()
        check(samples == listOf(1.5f to false, 1.5f to true, 2f to true, 2f to true, 1.5f to false))
        robot.perform(command)
        check(dispatches == 1 && picker.preview() === mark)
        check(Files.readAllBytes(path).contentEquals(original))
        check(picker.confirm(mark) && !picker.confirm(mark))
        owner.cancel()
        println("ReaderReflow OK • ${samples.size} frames, 2 owners, 1 unknown focus stopped, 1 fresh select, 0 edits")
    } finally {
        scope.cancel()
    }
}
