package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import studio.kernel.Fold
import studio.script.model.FrozenSetSerializer
import studio.script.model.frozenSet

/** Keep the selected spelling for display. Equality compares the complete folded run in the same item. */
@Serializable
@SerialName("phrase")
public data class Phrase(
    val of: Target,
    val words: String,
) : Target {
    @Transient
    private val folded = Fold.normalize(words)

    override fun equals(other: Any?): Boolean = other is Phrase && of == other.of && folded == other.folded

    override fun hashCode(): Int = Pair(of, folded).hashCode()
}

/** A partial submission can contain one item. The binding compiler checks authored cardinality. */
@Serializable
@SerialName("set")
@ConsistentCopyVisibility
public data class SetOf private constructor(
    @Serializable(with = FrozenSetSerializer::class)
    val items: Set<Target>,
) : Target {
    public constructor(items: Collection<Target>) : this(items.frozenSet())
}

@Serializable
@SerialName("nothing")
public data object Nothing : Target

@Serializable
@SerialName("details")
public data class Details(
    val of: Target,
) : Target

/** Preserve the original format choice unless a reading target occurs at any depth. */
internal const val READING_MINOR = 2

internal fun Collection<InteractionDef>.readingPackMinor(): Int {
    for (interaction in this) {
        for (option in interaction.options) {
            if (option.targets.any(Target::usesReading)) return READING_MINOR
        }
    }
    return requiredMinor()
}

private fun Target.usesReading(): Boolean =
    when (this) {
        is Phrase, is SetOf, Nothing, is Details -> true
        is Target.Sequence -> items.any(Target::usesReading)
        is Target.Against -> target.usesReading()
        else -> false
    }
