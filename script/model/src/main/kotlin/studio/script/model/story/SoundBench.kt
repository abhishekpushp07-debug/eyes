@file:UseSerializers(AssetIdSerializer::class, ClockSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.ClockSerializer
import studio.script.model.ir.Target

/** The sounds of a recording that ship apart, so that the player can turn one down and hear another. */
@Serializable
public enum class LayerKind { VOICE, ROOM, BEHIND }

@Serializable
public enum class SoundSide { LEFT, MIDDLE, RIGHT }

/** One layer: its channels in the shipped file, the same number twice for a layer without sides, and its own picture. No two layers share one. */
@Serializable
public data class SoundLayer(
    val kind: LayerKind,
    val left: Int,
    val right: Int,
    val picture: AssetId,
) {
    public val channels: Set<Int> get() = setOf(left, right)
}

/**
 * Something to be heard, for a player who cannot hear it. [text] says what it sounds like and never what it proves.
 * [channel] is where the sound really is in the file; from it follow its layer and its side. Null is the whole recording.
 */
@Serializable
@OptIn(ExperimentalSerializationApi::class)
public data class SoundMark(
    val id: String,
    val fromMs: Long,
    val toMs: Long,
    val text: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val channel: Int? = null,
) {
    public fun during(ms: Long): Boolean = ms in fromMs until toMs
}

/** An hour the player can already know. It exists for him only once [source] has been shown. */
@Serializable
public data class SoundHour(
    @property:Words(false)
    val id: String,
    @property:Words
    val text: String,
    val clock: StoryClock,
    val source: Target,
)

/** A voice note the player can take apart. [note] is the recording of the story, [file] the same minutes in layers. */
@Serializable
@ConsistentCopyVisibility
public data class SoundBench private constructor(
    val note: AssetId,
    val file: AssetId,
    val lengthMs: Long,
    @Serializable(with = FrozenListSerializer::class)
    val layers: List<SoundLayer>,
    @Serializable(with = FrozenListSerializer::class)
    val marks: List<SoundMark>,
) {
    public constructor(
        note: AssetId,
        file: AssetId,
        lengthMs: Long,
        layers: Collection<SoundLayer>,
        marks: Collection<SoundMark>,
    ) : this(note, file, lengthMs, layers.frozenList(), marks.frozenList())

    public fun layer(mark: SoundMark): SoundLayer? =
        layers.firstOrNull {
            mark.channel == it.left ||
                mark.channel == it.right
        }

    public fun side(mark: SoundMark): SoundSide {
        val layer = layer(mark)
        return when {
            layer == null || layer.left == layer.right -> SoundSide.MIDDLE
            mark.channel == layer.left -> SoundSide.LEFT
            else -> SoundSide.RIGHT
        }
    }

    /** A pack is checked when it is made. This guards the phone against a damaged one: such a bench is not offered. */
    public fun valid(): Boolean =
        lengthMs > START && lengthMs <= MAX_MS && layers.isNotEmpty() &&
            layers.distinctBy { it.kind }.size == layers.size &&
            apart() && marks.distinctBy { it.id }.size == marks.size && marks.all(::sound)

    private fun apart(): Boolean {
        val used = layers.flatMap { it.channels }
        return used.size == used.toSet().size && used.all { it in FIRST until CHANNELS }
    }

    private fun sound(mark: SoundMark): Boolean =
        mark.text.isNotBlank() && mark.fromMs in START until mark.toMs && mark.toMs <= lengthMs &&
            (mark.channel == null || layer(mark) != null)

    public companion object {
        /** One column of the picture, one packet of the sound file and one frame of an answer are the same 20 ms. */
        public const val FRAME_MS: Int = 20
        public const val MAX_MS: Long = 600_000L

        /** The file always has the five channels of 5.0, the smallest layout beyond stereo that phones are asked to decode. */
        public const val CHANNELS: Int = 5
        private const val FIRST = 0
        private const val START = 0L

        public fun frameAt(ms: Long): Int = (ms / FRAME_MS).toInt()
    }
}
