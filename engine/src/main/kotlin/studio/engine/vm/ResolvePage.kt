package studio.engine.vm

import studio.engine.world.PageResult
import studio.script.model.ir.PagePart

internal fun Execution.fill(input: Input.Fill): String? {
    if (input.page in world.pages) return "Page is already committed"
    if (input.page != world.pending.page) return "Page is not open"
    val page = pack.pages.getOrNull(input.page) ?: return "Unknown page"
    val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
    if (input.values.size != blanks.size) return "Supply one bank entry per blank"
    if (input.values.any { it !in page.bank.indices }) return "Bank index is out of range"
    val correct = blanks.indices.count { blanks[it].answer == page.bank[input.values[it]] }
    val result = PageResult(correct, blanks.size, input.values)
    world = world.copy(pages = world.pages.putting(input.page, result), pending = world.pending.copy(page = null))
    emits.add(Emit.PageCommitted(input.page, result.correct, result.total))
    advance()
    return null
}
