package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/**
 * What a case stands on. Each of [legs] is one ground, held by any of its papers. It is only ever declared; the player
 * submits a [SetOf]. With [lacking] it describes the case in which that ground is the first that nothing holds.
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
}
