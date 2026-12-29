package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/** One line of the information panel: when it was made, where, on which device, or whether it was edited. */
@Serializable
@SerialName("detail")
public data class DetailTarget(
    @Serializable(with = AssetIdSerializer::class)
    val asset: AssetId,
    val field: String,
) : Target {
    init {
        require(field.isNotBlank())
    }
}
