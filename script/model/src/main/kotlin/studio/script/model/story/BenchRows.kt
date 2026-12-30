@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/**
 * What a writer types about recordings, `[[bench]]` with its `[[bench.mark]]` and `[[hour]]`. Length, layers and pictures were
 * measured, so he never types those: the compiler puts both together into the [SoundTable] that the phone reads.
 */
@Serializable
public data class BenchRows(
    val bench: List<BenchRow> = emptyList(),
    val hour: List<SoundHour> = emptyList(),
) {
    init {
        require(bench.distinctBy { it.note }.size == bench.size) { "Two benches take the same recording apart" }
    }

    public companion object {
        /** Only the compiler reads it. The pack holds the [SoundTable] made from it, which restarts nobody. */
        public val TABLE: StoryTable<BenchRows> = StoryTable("bench", serializer())
    }
}

/** [note] is the voice note as the script plays it. */
@Serializable
public data class BenchRow(
    @Shows("voice")
    val note: AssetId,
    val mark: List<MarkRow> = emptyList(),
)

/** From one second of the recording to a later one, as `soundprint.py` prints them. */
@Serializable
@Suppress("LongParameterList")
public data class MarkRow(
    @property:Words(false)
    val id: String,
    val from: Double,
    val to: Double,
    @property:Words
    val text: String,
    val layer: LayerKind? = null,
    val side: SoundSide = SoundSide.MIDDLE,
) {
    init {
        require(from >= START && to > from) { "A mark goes from one second to a later one" }
        require(text.isNotBlank()) { "A mark says what is heard" }
    }
}

private const val START = 0.0
