package studio.apps.ledger.page

import java.util.Collections

/** The saved value is just the list of words, with null for each unfilled gap. */
internal class FillState(
    private val bank: WordBank,
    blankCount: Int,
    restored: List<String?> = emptyList(),
) {
    var values: List<String?> =
        Collections.unmodifiableList(
            List(blankCount) { index ->
                restored.getOrNull(index)?.takeIf { it in bank.chips }
            },
        )
        private set
    var selected: Int? = null
        private set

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
