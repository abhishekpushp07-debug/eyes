package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenSetSerializer
import studio.script.model.frozenSet

/** Several things with no order, each once. Shape of P26.05. */
@Serializable
@SerialName("set")
@ConsistentCopyVisibility
public data class SetOf private constructor(
    @Serializable(with = FrozenSetSerializer::class)
    val items: Set<Target>,
) : Target {
    public constructor(items: Collection<Target>) : this(items.frozenSet())
}
