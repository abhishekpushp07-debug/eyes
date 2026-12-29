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
import studio.ui.kit.jvmType
import studio.ui.kit.type.fontScale

private data class Source(val surface: String, val storyMs: Long)

fun main() {
    val type = jvmType()
    val folder = Files.createTempDirectory("reading")
    val file = folder.resolve("settings")
    val phone = ComfortSnapshot(fontScale = 1.25f, boldText = true)
    fun reopen(): SettingsSample {
        val store = SettingsV2(file)
        fun on(pref: Preference) = phone.effective(pref, store.get(pref))
        return SettingsSample(fontScale(phone.fontScale!!, store.get(TextScale)), on(BoldText),
            on(HighContrast), on(Captions), on(ReduceMotion), on(TwoPress))
    }
    val entry = Entry(Source("Conversation", 8_399), "Sample line\nSecond line", 301, 80, "12:30")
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
    } finally {
        Files.deleteIfExists(file)
        Files.delete(folder)
    }

    var current = ReadingComfort()
    fun controls() = current.controls(entry, type, 220, fresh) { edit -> current = edit(current) }
    val initial = controls()
    check(initial.size == 4 && initial.all { it.row.sample == fresh && it.row.value in it.row.spoken })
    for ((i, count) in listOf(3, 1, 1, 2).withIndex()) repeat(count) { initial[i].row.activate() }
    check(current == ReadingComfort(Spacing.Widest, true, true, Pace.Slow))
    check(controls().all { it.preview == current.present(entry, type, 220, fresh) })
    check(initial.all { it.preview.gapMs == 301L && !it.preview.solid })

    var count = 0
    for (sample in listOf(fresh, saved)) {
        for (surface in listOf("Conversation", "Caption", "Reader", "Notebook")) {
            val target = Source(surface, 8_399)
            val item = entry.copy(source = target)
            val measured = type.text(item.text, 220, sample.fontScale, sample.bold)
            for (pace in Pace.entries) for (plain in listOf(false, true)) for (time in listOf(false, true)) {
                var prior = 0
                for (spacing in Spacing.entries) {
                    val plan = ReadingComfort(spacing, plain, time, pace).present(item, type, 220, sample)
                    check(plan.entry.source === target && target.storyMs == 8_399L)
                    check(plan.block.height > prior)
                    prior = plan.block.height
                    if (!time && spacing == Spacing.Standard) check(plan.block === measured)
                    check((plan.block.lines.last().text == item.timestamp) == time)
                    check(plan.block.lines.zipWithNext().all { (a, b) ->
                        a.baseline + a.descent <= b.baseline - b.ascent
                    })
                    check(plan.gapMs == when (pace) {
                        Pace.Slow -> 452L
                        Pace.Normal -> 301L
                        Pace.Fast -> 80L
                    })
                    val drawn = mutableListOf("start")
                    plan.background({ drawn.add("base") }, { drawn.addAll(listOf("blur", "gradient", "texture")) })
                    check(drawn == if (plain || sample.contrast) listOf("start", "base")
                        else listOf("start", "base", "blur", "gradient", "texture"))
                    count++
                }
            }
        }
    }
    val tapped = ReadingComfort().present(entry.copy(timeRevealed = true), type, 220, saved)
    check(tapped.block.lines.last().text == entry.timestamp)
    val noStamp = current.present(entry.copy(timestamp = null), type, 220, fresh)
    check(noStamp.block.lines.last().text != entry.timestamp)
    for (gap in listOf(0L, 1L, Long.MAX_VALUE)) {
        val plan = current.present(entry.copy(normalGapMs = gap, fastGapMs = 0), type, 220, fresh)
        check(plan.gapMs == if (gap == 1L) 2L else gap)
    }
    println("ReadingComfortTest OK • $count measured plans, 4 surfaces, 4 saved controls, 7 edits, reopened type and contrast")
}
