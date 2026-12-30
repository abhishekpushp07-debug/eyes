package studio.ui.hub

import java.nio.file.Files
import studio.platform.a11y.ComfortSnapshot
import studio.platform.a11y.effective
import studio.platform.settings.*
import studio.ui.hub.settings.ReadingComfort
import studio.ui.hub.settings.ReadingComfort.*
import studio.ui.hub.settings.SettingsSample
import studio.ui.hub.settings.SettingsHome
import studio.ui.hub.settings.Opener
import studio.ui.hub.settings.readingComfort
import studio.ui.hub.settings.readingControls
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import studio.ui.kit.jvmType
import studio.platform.a11y.ComfortPort
import studio.ui.hub.settings.observeReadingControls
import studio.ui.kit.type.Line
import studio.ui.kit.type.ScaledType
import studio.ui.kit.type.fontScale

fun main() {
    val type = ScaledType { text, width, scale, bold ->
        val size = (scale * if (bold) 9 else 8).toInt()
        text.chunked(width / size).ifEmpty { listOf("") }.map { Line(it, it.length * size, size, 2) }
    }
    val folder = Files.createTempDirectory("reading")
    val file = folder.resolve("settings")
    val phone = ComfortSnapshot(fontScale = 1.25f, boldText = true)
    fun reopen(): SettingsSample {
        val store = SettingsV2(file)
        fun on(pref: Preference) = phone.effective(pref, store.get(pref))
        return SettingsSample(fontScale(phone.fontScale!!, store.get(TextScale)), on(BoldText),
            on(HighContrast), on(Captions), on(ReduceMotion), on(TwoPress))
    }
    val entry = Entry(Any(), "Sample line\nSecond line", 301, 80, "12:30")
    val fresh = reopen()
    val saved: SettingsSample
    try {
        check(fresh.bold && fresh.fontScale == 1.25f)
        val store = SettingsV2(file)
        store.set(BoldText, Follow.Off)
        store.set(TextScale, 1.75f)
        store.set(HighContrast, Follow.On)
        saved = reopen()
        check(!saved.bold && saved.contrast && saved.fontScale == 2f)
        check(store.readingComfort() == ReadingComfort())
        val held = store.readingControls(entry, type, 220, saved)
        for ((i, times) in listOf(3, 1, 1, 2).withIndex()) repeat(times) { held[i].row.activate() }
        check(store.changes.value == 10L)
        val expected = ReadingComfort(Spacing.Widest, true, true, Pace.Slow)
        val reopened = SettingsV2(file)
        check(reopened.readingComfort() == expected)
        val rows = reopened.readingControls(entry, type, 220, reopen())
        check(rows.map { it.row.value } == listOf("Widest", "On", "On", "Slow"))
        for (control in rows) {
            check(control.row.value in control.row.spoken && control.row.label in control.row.spoken)
            check(control.preview == expected.present(entry, type, 220, saved))
        }
        rows[1].row.activate()
        val off = SettingsV2(file)
        check(off.readingComfort() == expected.copy(plain = false))
        check(off.readingControls(entry, type, 220, saved).all { it.preview.solid })
        off.set(HighContrast, Follow.Off)
        check(SettingsV2(file).readingControls(entry, type, 220, reopen()).none { it.preview.solid })
        Files.delete(file)
        replacedControls(file)
        Files.delete(file)
        queuedDisplay(file)
        Files.delete(file)
        liveControls(SettingsV2(file), type)
        pairedViews(SettingsV2(file), type)
        restoredReading(file)
    } finally {
        Files.deleteIfExists(file)
        Files.delete(folder)
    }
    println("ReadingBindingsTest OK • 7 saved edits, 5 live frames, 6 home controls, page rollback and restart")
}

