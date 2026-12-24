package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.Outcome
import studio.kernel.PinId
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

/** [[simulation.season]] expectations use a one-based deadline or apply to every episode. */
public sealed interface SeasonRule {
    public val episode: Int?

    public data class PinBy(
        override val episode: Int,
        val pin: PinId,
    ) : SeasonRule

    public data class FlagImplies(
        override val episode: Int?,
        val premise: FlagId,
        val consequence: FlagId,
    ) : SeasonRule

    public data class MeterRange(
        override val episode: Int?,
        val meter: MeterId,
        val bounds: IntRange,
    ) : SeasonRule
}

public data class SimulationExpectations(
    val endings: List<SimulationRule>,
    val season: List<SeasonRule>,
)

public object SimulationRules {
    public fun read(file: Path): Outcome<List<SimulationRule>> = readAll(file).map { it.endings }

    public fun readAll(file: Path): Outcome<SimulationExpectations> {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return Outcome.Ok(SimulationExpectations(emptyList(), emptyList()))
        return TomlSource.read(file).flatMap { source ->
            val section = source.data["simulation"] ?: JsonObject(emptyMap())
            if (section !is JsonObject) return@flatMap invalid(source, "simulation")
            entries(source, section, "rules", ::parse).flatMap { endings ->
                entries(source, section, "season", ::season).map { SimulationExpectations(endings, it) }
            }
        }
    }

    private fun <T : Any> entries(
        source: TomlSource,
        section: JsonObject,
        name: String,
        parse: (JsonObject) -> T?,
    ): Outcome<List<T>> {
        val rules = section[name] ?: return Outcome.Ok(emptyList())
        if (rules !is JsonArray) return invalid(source, "simulation.$name")
        val result = mutableListOf<T>()
        rules.forEachIndexed { index, entry ->
            val rule = (entry as? JsonObject)?.let(parse) ?: return invalid(source, "simulation.$name[$index]")
            result.add(rule)
        }
        return Outcome.Ok(result.toList())
    }

    private fun season(values: JsonObject): SeasonRule? {
        val at = if ("episode" in values) episode(values) ?: return null else null
        return when (values.word("type")) {
            "pin-by" -> pinBy(values, at)
            "flag-implies" -> implication(values, at)
            "meter-range" -> range(values, at)
            else -> null
        }
    }

    private fun pinBy(
        values: JsonObject,
        at: Int?,
    ): SeasonRule? {
        if (at == null || values.keys != setOf("type", "episode", "pin")) return null
        val pin = PinId.of(values.word("pin") ?: return null).getOrNull() ?: return null
        return SeasonRule.PinBy(at, pin)
    }

    private fun implication(
        values: JsonObject,
        at: Int?,
    ): SeasonRule? {
        if (values.keys - "episode" != setOf("type", "if", "then")) return null
        val premise = parseFlag(values["if"] as? JsonPrimitive) ?: return null
        val consequence = parseFlag(values["then"] as? JsonPrimitive) ?: return null
        return SeasonRule.FlagImplies(at, premise, consequence).takeIf { premise != consequence }
    }

    private fun range(
        values: JsonObject,
        at: Int?,
    ): SeasonRule? {
        if (values.keys - "episode" != setOf("type", "meter", "min", "max")) return null
        val meter = MeterId.of(values.word("meter") ?: return null).getOrNull() ?: return null
        val min = values.number("min") ?: return null
        val max = values.number("max") ?: return null
        return SeasonRule.MeterRange(at, meter, min..max).takeIf { min <= max }
    }

    private fun JsonObject.word(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.number(key: String): Int? =
        (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull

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

    private fun episode(values: JsonObject): Int? = values.number("episode")?.takeIf { it > ZERO }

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
