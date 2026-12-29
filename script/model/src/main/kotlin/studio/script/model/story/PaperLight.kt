@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import kotlin.math.abs
import kotlin.math.hypot

/** The three places where the lamp can lie flat beside the sheet. The player's own hand is in the way below. */
@Serializable
public enum class PaperLight {
    @SerialName("left")
    LEFT,

    @SerialName("top")
    TOP,

    @SerialName("right")
    RIGHT,
}

/** Where the lamp stands above the sheet. The middle is overhead, the rim of the circle is as low as it goes. */
public data class LampSpot(
    val x: Double,
    val y: Double,
) {
    /** Only a low lamp throws shadows into a dent. */
    public val low: Boolean get() = hypot(x, y) >= LOW

    public val side: PaperLight
        get() =
            when {
                y < MIDDLE && abs(y) >= abs(x) -> PaperLight.TOP
                x < MIDDLE -> PaperLight.LEFT
                else -> PaperLight.RIGHT
            }

    public companion object {
        private const val MIDDLE = 0.0
        private const val LOW = 0.6
        private const val RIM = 1.0
        public val OVERHEAD: LampSpot = LampSpot(MIDDLE, MIDDLE)

        /** The spot of each still. A phone without the shader moves between these and nothing else. */
        public fun of(side: PaperLight): LampSpot =
            when (side) {
                PaperLight.LEFT -> LampSpot(-RIM, MIDDLE)
                PaperLight.TOP -> LampSpot(MIDDLE, -RIM)
                PaperLight.RIGHT -> LampSpot(RIM, MIDDLE)
            }
    }
}

/** Words pressed into the sheet by a pen on the page above, and the sides from which a low lamp shows them. */
@Serializable
@ConsistentCopyVisibility
public data class PaperDent private constructor(
    val id: String,
    val text: String,
    val place: PaperBox,
    @Serializable(with = FrozenListSerializer::class)
    val sides: List<PaperLight> = PaperLight.entries,
) {
    public constructor(id: String, text: String, place: PaperBox, sides: Collection<PaperLight> = PaperLight.entries) :
        this(id, text, place, sides.frozenList())

    internal fun valid(): Boolean = id.isNotBlank() && text.isNotBlank() && place.valid() && sides.isNotEmpty()
}

/** One height picture for the shader and the same sheet lit from three sides for every other phone. */
@Serializable
@ConsistentCopyVisibility
public data class PaperRelief private constructor(
    @property:Shows("image") val map: AssetId,
    @property:Shows("image") val left: AssetId,
    @property:Shows("image") val top: AssetId,
    @property:Shows("image") val right: AssetId,
    @Serializable(with = FrozenListSerializer::class)
    val dents: List<PaperDent>,
) {
    public constructor(map: AssetId, stills: Map<PaperLight, AssetId>, dents: Collection<PaperDent>) : this(
        map,
        stills.getValue(PaperLight.LEFT),
        stills.getValue(PaperLight.TOP),
        stills.getValue(PaperLight.RIGHT),
        dents.frozenList(),
    )

    public fun still(side: PaperLight): AssetId =
        when (side) {
            PaperLight.LEFT -> left
            PaperLight.TOP -> top
            PaperLight.RIGHT -> right
        }

    /** What can be read now. Shader and stills ask this one question, so every phone agrees. */
    public fun shown(lamp: LampSpot): List<PaperDent> =
        if (lamp.low) dents.filter { lamp.side in it.sides } else emptyList()

    internal fun valid(): Boolean = dents.all(PaperDent::valid) && dents.map(PaperDent::id).distinctOnly()
}

/** Something inside or behind the sheet that a lamp behind the page brings up. */
@Serializable
@Suppress("LongParameterList") // One record of the writer, no behaviour hides in it.
public data class PaperLayer(
    val id: String,
    val kind: Kind,
    @property:Shows("image") val picture: AssetId,
    /** What can be read or seen there, for everybody who does not see the picture. */
    val text: String,
    val place: PaperBox,
    /** Strength of the lamp, in per cent, at which the layer begins to show and at which it stands clear. */
    val from: Int = FIRST,
    val clear: Int = LAST,
) {
    /** 0 is hidden and 1 stands clear. */
    public fun strength(lamp: Int): Float = ((lamp - from).toFloat() / (clear - from)).coerceIn(HIDDEN, SOLID)

    /** A thing can be pointed at from the moment it can be made out. */
    public fun readable(lamp: Int): Boolean = strength(lamp) >= HALF

    internal fun valid(): Boolean =
        id.isNotBlank() && text.isNotBlank() && place.valid() && from in FIRST until clear && clear <= LAST

    @Serializable
    public enum class Kind {
        @SerialName("watermark")
        WATERMARK,

        @SerialName("second-ink")
        SECOND_INK,

        @SerialName("rubbed-out")
        RUBBED_OUT,

        @SerialName("back")
        BACK,
    }

    public companion object {
        private const val FIRST = 0
        private const val LAST = 100
        private const val HIDDEN = 0f
        private const val HALF = 0.5f
        private const val SOLID = 1f
    }
}

@Serializable
@ConsistentCopyVisibility
public data class PaperLayers private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val layers: List<PaperLayer>,
) {
    public constructor(layers: Collection<PaperLayer>) : this(layers.frozenList())

    public fun shown(lamp: Int): List<PaperLayer> = layers.filter { it.readable(lamp) }

    internal fun valid(): Boolean =
        layers.isNotEmpty() && layers.all(PaperLayer::valid) && layers.map(PaperLayer::id).distinctOnly()
}
