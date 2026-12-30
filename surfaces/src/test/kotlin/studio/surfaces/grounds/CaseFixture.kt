package studio.surfaces.grounds

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.Cases
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

internal const val CASE_PAPERS = 3
internal const val MISS_LINE = "And what is this?"
private const val ASKED = 0

/** A room, a line in it, three papers, and a question that stands on them. */
internal fun caseFixture(source: EpisodePack): EpisodePack {
    val pins = source.pins.take(CASE_PAPERS)
    val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
    val line = Op.Say(source.ops.firstNotNullOf { (it as? Op.Say)?.from }, Body.Text("Sit down."))
    val ops = listOf(room, line) + pins.map { Op.Grant(it.id) } + Op.Ask(ASKED) + Op.Lock("End", true)
    val options =
        listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).mapIndexed { index, result ->
            val ground = SetOf(setOf(Target.Pin(pins[index].id)))
            OptionDef("Way $index", result = result, targets = listOf(Grounds(listOf(ground))))
        }
    val case = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "It was so.", null, options)
    val direction =
        mapOf(
            "choice.${ops.indexOfFirst { it is Op.Ask }}" to
                JsonObject(
                    mapOf("missLine" to JsonPrimitive(MISS_LINE)),
                ),
        )
    return EpisodePack(source.header, ops, listOf(case), pins = pins, direction = direction).withHashes()
}
