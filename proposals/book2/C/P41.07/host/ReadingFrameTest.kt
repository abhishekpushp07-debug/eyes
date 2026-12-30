package studio.ui.hub

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.*
import studio.script.compiler.check.tokenContrast
import studio.ui.hub.settings.ReadingComfort.Entry
import studio.ui.hub.settings.ReadingFrame
import studio.ui.hub.settings.ReadingHost
import studio.ui.hub.settings.TitleColors
import studio.ui.hub.settings.observeReadingFrame
import studio.ui.kit.color.TitlePalettes
import studio.ui.kit.color.readingPalette
import studio.ui.kit.jvmType
import studio.ui.kit.type.Line
import studio.ui.kit.type.ScaledType

private fun CoroutineScope.contrastDuringLayout(store: SettingsV2, phone: ComfortPort) {
    val page = Entry(Any(), "Sample", 20, 10)
    for (night in listOf(false, true)) {
        store.set(HighContrast, Follow.Off)
        val type = ScaledType { text, _, _, _ ->
            store.set(HighContrast, Follow.On)
            listOf(Line(text, 10, 8, 2))
        }
        val frames = mutableListOf<ReadingFrame<Any>>()
        val job = launch {
            store.observeReadingFrame(page, type, 128, MutableStateFlow(night), phone).collect { frames += it }
        }
        job.cancel()
        val frame = frames.single()
        check(frame.sample.contrast && frame.content.solid && frame.content.entry === page)
        check(frame.palette == readingPalette(night, true) && tokenContrast(frame.palette, true) == null)
    }
    println("Contrast during layout OK | both themes, only the committed high-contrast frame")
}

private fun CoroutineScope.cachedReflow(file: java.nio.file.Path) {
    val title = TitleId("cache")
    val owner = ReadingHost(title, "1")
    val colors = TitlePalettes()
    val brand = colors.copy(highDark = colors.highDark.copy(accent = 0xffffff))
    val packet = TitleColors(title, "1", brand)
    check(owner.publish(packet))
    val store = SettingsV2(file)
    store.set(HighContrast, Follow.Off)
    store.set(TextScale, 1f)
    val report = MutableStateFlow(ComfortSnapshot(contrast = 1f))
    val phone = ComfortPort(this, report)
    val page = Entry(Any(), "A", 20, 10)
    var calls = 0
    var next: ReadingHost? = null
    val type = ScaledType { text, _, scale, _ ->
        calls++
        if (scale == 2f) next = checkNotNull(owner.replace(title, "1"))
        listOf(Line(text, 10, 8, 2))
    }
    val frames = mutableListOf<ReadingFrame<Any>>()
    fun watch(host: ReadingHost) = launch {
        store.observeReadingFrame(page, type, 128, MutableStateFlow(true), phone, host).collect { frames += it }
    }
    val first = watch(owner)
    // A palette-only edit must repaint using cached text metrics.
    check(owner.publish(packet.copy(palettes = brand.copy(light = colors.light.copy(surface = -1)))))
    check(calls == 1 && frames.map { it.palette } == listOf(brand.highDark, colors.highDark))
    check(owner.current && frames.first().content.block === frames.last().content.block)
    report.value = report.value.copy(fontScale = 2f)
    check(calls == 2 && frames.size == 2 && !owner.current && !owner.publish(packet))
    val successor = checkNotNull(next)
    check(successor.publish(packet))
    val second = watch(successor)
    check(calls == 2 && frames.size == 3 && frames.last().sample.fontScale == 2f)
    check(frames.last().palette == brand.highDark)
    for (frame in frames) {
        check(frame.content.entry === page && frame.content.spoken == page.text)
        check(frame.content.solid && frame.sample.contrast && tokenContrast(frame.palette, true) == null)
    }
    first.cancel()
    second.cancel()
    println("Cached reflow OK | 3 frames, 2 measurements, 1 retired reflow, 1 same-key successor")
}

