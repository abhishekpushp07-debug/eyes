package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/**
 * What a case stands on. Each of [legs] is one ground, and [SetOf.enough] papers of it hold it. It is only ever declared;
 * the player submits a [SetOf]. With [lacking] it describes the case in which that ground is the first that nothing holds.
 * Without legs it takes whatever he lays, which a sealed case needs.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("grounds")
@ConsistentCopyVisibility
public data class Grounds private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val legs: List<SetOf>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val lacking: Int? = null,
) : Target {
    public constructor(legs: Collection<SetOf>, lacking: Int? = null) : this(legs.frozenList(), lacking)

    init {
        require(lacking == null || lacking in legs.indices)
    }

    /** One way to lay it from what [change] finds. Null when he does not hold enough, or when anything would do. */
    internal fun laid(change: (Target) -> Target?): SetOf? {
        val empty = lacking?.let(legs::get)?.items.orEmpty()
        val papers = mutableSetOf<Target>()
        for ((index, leg) in legs.withIndex()) {
            val found = (leg.items - empty).mapNotNull(change).take(leg.enough)
            if (found.size < leg.enough && (lacking == null || index < lacking)) return null
            papers.addAll(found)
        }
        return if (papers.isEmpty()) null else SetOf(papers)
    }
}