private fun queuedDisplay(file: java.nio.file.Path) = runBlocking {
    var beforeWrite: (() -> Unit)? = null
    val store = SettingsV2(file) { index -> if (index == 0) beforeWrite?.invoke() }
    store.set(LineSpacing, SpacingChoice.Widest)
    store.set(PlainBubbles, true)
    store.set(ReadingPace, PaceChoice.Slow)
    val reports = MutableStateFlow(ComfortSnapshot(fontScale = 1f))
    val sensor = CoroutineScope(Dispatchers.Unconfined)
    val phone = ComfortPort(sensor, reports)
    val frames = Channel<List<Control<Any>>>(Channel.UNLIMITED)
    val entry = Entry(Any(), "Sample text", 21, 7, "12:00")
    fun display(density: Int, title: TitleId? = null) = launch {
        val type = ScaledType { text, width, scale, bold ->
            val size = (density * scale * if (bold) 9 else 8).toInt()
            text.chunked(width / size).map { Line(it, it.length * size, size, density) }
        }
        store.observeReadingControls(entry, type, 120, phone, title).collect { frames.send(it) }
    }
    suspend fun frame() = withTimeout(5_000) { frames.receive() }
    try {
        val first = display(1)
        val small = frame()
        check(small.first().preview.block.lines.size == 1)
        val before = Files.readAllBytes(file)
        reports.value = ComfortSnapshot(fontScale = 2f, boldText = true, screenReader = true)
        check(phone.reported.value == reports.value)
        small.forEach { it.row.activate() }
        check(store.changes.value == 3L && Files.readAllBytes(file).contentEquals(before))
        val large = frame()
        check(large.first().preview.block.lines.size == 2)
        large[2].row.activate()
        large.forEach { it.row.activate() }
        check(store.changes.value == 4L)
        val timed = frame()
        first.cancelAndJoin()
        val saved = Files.readAllBytes(file)
        val second = display(2)
        val dense = frame()
        timed.forEach { it.row.activate() }
        check(store.changes.value == 4L && Files.readAllBytes(file).contentEquals(saved))
        val preview = dense.first().preview
        val sample = SettingsSample(2f, true, false, false, false, true)
        check(dense.all { it.preview === preview && it.row.sample == sample })
        check(preview.block.lines.size == 6 && preview.block.lines.all { it.width <= 120 })
        check(preview.entry === entry && preview.solid && preview.gapMs == 32L)
        check(preview.spoken == "Sample text\n12:00" && preview.spoken == timed.first().preview.spoken)
        val offsets = mutableListOf<Int>()
        preview.forEachLine { _, offset -> offsets += offset }
        check(offsets == listOf(0, 3, 6, 9, -1, -1))
        check(SettingsV2(file).readingComfort() == ReadingComfort(Spacing.Widest, true, true, Pace.Slow))
        second.cancelAndJoin()
        println("Queued display OK • 2 densities, 12 stale actions rejected, 1 edit saved")

        val a = TitleId("first")
        val b = TitleId("second")
        store.set(Captions, Follow.On, a)
        val firstTitle = display(1, a)
        val old = frame()
        check(old.all { it.row.sample == sample.copy(captions = true) })
        store.set(Captions, Follow.Off, b)
        val checkpoint = Files.readAllBytes(file)
        val revision = store.changes.value
        val failure = java.io.IOException("Interrupted save")
        beforeWrite = {
            beforeWrite = null
            old[1].row.activate()
            throw failure
        }
        check(runCatching { old[2].row.activate() }.exceptionOrNull() === failure)
        check(store.changes.value == revision && Files.readAllBytes(file).contentEquals(checkpoint))
        old[2].row.activate()
        check(!store.get(AlwaysShowTime))
        store.set(AlwaysShowTime, true)
        old.forEach { it.row.activate() }
        check(store.changes.value == revision + 2 && Files.readAllBytes(file).contentEquals(checkpoint))
        val restored = frame()
        check(restored !== old && restored.first().preview == old.first().preview)
        firstTitle.cancelAndJoin()

        val secondTitle = display(2, b)
        val away = frame()
        check(away.all { it.row.sample == sample && it.preview == preview })
        away[0].row.activate()
        secondTitle.cancelAndJoin()
        val returned = display(1, a)
        val current = frame()
        for (retired in listOf(old, restored, away)) retired.forEach { it.row.activate() }
        check(store.changes.value == revision + 3)
        check(current.all { it.row.sample == sample.copy(captions = true) && it.row.preview === it.preview })
        check(current.first().preview.block.lines.size == 3 && current.first().preview.spoken == preview.spoken)
        check(current[0].row.value == "Standard" && current[0].row.value in current[0].row.spoken)
        current[1].row.activate()
        check(frame().none { it.preview.solid })
        check(store.changes.value == revision + 4)
        val reopened = SettingsV2(file)
        check(reopened.get(Captions, a) == Follow.On && reopened.get(Captions, b) == Follow.Off)
        check(reopened.readingComfort() == ReadingComfort(alwaysTime = true, pace = Pace.Slow))
        returned.cancelAndJoin()
        println("Title return OK • failed save retried, undo before redraw, 2 overrides, 2 densities")
    } finally {
        sensor.cancel()
    }
}

