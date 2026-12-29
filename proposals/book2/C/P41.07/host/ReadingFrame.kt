package studio.ui.hub.settings

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
) = combine(dark, phone.reported, changes) { night, system, _ ->
    val sample = settingsSample(system, title)
    val content = readingComfort().present(entry, type, width, sample)
    val palette = readingPalette(night, sample.contrast)
    ReadingFrame(sample, if (content.solid && palette.glass) palette.copy(glass = false) else palette, content)
}.distinctUntilChanged()
