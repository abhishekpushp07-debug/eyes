package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.nio.file.Path

/** Each private table defines a character, an episode range and five ordered checks. */
public object Guards {
    public fun check(
        raw: Map<Int, String>,
        path: Path,
    ): List<RuleResult> {
        val rows = privateRows(path, "guards") ?: return listOf(privateRuleFailure("guard"))
        val specs =
            try {
                rows.map(::GuardSpec)
            } catch (_: IllegalArgumentException) {
                return listOf(privateRuleFailure("guard"))
            }
        return specs.flatMap { it.check(raw) }
    }
}

private class GuardSpec(
    row: JsonObject,
) {
    private val first = row.number("first")
    private val last = row.number("last")
    private val name = Regex(requireNotNull(row.privateString("name")))
    private val own = Regex(requireNotNull(row.privateString("own")))
    private val speakers = row.strings("speakers")
    private val mention = Regex(requireNotNull(row.privateString("mention")))
    private val tool = Regex(requireNotNull(row.privateString("tool")))
    private val toolName = Regex(requireNotNull(row.privateString("toolName")))
    private val words = Regex(requireNotNull(row.privateString("words")), RegexOption.IGNORE_CASE)
    private val phrases = row.strings("phrases")
    private val ownPhrases = row.strings("ownPhrases")

    init {
        require(first <= last)
    }

    fun check(raw: Map<Int, String>): List<RuleResult> {
        val episodes = raw.keys.filter { it in first..last }.sorted()
        if (episodes.isEmpty()) return listOf(privateRuleFailure("guard"))
        return episodes.flatMap { episode ->
            tests(raw.getValue(episode)).mapIndexed { index, passed ->
                RuleResult("guard.${index.inc()}", episode, passed)
            }
        }
    }

    private fun tests(text: String): List<Boolean> {
        val visible = text.lineSequence().filterNot { it.startsWith("# ") }.toList()
        val spoken = visible.filter { own.matchAt(it, START) != null }
        val named = visible.any(name::containsMatchIn)
        val speakerSafe =
            visible.none { line ->
                speakers.any { token -> token in line } && mention.containsMatchIn(line)
            }
        val toolSafe =
            visible.none { line ->
                line.startsWith("? ") && tool.containsMatchIn(line) && toolName.containsMatchIn(line)
            }
        val speechSafe = spoken.none(words::containsMatchIn)
        val joined = spoken.joinToString(" ")
        val phraseSafe = phrases.none { it in text } && ownPhrases.none { it in joined }
        return listOf(named, speakerSafe, toolSafe, speechSafe, phraseSafe)
    }

    private companion object {
        const val START = 0
    }
}

private fun JsonObject.number(key: String): Int = requireNotNull((this[key] as? JsonPrimitive)?.intOrNull)

private fun JsonObject.strings(key: String): List<String> =
    requireNotNull(this[key] as? JsonArray).map {
        val text = requireNotNull(it as? JsonPrimitive)
        require(text.isString && text.content.isNotBlank())
        text.content
    }
