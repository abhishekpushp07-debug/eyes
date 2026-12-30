@file:UseSerializers(FileName::class)

package studio.script.compiler.film

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.story.FilmStrip
import studio.script.model.story.FrameClock
import studio.script.model.story.Shows
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable

/** What a writer types for the films of an episode: seconds, and parts of the picture. The pack holds frames. */
@Serializable
internal data class FilmRows(
    val film: List<FilmRow> = emptyList(),
) {
    companion object {
        val TABLE = StoryTable("films", serializer(), picture = true)
    }
}

/**
 * The first four are what `tools/video/intake.py` prints; the compiler holds them against the files. [at] is the typed line
 * that brings the film. A message with a picture of its own brings it by `[[art]]` and needs none.
 */
@Serializable
@Suppress("LongParameterList") // One block of the binding file, as the writer fills it.
internal data class FilmRow(
    @property:Shows("clip") val id: AssetId,
    val size: FrameCount,
    @property:Shows("image") val poster: AssetId,
    val strip: FilmStrip,
    val seen: List<SeenRow> = emptyList(),
    val heard: List<HeardRow> = emptyList(),
    val things: List<ThingRow> = emptyList(),
    val opening: Boolean = false,
    val at: StoryLine? = null,
)

@Serializable
internal data class FrameCount(
    val frames: Int,
    val fps: Int,
) {
    val clock: FrameClock get() = checkNotNull(FrameClock.of(frames, fps))

    init {
        require(FrameClock.of(frames, fps) != null) { "No film has $frames frames at $fps a second" }
    }
}

@Serializable
internal data class SeenRow(
    val from: Double,
    val to: Double,
    val text: String,
    @property:Shows("image") val still: AssetId? = null,
)

@Serializable
internal data class HeardRow(
    val from: Double,
    val to: Double,
    val text: String,
    val who: String? = null,
)

@Serializable
internal data class ThingRow(
    val id: String,
    val label: String,
    val path: List<PlaceRow>,
)

@Serializable
internal data class PlaceRow(
    val at: Double,
    val coords: List<Double>,
)
