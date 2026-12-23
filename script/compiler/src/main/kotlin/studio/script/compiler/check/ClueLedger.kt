package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.script.compiler.read.TomlSource
import java.nio.file.Path

/** Private metadata stays local. Only the ordinal and episode may appear in rule results. */
public object ClueLedger {
    public fun check(
        raw: Map<Int, String>,
        path: Path,
    ): List<RuleResult> {
        val entries = read(path) ?: return listOf(privateRuleFailure("clue"))
        return entries.mapIndexed { index, entry ->
            val n = index.inc()
            val found = raw[entry.episode]?.contains(entry.fragment) == true
            val detail = if (found) null else "clue $n: not found in episode ${entry.episode}"
            RuleResult("clue.$n", entry.episode, found, detail = detail)
        }
    }

    internal fun labels(path: Path): List<String> = read(path).orEmpty().map { it.label }

    private fun read(path: Path): List<Clue>? {
        val rows = privateRows(path, "clues") ?: return null
        return rows.map {
            val episode = (it["episode"] as? JsonPrimitive)?.intOrNull ?: return null
            val fragment = it.privateString("fragment") ?: return null
            val label = it.privateString("label") ?: return null
            Clue(episode, fragment, label)
        }
    }

    private class Clue(
        val episode: Int,
        val fragment: String,
        val label: String,
    )
}

internal fun privateRows(
    path: Path,
    key: String,
): List<JsonObject>? {
    val data = TomlSource.read(path).getOrNull()?.data ?: return null
    val rows = data[key] as? JsonArray ?: return null
    if (rows.isEmpty()) return null
    return rows.map { it as? JsonObject ?: return null }
}

internal fun JsonObject.privateString(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content

internal fun privateRuleFailure(kind: String): RuleResult =
    RuleResult("$kind.input", null, false, detail = "Missing or invalid private $kind rules.")
