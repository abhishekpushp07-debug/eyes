package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Names a claim within a single authored argument. */
@Serializable
@JvmInline
public value class ClaimId(
    public val value: String,
) {
    init {
        require(value.isNotBlank())
    }
}

internal const val ORIGINAL_MINOR = 0
internal const val ARGUMENT_MINOR = 1
internal const val STORY_MINOR = 2

/** The lowest reader that can play this. Closed sequences existed before argument targets and keep the original wire form. */
internal fun requiredMinor(
    interactions: Collection<InteractionDef>,
    tables: Map<String, JsonObject>,
): Int =
    when {
        tables.any { it.value.isNotEmpty() } -> STORY_MINOR
        interactions.any { question -> question.options.any { it.targets.any(Target::needsArgumentFormat) } } -> ARGUMENT_MINOR
        else -> ORIGINAL_MINOR
    }

private fun Target.needsArgumentFormat(): Boolean =
    when (this) {
        is Target.Against -> true
        is Target.Sequence -> openTail || items.any(Target::needsArgumentFormat)
        else -> false
    }
