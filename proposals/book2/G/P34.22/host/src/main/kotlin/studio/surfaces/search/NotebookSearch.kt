package studio.surfaces.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import studio.script.model.LexKeys
import studio.surfaces.NotebookDayResults
import studio.surfaces.NotebookDays
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

/** Wire the time chip to this press. The conversation request and time-filter request are separate. */
internal fun SearchResults.useAnyYear(days: NotebookDays<*>) {
    if (days.anyYear || minimized || reading != null || !visible(frames.value)) return
    change("", SearchScope(), 0L)
    days.enter(this)
}

/** The ordinary screen owns history, input, lookup, recents and count. Never compose it under date results. */
@Composable
internal fun ConversationSearch(
    page: SearchResults,
    scope: SearchScope,
    actions: SearchActions,
    input: TextFieldState,
    days: NotebookDays<*>,
    controls: @Composable (
        months: List<Int>,
        daysIn: (Int) -> List<Int>,
        select: (day: Int, month: Int) -> Unit,
        useWindow: (nowMs: Long) -> Unit,
    ) -> Unit,
) {
    val panel = days.panel
    if (!days.anyYear || page.reading != null) {
        ConversationSearch(page, scope, actions, input)
        return
    }
    val frame = page.frames.collectAsState().value
    if (!page.visible(frame) || page.frames.value !== frame || !days.boundTo(page)) return
    fun current() = days.panel === panel && days.anyYear && page.frames.value === frame &&
        page.visible(frame) && page.reading == null
    fun minimized() = page.minimized || days.minimized
    val words = Studio.lexicon
    if (minimized()) {
        QuietButton(words.text(LexKeys.SEARCH_RESTORE), {
            if (current() && minimized()) {
                page.restore()
                days.restore()
            }
        })
        return
    }
    fun live() = current() && !minimized()
    Column {
        QuietButton(words.text(LexKeys.SEARCH_MINIMIZE), {
            if (live()) {
                days.withdraw(panel)
                page.minimize()
            }
        })
        controls(
            days.months,
            { if (live()) days.days(it) else emptyList() },
            { day, month -> if (live()) days.select(day, month) },
            { if (live()) days.leave(it) },
        )
        NotebookDayResults(days, ::live)
    }
}
