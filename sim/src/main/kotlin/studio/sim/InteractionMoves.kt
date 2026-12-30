package studio.sim

import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

internal data class EvidenceMatch(
    val key: OptionKey,
    val right: Boolean,
)

internal data class AvailableEvidence(
    val held: List<PinId>,
    val shown: Set<PinId>,
    val aliases: Map<PinId, PinId> = emptyMap(),
)

/** Answer metadata is confined to simulation. It must not be sent to a UI selector. */
internal class InteractionMoves(
    private val index: Int,
    private val definition: InteractionDef,
    private val tried: Set<Int>,
) {
    fun <I : Any> options(
        moves: Moves<I>,
        choose: (Int) -> I?,
    ) {
        for ((number, option) in definition.options.withIndex()) {
            if (number !in tried) {
                val input = choose(number) ?: continue
                moves.option(OptionKey(index, number), false, option.result == ChoiceResult.RIGHT, input)
            }
        }
    }

    fun <I : Any> targets(
        moves: Moves<I>,
        miss: I?,
        submit: (Target) -> I?,
    ) {
        val listed =
            buildList {
                for ((number, option) in definition.options.withIndex()) {
                    if (number in tried) continue
                    val key = OptionKey(index, number)
                    val right = option.result == ChoiceResult.RIGHT
                    for (target in option.targets) {
                        val input = submit(target) ?: continue
                        add(Move(input, MoveKind.TARGET, key, right))
                    }
                }
            }
        if (listed.isNotEmpty()) moves.targets(listed, miss)
    }

    fun <I : Any> pins(
        moves: Moves<I>,
        evidence: AvailableEvidence,
        dismiss: I?,
        present: (PinId) -> I,
    ) {
        require(definition.present == Presentation.PROOF)
        val answers = mutableMapOf<PinId, EvidenceMatch>()
        for ((number, option) in definition.options.withIndex()) {
            val match = EvidenceMatch(OptionKey(index, number), option.result == ChoiceResult.RIGHT)
            option.pins.forEach { answers.putIfAbsent(it, match) }
        }
        for ((pin, source) in evidence.aliases) answers[source]?.let { answers[pin] = it }
        val exit = dismiss.takeUnless { definition.resolve == Resolution.COMMIT }
        moves.proof(evidence.held, evidence.shown, exit, answers, present)
    }
}

internal fun <I : Any> Moves<I>.page(
    page: PageDef,
    unknown: String?,
    fill: (List<String>) -> I,
) {
    val answers = page.lines.flatMap { line -> line.filterIsInstance<PagePart.Blank>().map { it.answer } }
    if (page.bank.isEmpty() || !page.bank.containsAll(answers)) return
    fill(answers, page.bank, unknown, fill)
}
