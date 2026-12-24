package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/** A one-based row in the file's original register. Sorting or scrolling never changes its identity. */
@Serializable
@SerialName("row")
public data class LogRowTarget(
    @Serializable(with = AssetIdSerializer::class)
    val file: AssetId,
    val number: Int,
) : Target
