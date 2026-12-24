@file:UseSerializers(MeterIdSerializer::class, CardIdSerializer::class)

package studio.script.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.CardId
import studio.kernel.MeterId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ValidationScope
import studio.kernel.validate
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

@Serializable
// Keep all six authored meter fields in the flat manifest format.
@Suppress("LongParameterList")
public data class MeterDef(
    val id: MeterId,
    val up: String,
    val down: String,
    val start: Int,
    val min: Int,
    val max: Int,
) {
    public fun clamp(value: Int): Int = value.coerceIn(min, max)

    public fun apply(
        value: Int,
        token: String,
    ): Int {
        val bounded = clamp(value)
        return when {
            token == up && bounded < max -> bounded.inc()
            token == down && bounded > min -> bounded.dec()
            else -> bounded
        }
    }
}

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
@Serializable
public data class ProofRules(
    val patience: Int = DEFAULT_PATIENCE,
    val unlistedCostsPatience: Boolean = true,
    val resetEachEpisode: Boolean = true,
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val hint: Hint = Hint.Subtle,
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val showOptions: Boolean = false,
) {
    @Serializable
    public enum class Hint {
        @SerialName("none")
        None,

        @SerialName("subtle")
        Subtle,

        @SerialName("explicit")
        Explicit,
    }
}

@Serializable
public data class CardSeriesDef(
    val id: CardId,
    val label: String,
    val pattern: String,
    val total: Int,
) {
    public fun validate(): Outcome<CardSeriesDef> =
        validate {
            checkPattern(pattern, "pattern", card = true)
            this@CardSeriesDef
        }
}

@Serializable
public data class EventPatternDef(
    val kind: String,
    val pattern: String,
) {
    public fun validate(): Outcome<EventPatternDef> =
        validate {
            checkPattern(pattern, "pattern")
            this@EventPatternDef
        }
}

/** Optional defaults for bound tools. Choices can replace feedback, access and cost independently. */
@Serializable
public data class ToolMisses(
    val compare: Rule? = null,
    val cross: Rule? = null,
    val search: Rule? = null,
) {
    @OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
    @Serializable
    public data class Rule(
        val line: String? = null,
        val limit: Int? = null,
        val optionPolicy: String? = null,
        val optionDelayMs: Int? = null,
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val cost: Int? = null,
    )

    public operator fun get(tool: String?): Rule? =
        when (tool) {
            "compare" -> compare
            "cross" -> cross
            "search" -> search
            else -> null
        }
}

internal fun ValidationScope.checkRules(title: TitleManifest) {
    checkToolMisses(title.toolMiss)
    checkApps(title.apps)
    uniqueIds("meters", title.meters.map { it.id })
    uniqueIds("cardSeries", title.cardSeries.map { it.id })
    title.meters.forEachIndexed { index, meter ->
        val valid = meter.start in meter.min..meter.max && meter.up != meter.down
        check(valid, ProblemCode.SEMANTIC_METER_RANGE, fieldRef("meters[$index].start")) {
            "Meter ${meter.id} needs a start within its bounds and two different tokens"
        }
    }
    title.cardSeries.forEachIndexed { index, series ->
        checkPattern(series.pattern, "cardSeries[$index].pattern", card = true)
    }
    title.eventPatterns.forEachIndexed { index, event ->
        checkPattern(event.pattern, "eventPatterns[$index].pattern")
    }
}

private fun ValidationScope.checkPattern(
    pattern: String,
    path: String,
    card: Boolean = false,
) {
    val error =
        try {
            Pattern.compile(pattern)
            if (card) verifyCardGroups(pattern)
            null
        } catch (invalid: PatternSyntaxException) {
            invalid.description
        } catch (missing: IllegalArgumentException) {
            missing.message ?: "Card pattern requires the named groups n and text"
        }
    check(error == null, ProblemCode.SEMANTIC_PATTERN_INVALID, fieldRef(path)) {
        "Invalid regular expression in $path: $error"
    }
}

private fun verifyCardGroups(pattern: String) {
    // A leading empty alternative guarantees a match without evaluating the writer's expression.
    // The regex engine can then distinguish a missing group from an unmatched declared group.
    val matcher = Pattern.compile("|$pattern").matcher("")
    matcher.matches()
    matcher.start("n")
    matcher.start("text")
}

private const val DEFAULT_PATIENCE = 3
private const val SINGLE_MODE = 1
private const val FREE = 0
private const val MINIMUM_POSITIVE = 1

private fun ValidationScope.checkToolMisses(defaults: ToolMisses) {
    for (kind in listOf("compare", "cross", "search")) {
        val rule = defaults[kind] ?: continue
        val modes = listOfNotNull(rule.limit, rule.optionPolicy, rule.optionDelayMs)
        check(modes.size <= SINGLE_MODE, ProblemCode.BIND_INVALID, fieldRef("toolMiss.$kind")) {
            "Choose just one list rule for $kind"
        }
        check(
            rule.optionPolicy in setOf(null, "always", "never"),
            ProblemCode.BIND_INVALID,
            fieldRef("toolMiss.$kind.optionPolicy"),
        ) {
            "The list rule for $kind must be always or never"
        }
        check(
            rule.optionDelayMs == null || rule.optionDelayMs >= MINIMUM_POSITIVE,
            ProblemCode.BIND_INVALID,
            fieldRef("toolMiss.$kind.optionDelayMs"),
        ) {
            "The list delay for $kind must be positive"
        }
        check(
            rule.limit == null || rule.limit >= MINIMUM_POSITIVE,
            ProblemCode.BIND_INVALID,
            fieldRef("toolMiss.$kind.limit"),
        ) {
            "The missed attempt limit for $kind must be positive"
        }
        check(rule.cost == null || rule.cost >= FREE, ProblemCode.BIND_INVALID, fieldRef("toolMiss.$kind.cost")) {
            "The miss cost for $kind cannot be negative"
        }
        check(rule.line == null || rule.line.isNotBlank(), ProblemCode.BIND_INVALID, fieldRef("toolMiss.$kind.line")) {
            "The missed attempt message for $kind cannot be blank"
        }
    }
}
