package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import studio.engine.session.SessionState

internal class SearchActions(val chip: FilterChip? = null)
internal class SearchScope
internal class FilterChip(val label: String, val selected: Boolean, val open: () -> Unit)

/** Ordinary host recorder only. The two search states, filter, navigation and date adapter use their real code. */
internal class SearchResults {
    val frames = mutableStateOf(SessionState())
    val queries = SearchState<SearchScope, Int>(3)
    var reading: Any? = null
    var minimized = false
    var closed = false
    var ordinary = 0
    var chip: FilterChip? = null
    fun visible(frame: SessionState) = !closed && frame.playing
    fun change(text: String, scope: SearchScope, nowMs: Long) = queries.change(text, scope, nowMs)
    fun minimize() { minimized = true }
    fun restore() { minimized = false }
}

@Composable
internal fun ConversationSearch(page: SearchResults, scope: SearchScope, actions: SearchActions, input: TextFieldState) {
    page.ordinary++
    page.chip = actions.chip
}