private fun CoroutineScope.titleDuringLayout(file: java.nio.file.Path, phone: ComfortPort) {
    val first = TitleId("first")
    val other = TitleId("other")
    val base = TitlePalettes()
    val brand = base.copy(
        light = base.light.copy(accent = 0x002255, glass = false),
        dark = base.dark.copy(accent = 0xffddaa),
        highLight = base.highLight.copy(accent = 0x223300),
        highDark = base.highDark.copy(accent = 0xccff88)
    )
    val invalid = brand.copy(highDark = brand.highDark.copy(text = brand.highDark.surface))
    for (night in listOf(false, true)) for (raised in listOf(false, true)) {
        val dark = MutableStateFlow(night)
        val original = ReadingHost(first, "v1")
        val old = TitleColors(first, "v1", brand)
        val revised = TitleColors(first, "v2", brand)
        val store = SettingsV2(file)
        store.set(Captions, Follow.On, first)
        store.set(Captions, Follow.Off, other)
        store.set(AlwaysShowTime, true)
        store.set(TextScale, 2f)
        store.set(HighContrast, if (raised) Follow.Off else Follow.On)
        val page = Entry(Any(), "Sample", 20, 10, timestamp = "09:10")
        val frames = mutableListOf<ReadingFrame<Any>>()
        val width = if (night) 128 else 184
        val metrics = jvmType()
        fun watch(source: SettingsV2, entry: Entry<Any>, host: ReadingHost, type: ScaledType) = launch {
            source.observeReadingFrame(entry, type, width, dark, phone, host).collect { frames += it }
        }
        fun verify(entry: Entry<Any>, captions: Boolean, palette: studio.ui.kit.color.Palette) {
            val (sample, surface, content) = frames.last()
            check(sample.captions == captions && sample.contrast == raised && sample.fontScale == 2f)
            check(surface == palette && content.solid == !palette.glass && tokenContrast(surface, raised) == null)
            check(content.entry === entry && content.spoken == "Sample\n09:10")
            check(content.block == metrics.text(content.spoken, width, 2f))
            var decorated = false
            content.background({}, { decorated = true })
            check(decorated == surface.glass)
        }
        val initial = watch(store, page, original, ScaledType { text, w, scale, bold ->
            check(original.publish(old))
            store.set(HighContrast, if (raised) Follow.On else Follow.Off)
            metrics.text(text, w, scale, bold).lines
        })
        check(frames.size == 1)
        verify(page, true, brand.resolve(night, raised))
        check(original.publish(old.copy(palettes = invalid)))
        verify(page, true, readingPalette(night, raised))
        check(!original.publish(old.copy(title = other)))
        check(frames.size == 2)

        // Replace during measurement. Old collectors may still be alive until the display cancels them.
        val reopened = SettingsV2(file)
        val next = page.copy(source = Any())
        val changed = checkNotNull(original.replace(first, "v2"))
        check(!changed.publish(old) && changed.publish(revised))
        var successor: ReadingHost? = null
        val interrupted = watch(reopened, next, changed, ScaledType { text, w, scale, bold ->
            if (successor == null) successor = changed.replace(first, "v2")
            metrics.text(text, w, scale, bold).lines
        })
        val current = checkNotNull(successor)
        check(frames.size == 2)
        val live = watch(reopened, next, current, metrics)
        verify(next, true, readingPalette(night, raised))
        check(current.publish(revised))
        verify(next, true, brand.resolve(night, raised))
        check(!original.publish(old) && !changed.publish(revised.copy(palettes = null)))
        check(!current.publish(old) && !current.publish(revised.copy(title = other)))
        check(original.replace(first, "v3") == null && changed.replace(first, "v2") == null)
        check(frames.size == 4)
        verify(next, true, brand.resolve(night, raised))
        dark.value = !night
        dark.value = night
        check(frames.size == 6)
        verify(next, true, brand.resolve(night, raised))
        initial.cancel()
        interrupted.cancel()
        live.cancel()

        // Roll back to v1. Only the new producer may supply or clear the old revision.
        val rollback = checkNotNull(current.replace(first, "v1"))
        val restored = watch(reopened, page, rollback, metrics)
        check(!original.publish(old) && rollback.publish(old))
        verify(page, true, brand.resolve(night, raised))
        check(frames.size == 8)
        restored.cancel()

        val foreign = checkNotNull(rollback.replace(other, "v1"))
        val local = old.copy(title = other)
        check(foreign.publish(local))
        val replacement = watch(reopened, next, foreign, ScaledType { text, w, scale, bold ->
            check(!foreign.publish(old))
            check(foreign.publish(local.copy(palettes = null)))
            metrics.text(text, w, scale, bold).lines
        })
        check(frames.size == 9)
        verify(next, false, readingPalette(night, raised))
        check(foreign.publish(local))
        verify(next, false, brand.resolve(night, raised))
        check(foreign.publish(local.copy(palettes = null)))
        verify(next, false, readingPalette(night, raised))
        foreign.retire()
        check(!foreign.publish(local) && foreign.replace(first, "v1") == null)
        check(frames.size == 11 && reopened.changes.value == 0L)
        replacement.cancel()
    }
    println("Title frames OK | 4 variants, 4 interrupted hosts, 4 same-title rollbacks, 44 frames")
}

