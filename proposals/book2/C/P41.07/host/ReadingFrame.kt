package studio.ui.hub.settings

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combineTransform
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.platform.a11y.SystemComfort
import studio.platform.settings.SettingsStore
import studio.platform.settings.TitleId
import studio.ui.kit.color.Palette
import studio.ui.kit.color.readingPalette
import studio.ui.kit.type.ScaledType

data class ReadingFrame<T>(
    val sample: SettingsSample, val palette: Palette, val content: ReadingComfort.Presentation<T>
)

/** Collect on the display owner for the lifetime of one committed page and width. */
fun <T> SettingsStore.observeReadingFrame(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, dark: StateFlow<Boolean>,
    phone: SystemComfort, title: TitleId? = null
) = combineTransform(dark, phone.reported, changes) { night, system, revision ->
    val sample = settingsSample(system, title)
    val content = readingComfort().present(entry, type, width, sample)
    // A setting or display change during measurement already queued its own refresh.
    if (revision != changes.value || night != dark.value || system != phone.reported.value) return@combineTransform
    val palette = readingPalette(night, sample.contrast)
    val surface = if (content.solid && palette.glass) palette.copy(glass = false) else palette
    emit(ReadingFrame(sample, surface, content))
}.distinctUntilChanged()
