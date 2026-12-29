@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/**
 * One frame of a clip, or one step of 20 milliseconds of a recording.
 * An option declares how many frames beside it still count. What the player submits says nothing about it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("moment")
public data class Moment(
    val clip: AssetId,
    val frame: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val within: Int = EXACT,
) : Target {
    init {
        require(frame >= START && within >= EXACT)
    }
}

/** From here to here. Each end may be [within] so many frames, so a stretch that merely contains the right one does not match. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("stretch")
public data class Stretch(
    val clip: AssetId,
    val from: Int,
    val to: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val within: Int = EXACT,
) : Target {
    init {
        require(from in START..to && within >= EXACT)
    }
}

/** This thing in the picture while it is there. An option names its last frame in `through`. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("regionAt")
public data class RegionAt(
    val clip: AssetId,
    val frame: Int,
    val region: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val through: Int = frame,
) : Target {
    init {
        require(frame in START..through && region.isNotBlank())
    }
}

internal const val EXACT = 0
private const val START = 0
