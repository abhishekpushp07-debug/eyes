package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.world.PageResult
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart

/** The bank is drawn anew whenever a line changes, so what was signed is kept by its words and never by their places. */
internal fun Execution.fill(input: Input.Fill): String? {
    if (input.page in world.pages) return "Page is already committed"
    if (input.page != world.pending.page) return "Page is not open"
    val page = pack.pages.getOrNull(input.page) ?: return "Unknown page"
    val signed = input.signed ?: page.sign(input.values) ?: return "Supply one bank entry per blank"
    val values = page.words(signed).map(page.bank::indexOf).toPersistentList()
    val result = PageResult(signed.count(String::isEmpty), signed.size, values, signed)
    world = world.copy(pages = world.pages.putting(input.page, result), pending = world.pending.copy(page = null))
    emits.add(Emit.PageCommitted(input.page, result.correct, result.total))
    advance()
    return null
}

/** Blank by blank what he chose, and nothing where he chose right. */
private fun PageDef.sign(values: List<Int>): PersistentList<String>? {
    val answers = answers()
    if (values.size != answers.size || values.any { it !in bank.indices }) return null
    return answers
        .mapIndexed {
            place,
            answer,
            ->
            bank[values[place]].takeIf { it != answer }.orEmpty()
        }.toPersistentList()
}

/** A signed page as it reads today. What was right stays right, also when the answer was corrected since. */
internal fun PageDef.words(signed: List<String>): PersistentList<String> =
    answers()
        .mapIndexed { place, answer -> signed.getOrNull(place).orEmpty().ifEmpty { answer } }
        .toPersistentList()

private fun PageDef.answers(): List<String> = lines.flatten().filterIsInstance<PagePart.Blank>().map { it.answer }
