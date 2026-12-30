package studio.app.walk.hands

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.app.walk.Asked
import studio.app.walk.Lost
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.recordIn

/** The name of the paper that lies open to the player, and the words that stand where [target] points. */
internal fun Asked.passage(target: Target): Pair<String, String> {
    val (id, number) =
        when (target) {
            is LogRowTarget -> target.file to target.number
            is Target.Line -> target.file to target.number
            else -> throw Lost("No paper holds a ${target::class.simpleName}")
        }
    val open = files()
    val paper =
        open.firstOrNull { it.id == id }
            ?: throw Lost("The paper that answers does not lie open. Open are ${open.map { it.details.name }}")
    val words = lines(paper).getOrNull(number.dec()) ?: throw Lost("\"${paper.details.name}\" has no line $number")
    return paper.details.name to words
}

private fun Asked.lines(paper: FileDef): List<String> =
    when (val source = paper.source) {
        is FileContent.Log -> {
            FileContent.Log.Table
                .read(pack.direction[source.recordIn(pack.header)])
                ?.rows
                .orEmpty()
                .map { "${it.time.format()} · ${it.label}" }
        }

        is FileContent.Document -> {
            (pack.direction[source.recordIn(pack.header)]?.get("pages") as? JsonArray)
                .orEmpty()
                .flatMap { (it as? JsonPrimitive)?.content.orEmpty().lines() }
        }

        else -> {
            emptyList()
        }
    }
