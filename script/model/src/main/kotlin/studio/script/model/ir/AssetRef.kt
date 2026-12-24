package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class AssetRef(
    val id: String,
    val kind: String,
    val placeholder: Boolean,
    val aspect: String = "4:3",
    val brief: String? = null,
    val hash: String? = null,
    val op: Int? = null,
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val picture: PictureMetadata? = null,
    @IntroducedAt("1.2")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val waveform: VoicePeaks? = null,
)
