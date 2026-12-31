package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.story.EndingTable.Settled

/** What is told at [ref]: to everybody who comes by, or only to whoever gives the answer [option]. */
internal class SaidWords(
    val ref: SourceRef,
    text: String,
    val option: Int? = null,
) {
    val words: Set<String> = Fold.normalize(text).split(' ').toSet()
}

/**
 * An answer on a card is an offer. Whoever takes it says it, and hears what comes of it. All others have only read it among
 * answers that can be wrong, and that is no knowledge.
 */
internal fun Item.saidWords(): List<SaidWords> =
    if (this is Item.Choice) {
        options.mapIndexed { index, it -> SaidWords(ref, "${it.label}\n${it.outcome}", index) } + SaidWords(ref, prompt)
    } else {
        listOf(SaidWords(ref, said()))
    }

/** That he gave the answer after which this is told. Null when it is told to everybody. */
internal fun LoweredEpisode.chosen(said: SaidWords): Fact? {
    val asked =
        pack.ops
            .zip(sources.refs)
            .find { (op, ref) -> op is Op.Ask && ref == said.ref }
            ?.first as? Op.Ask
    return said.option?.let { option ->
        asked?.let { Fact.Chose(Settled(pack.header.episode, it.interaction, option)) }
    }
}
