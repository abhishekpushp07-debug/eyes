package studio.apps.evidence.picker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import java.util.Collections

/** Scope to one interaction. Querying never searches the underlying title or unhides a removed pin. */
internal class PickerState(
    private val board: BoardState,
    alreadyShown: Set<String>,
    viewedNewestFirst: List<String>,
) {
    private val disabled = alreadyShown.toPersistentSet()
    private val recent =
        viewedNewestFirst
            .asSequence()
            .distinct()
            .mapNotNull { board[it] }
            .take(RECENT)
            .toList()
            .toPersistentList()
    var committed by mutableStateOf(false)
        private set
    private var query by mutableStateOf("")
    var results by mutableStateOf<List<HeldPin>>(Collections.unmodifiableList(board.newest))
        private set
    val recentlyViewed: List<HeldPin> get() = if (query.isEmpty()) Collections.unmodifiableList(recent) else emptyList()

    fun search(text: String) {
        val term = text.trim()
        if (term == query) return
        query = term
        results = filtered(term)
    }

    fun wasShown(id: String): Boolean = id in disabled

    fun filtered(text: String): List<HeldPin> {
        val term = text.trim()
        return if (term.isEmpty()) {
            Collections.unmodifiableList(board.newest)
        } else {
            Collections.unmodifiableList(board.newest.filter { it.matches(term) })
        }
    }

    private fun HeldPin.matches(term: String): Boolean =
        title.contains(term, ignoreCase = true) || description.contains(term, ignoreCase = true)

    fun enabled(id: String): Boolean {
        if (committed || id in disabled) return false
        val pin = board[id] ?: return false
        return query.isEmpty() || pin.matches(query)
    }

    fun choose(
        id: String,
        submit: (String) -> Unit,
    ): Boolean {
        if (!enabled(id)) return false
        committed = true
        submit(id)
        return true
    }

    private companion object {
        const val RECENT = 3
    }
}
