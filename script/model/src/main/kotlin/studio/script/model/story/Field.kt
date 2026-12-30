@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/**
 * One scene outside: a watch on a place, a walk behind somebody, a door that opens at the right minute.
 * [brief] is what the player may know before he decides. [truth] never reaches a screen before the order is given.
 */
@Serializable
public data class FieldScene(
    val brief: FieldBrief,
    val truth: FieldTruth,
    val calls: List<RadioCall> = emptyList(),
)

/** The table `field` of an episode: the number of the question a scene belongs to, and the scene. */
@Serializable
public data class FieldTable(
    val scenes: Map<Int, FieldScene>,
) {
    public companion object {
        /**
         * This table in an episode pack. A letter of a cue or a call, mended while he plays, begins no evening again. What he
         * has answered keeps its option, and an order that the scene no longer knows is laid anew.
         */
        public val TABLE: StoryTable<FieldTable> = StoryTable("field", serializer(), picture = true)
    }
}

/**
 * A short burst with a call sign. [on] names the event that sets it off, for instance `reached.gate`. Where a unit does it
 * or stands there, this unit speaks and [sign] stays empty.
 */
@Serializable
public data class RadioCall(
    @Words(false) val on: String,
    @Words val sign: String? = null,
    @Words val line: String,
    @Shows("voice") val voice: AssetId? = null,
)

@Serializable
public sealed interface FieldBrief {
    /**
     * The order holds up to [shots] moves: the clip, and the frame the player kept. The clip has [fps] frames in a second.
     * [place] is what stands on a picture that he brings back.
     */
    @Serializable
    @SerialName("watch")
    public data class Watch(
        @Shows("clip") val clip: AssetId,
        val shots: Int,
        val sights: List<Sight>,
        val fps: Int = FPS,
        val place: String? = null,
    ) : FieldBrief

    /** The same second in three forms: a frame of the clip, a still, and a line for the form without pictures. */
    @Serializable
    public data class Sight(
        val frame: Int,
        @Words val line: String,
        @Shows("image") val still: AssetId? = null,
    )

    /** The order holds one move a corner: the way taken, and `near` or `far` behind it, as [step] writes them. */
    @Serializable
    @SerialName("follow")
    public data class Follow(
        val plan: String,
        val corners: List<Corner>,
    ) : FieldBrief

    /** [cue] is all the player can read about the person in front. The right way must follow from it. */
    @Serializable
    public data class Corner(
        val at: String,
        val cue: String,
        val ways: Map<String, String>,
    )

    /** The order holds one move a unit that goes out: the door, and the unit. */
    @Serializable
    @SerialName("raid")
    public data class Raid(
        val plan: String,
        val doors: Map<String, String>,
        val units: List<Unit>,
    ) : FieldBrief

    /** [walk] is the number of minutes to each door it can reach. A door that is missing is out of reach. */
    @Serializable
    public data class Unit(
        @Words(false) val id: String,
        @Words val sign: String,
        val strength: Int,
        val walk: Map<String, Int>,
    )

    public companion object {
        public const val NEAR: String = "near"
        public const val FAR: String = "far"
        private const val FPS = 30

        public fun step(
            way: String,
            near: Boolean,
        ): String = "$way.${if (near) NEAR else FAR}"
    }
}

@Serializable
public sealed interface FieldTruth {
    /** The best kept frame decides. A frame outside every window shows nothing that helps. */
    @Serializable
    @SerialName("watch")
    public data class Watch(
        val windows: List<Window>,
    ) : FieldTruth

    @Serializable
    public data class Window(
        val from: Int,
        val to: Int,
        val degree: Degree,
    )

    /** Corners in the order of the brief. Losing sight [sight] times ends it, being noticed [patience] times spoils it. */
    @Serializable
    @SerialName("follow")
    public data class Follow(
        val corners: List<Turn>,
        val sight: Int,
        val patience: Int,
    ) : FieldTruth

    /** In a [crowded] street whoever stays far loses sight. In an empty one [eyes] notices whoever comes near. */
    @Serializable
    public data class Turn(
        val way: String,
        val crowded: Boolean,
        val eyes: String? = null,
    )

    @Serializable
    @SerialName("raid")
    public data class Raid(
        val runners: List<Runner>,
    ) : FieldTruth

    /** Leaves at [minute], tries [doors] in turn, one a minute, and stops at the first that is held. */
    @Serializable
    public data class Runner(
        @Words(false) val name: String,
        val minute: Int,
        @Words(false) val doors: List<String>,
        val strength: Int,
        val matters: Boolean = true,
    )
}
