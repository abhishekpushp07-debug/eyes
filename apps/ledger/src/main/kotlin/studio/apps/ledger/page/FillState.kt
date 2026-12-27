package studio.apps.ledger.page

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import java.util.Collections

internal class FillState(
    private val bank: WordBank,
    blankCount: Int,
    restored: List<String?> = emptyList(),
) {
    // A same-word edit still invalidates the exact snapshot captured at press time.
    var values by mutableStateOf<List<String?>>(
        Collections.unmodifiableList(
            List(blankCount) { index -> restored.getOrNull(index)?.takeIf { it in bank.chips } },
        ),
        referentialEqualityPolicy(),
    )
        private set
    var selected by mutableStateOf<Int?>(null)
        private set

    fun restoreSelection(index: Int?) {
        selected = index?.takeIf { it in values.indices && values[it] == null }
    }

    fun select(index: Int) {
        if (index in values.indices) selected = index
    }

    fun write(
        word: String,
        index: Int? = selected,
    ) {
        if (index != null && index in values.indices && word in bank.chips) {
            replace(index, word)
        }
    }

    fun clear(index: Int) {
        if (index in values.indices) replace(index, null)
    }

    private fun replace(
        index: Int,
        value: String?,
    ) {
        values = Collections.unmodifiableList(values.mapIndexed { at, old -> if (at == index) value else old })
        selected = null
    }
}
