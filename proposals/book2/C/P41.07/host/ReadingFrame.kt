package studio.ui.hub.settings

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combineTransform
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.platform.a11y.SystemComfort
import studio.platform.settings.SettingsStore
import studio.platform.settings.TitleId
import studio.ui.kit.color.Palette
import studio.ui.kit.color.TitlePalettes
import studio.ui.kit.color.readingPalette
import studio.ui.kit.type.ScaledType

data class TitleColors(val title: TitleId, val revision: String, val palettes: TitlePalettes?)

/** Capture this host when starting work. Deliver, replace and retire on the serial display owner. */
class ReadingHost(val title: TitleId, val revision: String) {
    init { require(revision.isNotBlank()) }

    private val updates = MutableStateFlow<TitlePalettes?>(null)
    internal val palettes = updates.asStateFlow()
    var current = true
        private set

    fun publish(colors: TitleColors): Boolean {
        if (!current || colors.title != title || colors.revision != revision) return false
        updates.value = colors.palettes
        return true
    }

    fun replace(title: TitleId, revision: String): ReadingHost? {
        if (!current) return null
        val next = ReadingHost(title, revision)
        retire()
        return next
    }

    fun retire() { current = false }
}

private val noOverrides = MutableStateFlow<TitlePalettes?>(null)

data class ReadingFrame<T>(
    val sample: SettingsSample, val palette: Palette, val content: ReadingComfort.Presentation<T>
)

/** Collect on the display owner for the lifetime of one committed page and width. */
fun <T> SettingsStore.observeReadingFrame(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, dark: StateFlow<Boolean>,
    phone: SystemComfort, host: ReadingHost? = null, beforeDisplay: suspend () -> Unit = {}
) = combineTransform(dark, phone.reported, changes, host?.palettes ?: noOverrides) { _, _, _, _ ->
    if (host?.current == false) return@combineTransform
    // Wait inside the collection so a queued display never owns a detached frame.
    beforeDisplay()
    currentCoroutineContext().ensureActive()
    if (host?.current == false) return@combineTransform
    val night = dark.value
    val system = phone.reported.value
    val revision = changes.value
    val colors = host?.palettes?.value
    if (host?.current == false) return@combineTransform
    val sample = settingsSample(system, host?.title)
    val content = readingComfort().present(entry, type, width, sample)
    currentCoroutineContext().ensureActive()
    // Measurement can replace the host even with the same title, revision and colours.
    if (host?.current == false || revision != changes.value || night != dark.value ||
        system != phone.reported.value || colors != host?.palettes?.value) return@combineTransform
    val palette = colors?.resolve(night, sample.contrast) ?: readingPalette(night, sample.contrast)
    val surface = if (content.solid && palette.glass) palette.copy(glass = false) else palette
    val rendered = if (!surface.glass && !content.solid) content.copy(solid = true) else content
    emit(ReadingFrame(sample, surface, rendered))
}.distinctUntilChanged()
