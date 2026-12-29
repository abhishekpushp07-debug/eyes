package studio.engine.casefile

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.query.Cases
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.StoryEvents

/**
 * The four days again, and now the story waits for his finger before each envelope opens. [marks] says which answer of a
 * sealed question is right, by its place. With [proof] the first one is asked for with a paper, and [tool] is what the story
 * waits with on the last day. All that he can say to one question is equally long, so two players who answer it
 * differently are never at different minutes.
 */
internal fun drawer(
    marks: List<ChoiceResult> = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG),
    proof: Boolean = false,
    tool: String = Cases.ENVELOPE,
): List<EpisodePack> =
    FourDays.packs.map { pack ->
        when (pack.header.episode) {
            FourDays.SECOND -> pack.asking(FourDays.DRAWER) { if (proof) it.withPapers(marks) else it.marked(marks) }
            FourDays.THIRD -> pack.asking(FourDays.ONCE) { it.marked(marks) }.equallyLong()
            FourDays.LAST -> pack.waiting(tool)
            else -> pack
        }
    }

/** What he takes of a sealed question: the first thing that he can say or show, or the second. */
internal const val THIS = 0
internal const val THAT = 1

/** The papers that both players hold on the second day. */
internal val laid: List<PinId> = listOf(PinId("P04"), PinId("P05"))

private fun EpisodePack.asking(
    words: String,
    change: (InteractionDef) -> InteractionDef,
) = with(interactions.map { if (words in it.prompt) change(it) else it })

private fun InteractionDef.marked(marks: List<ChoiceResult>): InteractionDef =
    with(options.mapIndexed { index, option -> option.marked(marks.getOrElse(index) { marks.last() }) })

private fun OptionDef.marked(mark: ChoiceResult) =
    OptionDef(label, say, mark, pins, targets, flags, meters, outcome, glyph)

/** One option for each paper, and all that comes of it as it was. */
private fun InteractionDef.withPapers(marks: List<ChoiceResult>): InteractionDef {
    val taking =
        laid.mapIndexed { index, pin ->
            val old = options[index]
            OptionDef(old.label, null, marks[index], listOf(pin), emptyList(), old.flags, old.meters, old.outcome)
        }
    return InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, prompt, anchor, taking, closesAt)
}

private fun EpisodePack.equallyLong(): EpisodePack {
    val asked = interactions.map { def -> def.with(def.options.map { it.saying(it.label.evened()) }) }
    return with(asked, direction.mapValues { Json.parseToJsonElement(it.value.toString().evened()).jsonObject })
}

private fun OptionDef.saying(words: String) =
    OptionDef(words, say, result, pins, targets, flags, meters, outcome, glyph)

private fun String.evened() = replace("somebody", "another")

/** The line before each envelope makes room for the question, so nothing else moves. */
private fun EpisodePack.waiting(tool: String): EpisodePack {
    val lines = ops.indices.filter { (ops[it] as? Op.Sys)?.event?.kind == StoryEvents.SEAL_OPENED }.map(Int::dec)
    val finger = OptionDef("Open it")
    val question =
        InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Open it.", null, listOf(finger))
    val moved = ops.mapIndexed { pc, op -> if (pc in lines) Op.Ask(interactions.size + lines.indexOf(pc)) else op }
    val asked = interactions + lines.map { question }
    check(lines.all { ops[it] is Op.Say })
    return EpisodePack(header, moved, asked, pages, pins, places, assets, direction, infoPages, tables)
}
