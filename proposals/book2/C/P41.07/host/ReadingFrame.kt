package studio.ui.hub.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combineTransform
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.platform.a11y.SystemComfort
import studio.platform.settings.SettingsStore
import studio.platform.settings.TitleId
import studio.ui.kit.color.Palette
import studio.ui.kit.color.TitlePalettes
import studio.ui.kit.color.readingPalette
import studio.ui.kit.type.ScaledType

data class TitleColors(val title: TitleId, val palettes: TitlePalettes)
private val noOverrides = MutableStateFlow<TitleColors?>(null)

data class ReadingFrame<T>(
    val sample: SettingsSample, val palette: Palette, val content: ReadingComfort.Presentation<T>
)

/** Collect on the display owner for the lifetime of one committed page and width. */
fun <T> SettingsStore.observeReadingFrame(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, dark: StateFlow<Boolean>,
    phone: SystemComfort, title: TitleId? = null, overrides: StateFlow<TitleColors?> = noOverrides
) = combineTransform(dark, phone.reported, changes, overrides) { night, system, revision, colors ->
    val sample = settingsSample(system, title)
    val content = readingComfort().present(entry, type, width, sample)
    // A setting or display change during measurement already queued its own refresh.
    if (revision != changes.value || night != dark.value || system != phone.reported.value ||
        colors != overrides.value) return@combineTransform
    val palette = colors?.takeIf { it.title == title }?.palettes?.resolve(night, sample.contrast)
        ?: readingPalette(night, sample.contrast)
    val surface = if (content.solid && palette.glass) palette.copy(glass = false) else palette
    val rendered = if (!surface.glass && !content.solid) content.copy(solid = true) else content
    emit(ReadingFrame(sample, surface, rendered))
}.distinctUntilChanged()
