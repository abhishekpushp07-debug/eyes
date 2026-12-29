@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.ImageRegion

private const val FIRST_FRAME = 0
private const val RECT = 4
private const val LAST = 1
private const val LONGEST_OPENING_MS = 120_000L

/** Both sizes of a film have these frames and this shape. */
@Serializable
public data class FilmSize(
    val frames: Int,
    val fps: Int,
    val width: Int,
    val height: Int,
) {
    /** Null for numbers no film can have. */
    public val clock: FrameClock? get() = FrameClock.of(frames, fps)
}

/** One sheet of [count] stills, row by row, spread evenly over the film. It stands in wherever nothing moves. */
@Serializable
public data class FilmStrip(
    val sheet: AssetId,
    val columns: Int,
    val rows: Int,
    val count: Int = columns * rows,
) {
    /** The last still at or before this frame. */
    public fun stillAt(
        frame: Int,
        frames: Int,
    ): Int = (((frame.toLong() + LAST) * count - LAST) / frames).toInt().coerceIn(FIRST_FRAME, count - LAST)

    /** The frame a still was taken from. */
    public fun frameOf(
        still: Int,
        frames: Int,
    ): Int = (still.toLong() * frames / count).toInt()
}

@Serializable
public data class FilmStills(
    val poster: AssetId,
    val strip: FilmStrip,
)

/**
 * A moment the story knows: what is to be seen in these frames, in words for somebody who cannot see it, and if the
 * strip is too coarse for it a sharp still for a phone that cannot play the film.
 */
@Serializable
public data class MomentMark(
    val from: Int,
    val to: Int,
    val text: String,
    val still: AssetId? = null,
)

/** Something that is heard: speech with its speaker, or a sound that matters, in its own words. */
@Serializable
public data class HeardLine(
    val from: Int,
    val to: Int,
    val text: String,
    val who: String? = null,
)

@Serializable
public data class FilmWords(
    @Serializable(with = FrozenListSerializer::class)
    val seen: List<MomentMark> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val heard: List<HeardLine> = emptyList(),
)

/** Four numbers are a rectangle (left, top, width, height), six and more an outline. All are parts of the picture. */
@Serializable
public data class ThingPlace(
    val frame: Int,
    @Serializable(with = FrozenListSerializer::class)
    val coords: List<Double>,
)

/** Something in the picture that can be touched. Between two places it moves in a straight line. */
@Serializable
public data class FilmThing(
    val id: String,
    val label: String,
    @Serializable(with = FrozenListSerializer::class)
    val path: List<ThingPlace>,
) {
    /** Null while it is not in the picture. */
    public fun at(frame: Int): ImageRegion? {
        val next = path.indexOfFirst { it.frame >= frame }.takeIf { it >= FIRST_FRAME } ?: return null
        val to = path[next]
        if (to.frame == frame) return region(to.coords)
        val from = path.getOrNull(next.dec()) ?: return null
        val part = (frame - from.frame).toDouble() / (to.frame - from.frame)
        return region(from.coords.zip(to.coords) { a, b -> a + (b - a) * part })
    }

    private fun region(coords: List<Double>) =
        ImageRegion(id, if (coords.size == RECT) "rect" else "polygon", coords, label)
}

@Serializable
public data class FilmDef(
    val id: AssetId,
    val size: FilmSize,
    val stills: FilmStills,
    val words: FilmWords = FilmWords(),
    @Serializable(with = FrozenListSerializer::class)
    val things: List<FilmThing> = emptyList(),
) {
    /** Empty when the film holds together. Each line names the part and what is wrong with it, for the writer. */
    public fun faults(): List<String> = FilmFaults(this).all()
}

/**
 * The table `films`: every film an episode carries. [opening] plays once before the first message and ends in the phone.
 */
@Serializable
public data class FilmTable(
    @Serializable(with = FrozenListSerializer::class)
    val films: List<FilmDef> = emptyList(),
    val opening: AssetId? = null,
) {
    public operator fun get(id: AssetId): FilmDef? = films.firstOrNull { it.id == id }

    public fun encode(): JsonObject = Json.encodeToJsonElement(serializer(), this) as JsonObject

    public fun faults(): List<String> =
        films.repeated { it.id }.map { "two films are called '$it'" } +
            films.flatMap { film -> film.faults().map { "film '${film.id}': $it" } } +
            opening?.let(::openingFaults).orEmpty()

    private fun openingFaults(id: AssetId): List<String> {
        val film = this[id] ?: return listOf("the opening film '$id' is not among the films")
        val length = film.size.clock?.durationMs ?: return emptyList()
        return listOfNotNull(
            "the opening film runs longer than two minutes".takeIf { length > LONGEST_OPENING_MS },
            "the opening film has no words for somebody who cannot see it".takeIf { film.words.seen.isEmpty() },
        )
    }

    public companion object {
        public const val NAME: String = "films"

        /** An episode without the table has no film. */
        public fun read(table: JsonObject?): Outcome<FilmTable> = readTable(NAME, serializer(), table, FilmTable())
    }
}
