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
        val colors = MutableStateFlow<TitleColors?>(null)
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
        fun watch(source: SettingsV2, entry: Entry<Any>, title: TitleId, type: ScaledType) = launch {
            source.observeReadingFrame(entry, type, width, dark, phone, title, colors).collect { frames += it }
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
        val initial = watch(store, page, first, ScaledType { text, w, scale, bold ->
            colors.value = TitleColors(first, brand)
            store.set(HighContrast, if (raised) Follow.On else Follow.Off)
            metrics.text(text, w, scale, bold).lines
        })
        check(frames.size == 1)
        verify(page, true, brand.resolve(night, raised))
        colors.value = TitleColors(first, invalid)
        verify(page, true, readingPalette(night, raised))
        colors.value = TitleColors(other, brand)
        check(frames.size == 2)
        initial.cancel()

        // Reopen on an equal-looking case. A title-only update can also land during measurement.
        val reopened = SettingsV2(file)
        val next = page.copy(source = Any())
        val replacement = watch(reopened, next, other, ScaledType { text, w, scale, bold ->
            colors.value = TitleColors(first, brand)
            metrics.text(text, w, scale, bold).lines
        })
        check(frames.size == 3)
        verify(next, false, readingPalette(night, raised))
        colors.value = TitleColors(other, brand)
        verify(next, false, brand.resolve(night, raised))
        colors.value = null
        verify(next, false, readingPalette(night, raised))
        check(frames.size == 5)
        replacement.cancel()
    }
    println("Title frames OK | 4 variants, 8 layout changes, 4 reopened cases, 20 frames")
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
        scope.titleDuringLayout(file, phone)
        println("ReadingFrameTest OK | 12 frames, 4 palettes, live bold and 2x, reopen, replacement and rollback")
    } finally {
        scope.cancel()
        Files.deleteIfExists(file)
        Files.delete(folder)
    }
}
