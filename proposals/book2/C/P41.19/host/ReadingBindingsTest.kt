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
import kotlinx.coroutines.flow.MutableStateFlow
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
        liveControls(SettingsV2(file), type)
        pairedViews(SettingsV2(file), type)
    } finally {
        Files.deleteIfExists(file)
        Files.delete(folder)
    }
    println("ReadingBindingsTest OK • 7 saved edits, 5 live frames, 6 home controls, page rollback and restart")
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
