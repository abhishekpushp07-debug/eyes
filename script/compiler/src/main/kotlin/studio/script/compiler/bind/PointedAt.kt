package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree

/** A point of a picture, in parts of its width and height from 0 to 1. */
public data class Corner(
    val x: Double,
    val y: Double,
)

/** What a hand can point at. */
public sealed interface Pointed {
    /** Two opposite corners of a rectangle or every corner of an outline. A second place with the same [name] moves the first. */
    public data class Place(
        val picture: AssetId,
        val corners: List<Corner>,
        val name: String,
    ) : Pointed

    /** A line of a paper or a row of a log, counted from one, or only these [words] of it. */
    public data class Paper(
        val file: AssetId,
        val line: Int,
        val words: String? = null,
    ) : Pointed

    /** One frame of a clip, or everything from a frame to another. */
    public data class Film(
        val clip: AssetId,
        val from: Int,
        val to: Int = from,
    ) : Pointed

    /** A message or a clue in the script, or only these [words] of the message. */
    public data class Line(
        val ref: SourceRef,
        val words: String? = null,
    ) : Pointed
}

/** Turns what a hand pointed at into the words a person would type, for one episode. It may be kept while the file changes. */
public class PointedAt(
    private val source: TitleSource,
    private val tree: SeasonTree,
    private val episode: Int,
) {
    /** The shortest words that find this line of the script again, as `at` and `until` take them. */
    public fun words(line: SourceRef): Outcome<String> = TODO("P51.20 $line $source $tree $episode")

    /** What changes in [text], the binding file, to make [pointed] one more answer of [option], the line of an option in the script. */
    public fun answer(
        text: String,
        option: SourceRef,
        pointed: Pointed,
    ): Outcome<Stroke> = TODO("P51.20 $text $option $pointed")
}
