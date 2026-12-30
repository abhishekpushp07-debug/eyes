package studio.ui.hub.settings

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.combineTransform
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import studio.platform.a11y.ComfortSnapshot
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
) = flow<List<ReadingComfort.Control<T>>> {
    fun snapshot(system: ComfortSnapshot) = readingComfort() to settingsSample(system, title)
    var visible: Pair<ReadingComfort, SettingsSample>? = null
    emitAll(combineTransform(phone.reported, changes) { system, revision ->
        val next = snapshot(system)
        if (next == visible) return@combineTransform
        val owner = currentCoroutineContext().job
        val controls = next.first.controls(entry, type, width, next.second) { edit ->
            // The phone or saved values can change before the display collector runs.
            if (owner.isActive && visible === next && snapshot(phone.reported.value) == next) {
                // A save and its undo can reach the collector as a single, equal snapshot.
                val before = changes.value
                visible = null
                try {
                    applyReadingEdit(edit)
                } finally {
                    if (changes.value == before && visible == null) visible = next
                }
            }
        }
        if (revision != changes.value || system != phone.reported.value) return@combineTransform
        visible = next
        emit(controls)
    })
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
