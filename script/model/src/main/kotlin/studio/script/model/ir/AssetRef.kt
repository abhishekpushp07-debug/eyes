@file:UseSerializers(ClockSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.StoryClock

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
    @IntroducedAt("1.3")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val details: PictureDetails? = null,
)

/** Authored file information. The revealed message provides the story date. */
@Serializable
public data class PictureDetails(
    val taken: StoryClock? = null,
    val sent: StoryClock? = null,
    val device: String? = null,
) {
    internal fun valid(): Boolean =
        if (device == null) taken != null || sent != null else device.isNotBlank() && device.none(Char::isISOControl)
}
