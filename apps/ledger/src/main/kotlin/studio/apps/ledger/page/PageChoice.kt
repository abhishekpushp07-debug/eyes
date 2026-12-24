package studio.apps.ledger.page

import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.vm.Input
import java.util.Collections

/**
 * The decision owner supplies revealed narration and tried options on each update.
 * Keep the card in place and return taps to that owner's normal selection path.
 */
internal class PageChoice<Option>(
    val prompt: String,
    options: List<Option>,
    tried: Set<Option>,
    val narration: String?,
    private val select: (Option) -> Unit,
) {
    data class Row<Option>(
        val option: Option,
        val struckThrough: Boolean,
    )

    val rows: List<Row<Option>> = Collections.unmodifiableList(options.map { Row(it, it in tried) })

    private var submitted = false

    fun activate(option: Option) {
        if (submitted) return
        val chosen = rows.firstOrNull { it.option == option && !it.struckThrough } ?: return
        submitted = true
        select(chosen.option)
    }
}


/** An inline card can dispatch only Choose. It has no sheet or navigation dependency. */
internal fun InteractionView.onPage(select: (Input.Choose) -> Unit): PageChoice<OptionView> {
    val tried = options.filterTo(mutableSetOf()) { it.tried }
    return PageChoice(prompt, options, tried, null) { selected -> select(Input.Choose(index, selected.index)) }
}
