package studio.ui.hub.settings

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.platform.a11y.SystemComfort
import studio.platform.a11y.effective
import studio.platform.settings.*
import studio.ui.kit.type.ScaledType
import studio.ui.kit.type.fontScale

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
    fun on(pref: Preference) = system.effective(pref, get(pref, title.takeIf { pref.scope == Scope.PerTitle }))
    val sample = SettingsSample(fontScale(system.fontScale ?: 1f, get(TextScale)), on(BoldText),
        on(HighContrast), on(Captions), on(ReduceMotion), on(TwoPress))
    readingComfort() to sample
}.distinctUntilChanged().map { (comfort, sample) ->
    comfort.controls(entry, type, width, sample, ::applyReadingEdit)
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
