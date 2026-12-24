package studio.apps.ledger.page

import androidx.compose.runtime.Stable
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.vm.Input
import java.util.Collections

/**
 * The decision owner supplies revealed narration and tried options on each update.
 * Keep the card in place and return taps to that owner's normal selection path.
 */
@Stable
internal class PageChoice<Option>(
    val prompt: String,
    options: List<Option>,
    tried: Set<Option>,
    val narration: String?,
    private val select: ((Option) -> Unit)?,
) {
    data class Row<Option>(
        val option: Option,
        val struckThrough: Boolean,
    )

    val rows: List<Row<Option>> = Collections.unmodifiableList(options.map { Row(it, it in tried) })

    val readOnly: Boolean = select == null
    private var submitted = false

    fun activate(option: Option) {
        if (submitted || select == null) return
        val chosen = rows.firstOrNull { it.option == option && !it.struckThrough } ?: return
        submitted = true
        select(chosen.option)
    }
}

/** An inline card can dispatch only Choose. A completed card has no dispatch callback. */
internal fun InteractionView.onPage(select: (Input.Choose) -> Unit): PageChoice<OptionView> = onPage(select, null)

private fun InteractionView.onPage(
    select: ((Input.Choose) -> Unit)?,
    narration: String?,
): PageChoice<OptionView> {
    val tried = options.filterTo(mutableSetOf()) { it.tried }
    val send: ((OptionView) -> Unit)? =
        select?.let { dispatch -> { selected -> dispatch(Input.Choose(index, selected.index)) } }
    return PageChoice(prompt, options, tried, narration, send)
}

/** A retry keeps the outcome on this question. The next question starts with a clean card. */
internal class PageReply(
    private val answered: InteractionView,
    val after: Int,
) {
    fun present(
        live: InteractionView?,
        narration: String?,
        select: (Input.Choose) -> Unit,
    ): PageChoice<OptionView> =
        when {
            live == null -> answered.onPage(null, narration)
            live.index == answered.index -> live.onPage(select, narration)
            else -> live.onPage(select)
        }
}
