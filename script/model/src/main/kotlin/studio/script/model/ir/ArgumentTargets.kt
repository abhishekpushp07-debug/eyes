package studio.script.model.ir

import kotlinx.serialization.Serializable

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

/** Closed sequences existed before argument targets. Preserve their original wire representation. */
internal fun Collection<InteractionDef>.requiredMinor(): Int =
    if (any { question -> question.options.any { option -> option.targets.any(Target::needsArgumentFormat) } }) {
        ARGUMENT_MINOR
    } else {
        ORIGINAL_MINOR
    }

private fun Target.needsArgumentFormat(): Boolean =
    when (this) {
        is Target.Against, is SetOf, is Grounds -> true
        is Target.Sequence -> openTail || items.any(Target::needsArgumentFormat)
        else -> false
    }
