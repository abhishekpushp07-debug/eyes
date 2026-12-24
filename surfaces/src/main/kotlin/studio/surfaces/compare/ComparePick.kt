package studio.surfaces.compare

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Collections

/** Identity belongs to this pick, including when a user returns to an earlier choice. */
internal class PickSelection<T>(
    val item: T,
)

/** The chooser only knows the revealed inventory and accepted kinds, never the option list. */
@Stable
internal class ComparePick<K, T : Any>(
    revealed: List<T>,
    allowed: Set<K>,
    kind: (T) -> K,
) {
    val candidates: List<T> = Collections.unmodifiableList(revealed.filter { kind(it) in allowed })
    var selected by mutableStateOf<PickSelection<T>?>(null)
        private set

    fun pick(item: T): Boolean {
        val candidate = candidates.firstOrNull { it == item } ?: return false
        selected = PickSelection(candidate)
        return true
    }

    fun confirm(
        selection: PickSelection<T>,
        submit: (T) -> Unit,
    ): Boolean {
        if (selection !== selected) return false
        selected = null
        submit(selection.item)
        return true
    }
}
