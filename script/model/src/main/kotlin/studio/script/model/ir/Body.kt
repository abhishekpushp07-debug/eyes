@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

@Serializable
public sealed interface Body {
    @Serializable
    @SerialName("text")
    public data class Text(
        val text: String,
    ) : Body

    @Serializable
    @SerialName("media")
    public data class Media(
        val kind: String,
        val count: Int = 1,
        val seconds: Int? = null,
        val caption: String = "",
        val transcript: String? = null,
        val assets: List<AssetId> = emptyList(),
    ) : Body

    @Serializable
    @SerialName("forward")
    public data class Forward(
        val what: String,
    ) : Body

    @Serializable
    @SerialName("doc")
    public data class Doc(
        val name: String,
        val asset: AssetId? = null,
    ) : Body
}
