package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item

/** Route only the selected option's source. Skipped questions never select an option. */
internal fun deliveryRoutes(
    choices: List<ReadingBinding.Bound>,
    player: ContactId,
    resolve: (String) -> ContactId?,
    members: (Item.Choice) -> Map<ThreadId, Set<ContactId>>,
): Outcome<Map<SourceRef, List<DeliverBinding.Step>>> {
    val routes = mutableMapOf<SourceRef, List<DeliverBinding.Step>>()
    val seen = mutableSetOf<SourceRef>()
    for ((choice) in choices) {
        val item = choice.item
        for (option in item.options) {
            if (!seen.add(option.ref)) {
                val issue = invalid(option.ref, "Duplicate option source", ProblemCode.BIND_DUPLICATE_KEY)
                return Outcome.Err(listOf(issue))
            }
        }
        if (choice.block.children("option").none { it.children("deliver").isNotEmpty() }) continue
        when (val plan = DeliverBinding.bind(item, choice.block, player, resolve, members(item))) {
            is Outcome.Err -> return plan
            is Outcome.Ok -> for ((index, steps) in plan.value) routes[item.options[index].ref] = steps
        }
    }
    return Outcome.Ok(routes)
}
