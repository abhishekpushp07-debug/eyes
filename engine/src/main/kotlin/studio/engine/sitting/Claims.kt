package studio.engine.sitting

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.paper.WrittenPaper
import studio.engine.vm.choiceDirection
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import java.text.Normalizer
import java.util.Locale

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
    val words = quote.asItStands()
    return mark == null && words.isNotEmpty() && words in text.asItStands()
}

/**
 * Words that stand on the screen. Only capitals and spaces are levelled: a vowel sign or a currency sign makes another word
 * of it. The fold of the typed search drops both.
 */
internal fun String.asItStands(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .trim()
        .replace(spaces, " ")

private val spaces = Regex("""\s+""")

private fun JsonObject.text(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
