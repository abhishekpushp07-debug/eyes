@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId

@Serializable
public data class OpeningFilm(
    val asset: AssetId,
    val words: AssetId,
    val seen: AssetId,
)