private fun CoroutineScope.delayedDisplay(file: java.nio.file.Path) {
    val a = TitleId("reader")
    val b = TitleId("guest")
    SettingsV2(file).apply {
        set(Captions, Follow.On, a)
        set(Captions, Follow.Off, b)
        set(AlwaysShowTime, true)
        set(HighContrast, Follow.Off)
        set(TextScale, 1f)
    }
    val store = SettingsV2(file)
    val page = Entry(Any(), "A", 20, 10, timestamp = "09:10")
    val type = jvmType()
    for (night in listOf(false, true)) for (raised in listOf(false, true)) {
        val dark = MutableStateFlow(!night)
        val report = MutableStateFlow(ComfortSnapshot())
        val phone = ComfortPort(this, report)
        val host = ReadingHost(a, "1")
        val draws = mutableListOf<ReadingFrame<Any>>()
        val speech = mutableListOf<String>()
        fun watch(owner: ReadingHost, width: Int, ready: CompletableDeferred<Unit>) = launch {
            store.observeReadingFrame(page, type, width, dark, phone, owner) {
                withContext(NonCancellable) { ready.await() }
            }.collect {
                it.content.background({ draws.add(it) }, { check(!it.sample.contrast) })
                speech += it.content.spoken
            }
        }
        val narrow = CompletableDeferred<Unit>()
        val old = watch(host, 112, narrow)
        old.cancel()
        check(!old.isCompleted)
        val wide = CompletableDeferred<Unit>()
        val live = watch(host, 176, wide)
        report.value = ComfortSnapshot(contrast = if (raised) 0f else 1f)
        report.value = ComfortSnapshot(contrast = if (raised) 1f else 0f, fontScale = 2f)
        dark.value = night
        narrow.complete(Unit)
        check(old.isCompleted && draws.isEmpty() && speech.isEmpty())
        wide.complete(Unit)
        val frame = draws.single()
        check(frame.sample.contrast == raised && frame.sample.captions && frame.sample.fontScale == 2f)
        check(frame.palette == readingPalette(night, raised) && frame.content.entry === page)
        check(frame.content.block == type.text("A\n09:10", 176, 2f))
        check(speech.single() == "A\n09:10")
        live.cancel()
        val delayed = CompletableDeferred<Unit>()
        val retired = watch(host, 112, delayed)
        val replacement = checkNotNull(host.replace(b, "1"))
        delayed.complete(Unit)
        check(draws.size == 1 && speech.size == 1)
        retired.cancel()
        val current = watch(replacement, 112, delayed)
        check(draws.size == 2 && !draws.last().sample.captions && draws.last().content.block.width == 112)
        check(speech == listOf("A\n09:10", "A\n09:10"))
        current.cancel()
    }
    check(store.changes.value == 0L)
    println("Delayed display OK | 4 cancelled widths, 4 retired hosts, 8 draws and speech pairs, 0 writes on reopen")
}

private fun CoroutineScope.savedUndo(file: java.nio.file.Path) {
    val a = TitleId("first")
    val b = TitleId("second")
    val type = jvmType()
    val dark = MutableStateFlow(false)
    val input = MutableStateFlow(ComfortSnapshot())
    val phone = ComfortPort(this, input)
    SettingsV2(file).apply {
        set(Captions, Follow.On, a)
        set(Captions, Follow.Off, b)
        set(HighContrast, Follow.Off)
        set(TextScale, 1f)
    }
    for (night in listOf(false, true)) for (raised in listOf(false, true)) {
        dark.value = night
        input.value = ComfortSnapshot(contrast = if (raised) 1f else 0f)
        val plain = night != raised
        SettingsV2(file).set(PlainBubbles, plain)
        for (title in listOf(a, b)) {
            val store = SettingsV2(file)
            val before = Files.readAllBytes(file)
            val blocked = CompletableDeferred<Unit>()
            val waiting = CompletableDeferred<Unit>()
            val draws = mutableListOf<ReadingFrame<Any>>()
            val speech = mutableListOf<String>()
            var decorations = 0
            fun watch(source: SettingsV2, host: ReadingHost, entry: Entry<Any>, width: Int) = launch {
                source.observeReadingFrame(entry, type, width, dark, phone, host) {
                    waiting.complete(Unit)
                    blocked.await()
                }.collect {
                    it.content.background({ draws += it }, { decorations++ })
                    speech += it.content.spoken
                }
            }
            val old = ReadingHost(title, "1")
            val pending = watch(store, old, Entry(Any(), "Old", 20, 10), 112)
            check(waiting.isCompleted && pending.isActive)
            store.set(PlainBubbles, !plain)
            check(store.get(PlainBubbles) != plain && !before.contentEquals(Files.readAllBytes(file)))
            store.set(PlainBubbles, plain)
            check(store.changes.value == 2L && before.contentEquals(Files.readAllBytes(file)))
            val successor = checkNotNull(old.replace(title, "1"))
            blocked.complete(Unit)
            check(pending.isActive && draws.isEmpty() && speech.isEmpty() && decorations == 0)
            pending.cancel()
            val reopened = SettingsV2(file)
            val current = Entry(Any(), title.value, 20, 10)
            val live = watch(reopened, successor, current, 176)
            val frame = draws.single()
            check(speech.single() == current.text && frame.content.entry === current)
            check(frame.sample.captions == (title == a) && frame.sample.contrast == raised)
            check(frame.content.block == type.text(current.text, 176, 1f))
            val solid = raised || plain
            check(frame.content.solid == solid && decorations == (if (solid) 0 else 1))
            check(frame.palette == readingPalette(night, raised).copy(glass = !solid))
            check(reopened.get(PlainBubbles) == plain && reopened.changes.value == 0L)
            check(before.contentEquals(Files.readAllBytes(file)))
            live.cancel()
            successor.retire()
        }
    }
    println("Saved undo OK | 8 edit/undo pairs, 8 retired waits silent, 8 reopened draws and speech pairs, 2 titles")
}

