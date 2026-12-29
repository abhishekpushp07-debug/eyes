@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

@Serializable
public data class SpokenMarks(
    val asset: AssetId,
    val startsMs: List<Int>,
    val branch: String? = null,
)
