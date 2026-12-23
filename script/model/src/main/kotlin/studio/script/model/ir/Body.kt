@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

@Serializable
public sealed interface Body {
    @Serializable
    @SerialName("text")
    public data class Text(
        val text: String,
    ) : Body

    @Serializable
    @SerialName("media")
    @ConsistentCopyVisibility
    @Suppress("LongParameterList")
    public data class Media private constructor(
        val kind: String,
        val count: Int = 1,
        val seconds: Int? = null,
        val caption: String = "",
        val transcript: String? = null,
        @Serializable(with = FrozenListSerializer::class)
        val assets: List<AssetId> = emptyList(),
    ) : Body {
        @Suppress("LongParameterList")
        public constructor(
            kind: String,
            count: Int = 1,
            seconds: Int? = null,
            caption: String = "",
            transcript: String? = null,
            assets: Collection<AssetId> = emptyList(),
        ) : this(kind, count, seconds, caption, transcript, assets.frozenList())
    }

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
