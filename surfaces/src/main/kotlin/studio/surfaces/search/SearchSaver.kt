package studio.surfaces.search

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import studio.kernel.PhoneId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.pack.TitlePack

/**
 * What he typed and set, in plain values, so that ToolMemory brings it back on every road. Another phone in his hand is another
 * search. A conversation that a newer edition of the story no longer has is left out: a filter nobody sees would find nothing.
 */
internal fun searchSaver(
    title: TitlePack,
    phone: PhoneId?,
    fresh: (String) -> SearchMemory,
): Saver<SearchMemory, Any> =
    mapSaver(
        save = {
            mapOf(
                PHONE to phone?.value,
                TEXT to it.input.text.toString(),
                THREAD to it.thread?.value,
                KIND to it.kind?.name,
                PICKING to it.pickingTime,
                DAY to it.time?.day?.format(),
                START to it.time?.start,
                END to it.time?.end,
            )
        },
        restore = { saved ->
            if (saved[PHONE] ==
                phone?.value
            ) {
                fresh(saved[TEXT] as? String ?: "").also { it.takeBack(saved, title) }
            } else {
                null
            }
        },
    )

private fun SearchMemory.takeBack(
    saved: Map<String, Any?>,
    title: TitlePack,
) {
    thread =
        title.cast.threads
            .map { it.id }
            .firstOrNull { it.value == saved[THREAD] }
    kind = SearchKind.entries.firstOrNull { it.name == saved[KIND] }
    pickingTime = saved[PICKING] == true
    val day = (saved[DAY] as? String)?.let { StoryDate.parse(it).getOrNull() } ?: return
    time = TimeSearch(day, saved[START] as? Int ?: FIRST_MINUTE, saved[END] as? Int ?: LAST_MINUTE)
}

private const val PHONE = "phone"
private const val TEXT = "text"
private const val THREAD = "thread"
private const val KIND = "kind"
private const val PICKING = "picking"
private const val DAY = "day"
private const val START = "start"
private const val END = "end"
