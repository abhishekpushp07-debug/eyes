package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf

internal class SearchActions
internal class SearchScope

/** Ordinary host recorder only. The two search states, filter, navigation and date adapter use their real code. */
internal class SearchResults {
    val frames = mutableStateOf(Any())
    val queries = SearchState<SearchScope, Int>(3)
    var reading: Any? = null
    var minimized = false
    var closed = false
    var ordinary = 0
    fun visible(frame: Any) = !closed && frames.value === frame
    fun change(text: String, scope: SearchScope, nowMs: Long) = queries.change(text, scope, nowMs)
    fun minimize() { minimized = true }
    fun restore() { minimized = false }
}

@Composable
internal fun ConversationSearch(page: SearchResults, scope: SearchScope, actions: SearchActions, input: TextFieldState) {
    page.ordinary++
}
