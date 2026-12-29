package studio.desk

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.bind.Corner
import studio.script.compiler.bind.Pointed

/** What the page sends when a hand has pointed: the line of the answer, counted from one, and what is to stand for it. */
@Serializable
internal data class Touch(
    val answer: Int,
    val on: Thing,
    val beside: Boolean = false,
)

/** A name in here is looked up among what the title has. It is never a path. */
@Serializable
internal sealed interface Thing {
    fun pointed(script: String): Pointed
}

private const val PAIR = 2

/** Each corner is a pair: how far across and how far down. */
@Serializable
@SerialName("place")
internal data class OnPicture(
    val picture: String,
    val corners: List<List<Double>>,
    val name: String,
) : Thing {
    init {
        require(corners.all { it.size == PAIR })
    }

    override fun pointed(script: String): Pointed =
        Pointed.Place(AssetId(picture), corners.map { (across, down) -> Corner(across, down) }, name)
}

@Serializable
@SerialName("paper")
internal data class OnPaper(
    val paper: String,
    val line: Int,
    val words: String? = null,
) : Thing {
    override fun pointed(script: String): Pointed = Pointed.Paper(AssetId(paper), line, words)
}

@Serializable
@SerialName("film")
internal data class OnFilm(
    val clip: String,
    val from: Int,
    val to: Int,
) : Thing {
    override fun pointed(script: String): Pointed = Pointed.Film(AssetId(clip), from, to)
}

@Serializable
@SerialName("line")
internal data class OnLine(
    val line: Int,
    val words: String? = null,
) : Thing {
    override fun pointed(script: String): Pointed = Pointed.Line(SourceRef(script, line), words)
}