private fun replacedControls(file: java.nio.file.Path) {
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val store = SettingsV2(file)
        val input = MutableStateFlow(ComfortSnapshot())
        val phone = ComfortPort(scope, input)
        val entry = Entry(Any(), "Sample", 21, 7, "12:00")
        val type = ScaledType { text, _, _, _ ->
            if (store.changes.value == 0L) store.set(PlainBubbles, true)
            listOf(Line(text, text.length, 8, 2))
        }
        val frames = mutableListOf<List<Control<Any>>>()
        scope.launch {
            store.observeReadingControls(entry, type, 110, phone).collect { frames.add(it) }
        }
        check(frames.single().all { it.preview.solid })
        val saved = Files.readAllBytes(file)
        input.value = ComfortSnapshot(fontScale = 2f)
        input.value = ComfortSnapshot()
        check(frames.map { it.first().row.sample!!.fontScale } == listOf(1f, 2f, 1f))
        for (rows in frames.take(2)) rows.forEach { it.row.activate() }
        check(store.changes.value == 1L && Files.readAllBytes(file).contentEquals(saved))
        val visible = frames.last()
        visible[2].row.activate()
        check(frames.size == 4 && frames.last().all { it.preview.spoken == "Sample\n12:00" })
        visible.forEach { it.row.activate() }
        check(store.changes.value == 2L)
        check(SettingsV2(file).readingComfort() == ReadingComfort(plain = true, alwaysTime = true))
        println("Replaced controls OK • 4 frames, 12 stale taps ignored, 1 current edit saved")
    } finally {
        scope.cancel()
    }
}

private fun liveControls(store: SettingsV2, type: ScaledType) {
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val title = TitleId("sample")
        val input = MutableStateFlow(ComfortSnapshot(captions = true))
        val phone = ComfortPort(scope, input)
        val entry = Entry(Any(), "Sample  text\n\nNext line", 21, 7, "12:00")
        val frames = mutableListOf<List<Control<Any>>>()
        store.set(Captions, Follow.Off, title)
        val owner = scope.launch {
            store.observeReadingControls(entry, type, 110, phone, title).collect { frames.add(it) }
        }
        fun row(index: Int = 0) = frames.last()[index]
        check(frames.size == 1 && !row().row.sample!!.captions && row().preview.spoken == entry.text)
        store.set(Captions, Follow.On, TitleId("other"))
        check(frames.size == 1)
        input.value = ComfortSnapshot(fontScale = 2f, boldText = true, contrast = 1f, captions = true)
        check(row().row.sample == SettingsSample(2f, true, true, false, false, false))
        check(row().preview.solid && row().preview.block.height > frames.first().first().preview.block.height)
        row(2).row.activate()
        check(row().preview.spoken == "${entry.text}\n12:00" && row().preview.entry === entry)
        check(row().preview.block.lines.count { it.text.isEmpty() } == 1)
        store.inherit(Captions, title)
        check(row().row.sample!!.captions)
        store.set(ReadingPace, PaceChoice.Slow)
        check(row().preview.gapMs == 32L && frames.size == 5)
        owner.cancel()
        store.set(ReadingPace, PaceChoice.Normal)
        check(frames.size == 5)
    } finally {
        scope.cancel()
    }
}

