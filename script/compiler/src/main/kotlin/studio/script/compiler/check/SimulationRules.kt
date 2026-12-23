package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

/** Authored under [[simulation.rules]]. Static title checks do not evaluate campaign properties. */
public sealed interface SimulationRule {
    public data class ExactlyOneOf(
        val episode: Int,
        val flags: Set<FlagId>,
    ) : SimulationRule

    public data class NeverTogether(
        val first: FlagId,
        val second: FlagId,
    ) : SimulationRule

    public data class AlwaysBy(
        val episode: Int,
        val flag: FlagId,
    ) : SimulationRule
}

public object SimulationRules {
    public fun read(file: Path): Outcome<List<SimulationRule>> {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return Outcome.Ok(emptyList())
        return TomlSource.read(file).flatMap(::decode)
    }

    private fun decode(source: TomlSource): Outcome<List<SimulationRule>> {
        val section = source.data["simulation"] ?: return Outcome.Ok(emptyList())
        if (section !is JsonObject) return invalid(source, "simulation")
        val rules = section["rules"] ?: return Outcome.Ok(emptyList())
        if (rules !is JsonArray) return invalid(source, "simulation.rules")
        val result = mutableListOf<SimulationRule>()
        rules.forEachIndexed { index, entry ->
            val rule = (entry as? JsonObject)?.let(::parse) ?: return invalid(source, "simulation.rules[$index]")
            result.add(rule)
        }
        return Outcome.Ok(result.toList())
    }

    private fun parse(values: JsonObject): SimulationRule? {
        val type = (values["type"] as? JsonPrimitive)?.content
        return when (type) {
            "exactly-one-of" -> {
                exact(values)
            }

            "never-together" -> {
                if (values.keys != setOf("type", "flags")) return null
                val flags = flags(values)?.takeIf { it.size == PAIR } ?: return null
                SimulationRule.NeverTogether(flags.first(), flags.last())
            }

            "always-by" -> {
                if (values.keys != setOf("type", "episode", "flag")) return null
                val at = episode(values) ?: return null
                val flag = parseFlag(values["flag"] as? JsonPrimitive) ?: return null
                SimulationRule.AlwaysBy(at, flag)
            }

            else -> {
                null
            }
        }
    }

    private fun exact(values: JsonObject): SimulationRule? {
        if (values.keys != setOf("type", "episode", "flags")) return null
        val at = episode(values) ?: return null
        val flags = flags(values) ?: return null
        return SimulationRule.ExactlyOneOf(at, flags.toSet())
    }

    private fun episode(values: JsonObject): Int? =
        (values["episode"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it > ZERO }

    private fun flags(values: JsonObject): List<FlagId>? {
        val raw = values["flags"] as? JsonArray ?: return null
        val flags = raw.map { parseFlag(it as? JsonPrimitive) ?: return null }
        return flags.takeIf { it.isNotEmpty() && it.distinct().size == it.size }
    }

    private fun parseFlag(raw: JsonPrimitive?): FlagId? =
        raw?.takeIf { it.isString }?.let { FlagId.of(it.content).getOrNull() }

    private fun invalid(
        source: TomlSource,
        path: String,
    ): Outcome.Err {
        val ref = SourceRef("rules.toml", source.line(path))
        return Outcome.Err(
            listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, "Invalid simulation rule", ref)),
        )
    }

    private const val ZERO = 0
    private const val PAIR = 2
}