fun main() {
    val folder = Files.createTempDirectory("contrast")
    val file = folder.resolve("settings")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        val input = MutableStateFlow(ComfortSnapshot())
        val phone = ComfortPort(scope, input)
        val night = MutableStateFlow(false)
        val type = jvmType()
        val first = Entry(Any(), "Sample  text\n\nAnother line", 28, 12)
        val second = first.copy(source = Any())
        val frames = mutableListOf<ReadingFrame<Any>>()
        fun watch(store: SettingsV2, page: Entry<Any>) = scope.launch {
            store.observeReadingFrame(page, type, 148, night, phone).collect { frames.add(it) }
        }
        fun verify(page: Entry<Any>, raised: Boolean, solid: Boolean = raised) {
            val (sample, palette, content) = frames.last()
            check(sample.contrast == raised && content.solid == solid)
            check(palette == readingPalette(night.value, raised).copy(glass = !solid))
            check(tokenContrast(palette, raised) == null)
            check(content.entry === page && content.entry.source === page.source && content.spoken == page.text)
            check(content.block == type.text(page.text, 148, sample.fontScale, sample.bold))
            var painted = false
            var decorated = false
            content.background({ painted = true }, {
                check(painted)
                decorated = true
            })
            check(painted && decorated == !solid)
        }
        val store = SettingsV2(file)
        val initial = watch(store, first)
        verify(first, false)
        store.set(HighContrast, Follow.Off)
        night.value = true
        verify(first, false)
        input.value = ComfortSnapshot(contrast = 0.01f)
        verify(first, true)
        night.value = false
        verify(first, true)
        input.value = input.value.copy(boldText = true, fontScale = 2f)
        verify(first, true)
        check(frames.last().sample.bold && frames.last().sample.fontScale == 2f)
        check(frames.last().content.block.height > frames.first().content.block.height)
        input.value = input.value.copy(contrast = Float.NaN)
        verify(first, false)
        store.set(PlainBubbles, true)
        verify(first, false, true)
        store.set(HighContrast, Follow.On)
        verify(first, true)
        check(frames.size == 8)
        initial.cancel()
        night.value = true
        input.value = ComfortSnapshot()
        check(frames.size == 8)
        val reopened = SettingsV2(file)
        val replacement = watch(reopened, second)
        verify(second, true)
        check(!frames.last().sample.bold && frames.last().sample.fontScale == 1f)
        reopened.set(HighContrast, Follow.System)
        verify(second, false, true)
        replacement.cancel()
        val restored = watch(reopened, first)
        verify(first, false, true)
        reopened.set(PlainBubbles, false)
        verify(first, false)
        check(frames.size == 12)
        restored.cancel()
        scope.contrastDuringLayout(reopened, phone)
        scope.cachedReflow(file)
        scope.titleDuringLayout(file, phone)
        scope.delayedDisplay(file)
        scope.savedUndo(file)
        println("ReadingFrameTest OK | 12 frames, 4 palettes, live bold and 2x, reopen, replacement and rollback")
    } finally {
        scope.cancel()
        Files.deleteIfExists(file)
        Files.delete(folder)
    }
}
