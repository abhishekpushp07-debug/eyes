package studio.engine.sitting

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.paper.WrittenPaper
import studio.engine.vm.choiceDirection
import studio.kernel.Fold
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.Side

/** The words every claim of a question stands on. They stay in here: a screen never learns which line matters. */
internal fun EpisodePack.claims(ask: Int): Map<ClaimId, String> {
    val rows = choiceDirection(ask)?.get("claim") as? JsonArray ?: return emptyMap()
    return buildMap {
        for (row in rows) {
            val id = (row as? JsonObject)?.text("id") ?: continue
            val quote = row.text("from")?.substringAfter('"')?.substringBeforeLast('"') ?: continue
            put(ClaimId(id), quote)
        }
    }
}

internal fun WrittenPaper.Line.holds(quote: String): Boolean {
    val key = Fold.normalize(quote)
    return mark == null && key.isNotEmpty() && key in Fold.normalize(text)
}

/** Something the other side has said. The bench is nobody's side. */
internal fun Sitting.opposes(line: WrittenPaper.Line): Boolean {
    val side = seats.firstOrNull { it.who == line.by }?.side
    return line.mark == null && (side == Side.THEIRS || side == Side.WITNESS)
}

private fun JsonObject.text(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
