package studio.desk

import kotlinx.serialization.Serializable

/** An answer that no touch can give yet. [question] and [line] are lines of the script, counted from one. */
@Serializable
internal data class Waiting(
    val text: String,
    val line: Int,
    val question: Int,
)

/** An answer of the question that is open, with the words that the file has for it. */
@Serializable
internal data class Option(
    val text: String,
    val line: Int,
    val words: List<String>,
)

/** A place on a picture. It is [fresh] while it stands there only to be looked at. */
@Serializable
internal data class Spot(
    val name: String,
    val shape: String,
    val coords: List<Double>,
    val fresh: Boolean,
)

/** [ready] is false while its file is missing. */
@Serializable
internal data class Picture(
    val id: String,
    val about: String,
    val spots: List<Spot>,
    val ready: Boolean,
)

/** Without [frames] nobody can say which frame is on the screen. */
@Serializable
internal data class Film(
    val id: String,
    val frames: Int?,
    val fps: Int?,
)

@Serializable
internal data class Paper(
    val id: String,
    val name: String,
    val lines: List<String>,
)

/** Everything a hand can point at for the question that is open. */
@Serializable
internal data class Table(
    val talks: List<Talk>,
    val pictures: List<Picture>,
    val films: List<Film>,
    val papers: List<Paper>,
)

/** What the last touch came to: the [words] that would stand in the file, or the [refusal]. */
@Serializable
internal data class Draft(
    val line: Int,
    val words: List<String>,
    val refusal: String,
)

@Serializable
internal data class PenView(
    val waiting: List<Waiting>,
    val options: List<Option>,
    val table: Table?,
    val draft: Draft?,
    val undo: Boolean,
)
