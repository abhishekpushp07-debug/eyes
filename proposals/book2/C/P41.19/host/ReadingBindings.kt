package studio.ui.hub.settings

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import studio.platform.a11y.SystemComfort
import studio.platform.settings.*
import studio.ui.kit.type.ScaledType

fun SettingsStore.readingComfort() = ReadingComfort(
    ReadingComfort.Spacing.valueOf(get(LineSpacing).name), get(PlainBubbles), get(AlwaysShowTime),
    ReadingComfort.Pace.valueOf(get(ReadingPace).name),
)

/** Rebuild on settings revisions. A retained row acts on the latest snapshot, writing just its own key. */
fun <T> SettingsStore.readingControls(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, sample: SettingsSample,
) = readingComfort().controls(entry, type, width, sample, ::applyReadingEdit)

/** Collect on the display owner. Match SettingsHome's title, size and phone overrides. */
fun <T> SettingsStore.observeReadingControls(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, phone: SystemComfort, title: TitleId? = null,
) = combine(phone.reported, changes) { system, _ ->
    readingComfort() to settingsSample(system, title)
}.distinctUntilChanged().map { (comfort, sample) ->
    val owner = currentCoroutineContext().job
    comfort.controls(entry, type, width, sample) { edit ->
        if (owner.isActive) applyReadingEdit(edit)
    }
}

private fun SettingsStore.applyReadingEdit(edit: (ReadingComfort) -> ReadingComfort) {
    val old = readingComfort()
    val next = edit(old)
    when {
        next.spacing != old.spacing -> set(LineSpacing, SpacingChoice.valueOf(next.spacing.name))
        next.plain != old.plain -> set(PlainBubbles, next.plain)
        next.alwaysTime != old.alwaysTime -> set(AlwaysShowTime, next.alwaysTime)
        next.pace != old.pace -> set(ReadingPace, PaceChoice.valueOf(next.pace.name))
    }
}
