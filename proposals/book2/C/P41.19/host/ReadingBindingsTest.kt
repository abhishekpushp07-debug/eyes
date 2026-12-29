package studio.ui.hub

import java.nio.file.Files
import studio.platform.a11y.ComfortSnapshot
import studio.platform.a11y.effective
import studio.platform.settings.*
import studio.ui.hub.settings.ReadingComfort
import studio.ui.hub.settings.ReadingComfort.*
import studio.ui.hub.settings.SettingsSample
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
    } finally {
        Files.deleteIfExists(file)
        Files.delete(folder)
    }
    println("ReadingBindingsTest OK • 7 saved edits, reopened type, contrast and 5 live frames")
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