private fun pairedViews(store: SettingsV2, type: ScaledType) {
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val title = TitleId("second")
        val input = MutableStateFlow(ComfortSnapshot(fontScale = 1.5f, captions = true, boldText = true))
        val phone = ComfortPort(scope, input)
        val first = Entry(Any(), "First  line\n\nNext", 21, 7, "12:00")
        val second = first.copy(source = Any(), text = "Other page")
        store.set(Captions, Follow.Off, title)
        store.set(HighContrast, Follow.Off)
        store.set(TwoPress, Follow.Off)
        val applied = mutableListOf<SettingsSample>()
        val home = SettingsHome(scope, store, phone, title, Opener.Shade, MutableStateFlow(emptyMap()),
            { applied += it }, { error("Replaced") }) { sample ->
            readingControls(first, type, 110, sample).map { it.row }
        }
        fun rows() = home.view.value.rows
        fun press(label: String) = rows().single { it.label == label }.activate()
        press("Reading")
        check(rows().map { it.label } == listOf("Text size", "Bold text", "Line spacing",
            "Plain bubbles", "Always show time", "Reading pace"))
        lateinit var observed: List<Control<Any>>
        fun read(page: Entry<Any>) = scope.launch {
            store.observeReadingControls(page, type, 110, phone, title).collect { observed = it }
        }
        fun agree(page: Entry<Any>) {
            for ((i, control) in observed.withIndex()) {
                val preview = control.preview
                check(preview.entry === page && preview.entry.source === page.source)
                check(control.row.sample == applied.last() && control.row.preview === preview)
                check(preview.block.lines.joinToString("") { it.text } == preview.spoken.replace("\n", ""))
                if (page === first) check(rows()[i + 2].preview == preview)
            }
        }
        val reader = read(first)
        agree(first)
        check(applied.last() == SettingsSample(1.5f, true, false, false, false, false))
        press("Text size")
        press("Reading pace")
        press("Always show time")
        input.value = input.value.copy(contrast = 1f, screenReader = true, fontScale = 1.8f)
        check(applied.last() == SettingsSample(2f, true, true, false, false, true))
        agree(first)
        val stale = observed.last().row
        reader.cancel()
        val replacement = read(second)
        val revision = store.changes.value
        stale.activate()
        check(store.changes.value == revision)
        agree(second)
        replacement.cancel()
        val rolledBack = read(first)
        stale.activate()
        check(store.changes.value == revision)
        agree(first)
        rolledBack.cancel()
        read(first)
        observed.last().row.activate()
        agree(first)
        check(store.changes.value == revision + 1 && store.get(ReadingPace) == PaceChoice.Slow)
        check(observed.last().preview.gapMs == 32L)
        val retired = rows()
        scope.cancel()
        retired.forEach { it.activate() }
        observed.forEach { it.row.activate() }
        home.back()
        check(store.changes.value == revision + 1 && rows() === retired)
    } finally {
        scope.cancel()
    }
}

private fun restoredReading(file: java.nio.file.Path) = runBlocking {
    SettingsV2(file).apply {
        set(LineSpacing, SpacingChoice.Widest)
        set(PlainBubbles, true)
        set(AlwaysShowTime, true)
        set(ReadingPace, PaceChoice.Slow)
        set(TextScale, 1.5f)
        set(BoldText, Follow.System)
    }
    val type = jvmType()
    val store = SettingsV2(file)
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val input = MutableStateFlow(ComfortSnapshot(fontScale = 1.5f, boldText = true))
        val phone = ComfortPort(scope, input)
        val cluster = "W\u0301"
        val text = "\n$cluster\n\n\uD83D\uDE00  Next\n"
        var plans = 0
        for (surface in listOf("Conversation", "Caption", "Reader", "Notebook")) {
            val target = surface to 8_399L
            val entry = Entry(target, text, 301, 80, "12:30 PM")
            for (width in listOf(180, 16, 96)) {
                input.value = input.value.copy(boldText = width != 96)
                val controls = store.observeReadingControls(entry, type, width, phone).first()
                val preview = controls.first().preview
                check(controls.all { it.preview === preview })
                val sample = controls.first().row.sample!!
                check(sample.fontScale == 2f && sample.bold == (width != 96))
                check(preview.entry.source === target && target.second == 8_399L && preview.gapMs == 452L)
                check(preview.spoken == "$text\n12:30 PM" && preview.solid)
                val visible = StringBuilder()
                val clock = StringBuilder()
                var previousBottom = -1
                preview.forEachLine { line, start ->
                    check(line.baseline - line.ascent > previousBottom && line.width <= width)
                    previousBottom = line.baseline + line.descent
                    if (start < 0) clock.append(line.text) else {
                        check(clock.isEmpty() && text.startsWith(line.text, start))
                        if (line.text.isEmpty()) check(start in listOf(0, 4, text.length))
                        if (start == 1 && width == 16) check(line.text == cluster && line.drawScale < 1f)
                        visible.append(line.text)
                    }
                }
                check(visible.toString() == text.replace("\n", "") && clock.toString() == entry.timestamp)
                if (width == 16) check(preview.block.lines.count { it.drawScale < 1f } >= 2)
                plans++
            }
        }
        check(store.changes.value == 0L)
        println("Restored reading OK • $plans plans, 4 surfaces, 3 widths, fitted clusters and source offsets")
    } finally {
        scope.cancel()
    }
}
