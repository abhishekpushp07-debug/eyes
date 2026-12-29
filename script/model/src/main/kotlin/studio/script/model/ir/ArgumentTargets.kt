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
    ops: Collection<Op>,
    interactions: Collection<InteractionDef>,
    tables: Map<String, JsonObject>,
): Int {
    if (tables.any { it.value.isNotEmpty() } || ops.any { it is Op.Say && it.meta.sendsItself }) return STORY_MINOR
    return interactions.maxOfOrNull { question ->
        question.options.maxOfOrNull { option -> option.targets.maxOfOrNull(Target::minor) ?: ORIGINAL_MINOR }
            ?: ORIGINAL_MINOR
    } ?: ORIGINAL_MINOR
}

// Exhaustive, so that a new form decides which reader it asks for.
private fun Target.minor(): Int {
    val own =
        when (this) {
            is Target.Against -> ARGUMENT_MINOR

            is Target.Sequence -> if (openTail) ARGUMENT_MINOR else ORIGINAL_MINOR

            is Target.Pick, is Target.Message, is Target.Pin, is Target.Hotspot, is Target.Time, is Target.File,
            is Target.Line, is Target.Thread, is Target.App, is Target.Text, is InfoTarget, is LogRowTarget,
            -> ORIGINAL_MINOR

            is Phrase, is SetOf, is Nothing, is Details, is ControlTarget, is Moment, is Stretch, is RegionAt,
            is ContactTarget, is SpanTarget, is DetailTarget, is ClauseTarget, is PostTarget, is CommentTarget,
            is Grounds,
            -> STORY_MINOR
        }
    return maxOf(own, parts().maxOfOrNull(Target::minor) ?: ORIGINAL_MINOR)
}
