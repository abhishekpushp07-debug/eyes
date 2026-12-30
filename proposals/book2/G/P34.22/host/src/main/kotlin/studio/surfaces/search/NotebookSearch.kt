package studio.surfaces.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.surfaces.NotebookDayResults
import studio.surfaces.NotebookDays
import studio.surfaces.NotebookFields
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

/** Supply this chip to SearchActions for the current ordinary screen. */
internal fun SearchResults.anyYearChip(label: String, days: NotebookDays<*>): FilterChip {
    val frame = frames.value
    val shown = days.panel
    return FilterChip(label, days.anyYear) {
        if (frames.value === frame && days.panel === shown && !days.anyYear &&
            !minimized && reading == null && visible(frame)
        ) {
            change("", SearchScope(), 0L)
            days.enter(this)
        }
    }
}

/** The ordinary screen owns history, input, lookup, recents and count. Never compose it under date results. */
@Composable
internal fun <T : Any> ConversationSearch(
    page: SearchResults,
    scope: SearchScope,
    actions: SearchActions,
    input: TextFieldState,
    days: NotebookDays<T>,
    readRevealed: suspend (SessionState) -> NotebookFields<T>,
    controls: @Composable (
        months: List<Int>,
        daysIn: (Int) -> List<Int>,
        select: (day: Int, month: Int) -> Unit,
        useWindow: (nowMs: Long) -> Unit,
    ) -> Unit,
) {
    val panel = days.panel
    val frame = page.frames.collectAsState().value
    if (days.anyYear) {
        val readable = page.visible(frame) && page.reading == null
        LaunchedEffect(days, page, panel, frame, readable, days.boundTo(page)) {
            days.sync(page, frame, panel, readRevealed)
        }
    }
    if (!days.anyYear || page.reading != null) {
        ConversationSearch(page, scope, actions, input)
        return
    }
    if (!page.visible(frame) || page.frames.value !== frame || !days.boundTo(page)) return
    fun mounted() = days.panel === panel && days.anyYear && page.frames.value === frame &&
        page.visible(frame) && page.reading == null
    fun current() = mounted() && days.boundTo(page) && mounted()
    val words = Studio.lexicon
    if (days.minimized) {
        QuietButton(words.text(LexKeys.SEARCH_RESTORE), {
            if (current() && days.minimized) {
                page.restore()
                days.restore()
            }
        })
        return
    }
    fun live() = current() && !days.minimized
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
