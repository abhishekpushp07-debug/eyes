package studio.script.compiler.bind

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.digest
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

/**
 * What a picture looks like today, in eight letters. The pen writes them beside a place that was drawn on it, as `cut`, so
 * that a place never lies on a new picture that nobody looked at. A row without a `cut` is never asked about.
 */
internal class PictureCuts(
    private val titleDir: Path,
) {
    /** Of all pictures of a row together, for a place lies on each of them. */
    fun of(pictures: List<String>): String {
        val shelf = titleDir.resolve("assets/img")
        val files =
            TitleWalker.files(titleDir).filter { file ->
                val path = titleDir.relativize(file).invariantSeparatorsPathString
                file.startsWith(shelf) && listOf(file.nameWithoutExtension, file.name, path).any(pictures::contains)
            }
        if (files.isEmpty()) return NONE
        return digest(files.sorted().map(Files::readAllBytes).reduce(ByteArray::plus)).take(LETTERS)
    }

    /** The places that somebody has to look at again. A new picture is a warning until a release needs it. */
    fun changed(
        seasons: List<SeasonTree>,
        release: Boolean,
    ): List<Problem> {
        val files = seasons.flatMap { it.episodes }.mapNotNull { it.bindings.overrides.file }
        return files.flatMap { it.blocks("art") }.flatMap { art ->
            val drawn = art.children("regions").filter { it[KEY] != null }
            if (drawn.isEmpty()) return@flatMap emptyList()
            val now = of(art.strings("assets"))
            drawn.filter { it[KEY] != now && now != NONE }.map { place ->
                val message =
                    "The picture under the place '${place["id"]}' is a new one. Draw the place again, " +
                        "or write $KEY = \"$now\" if it still fits"
                val severity = if (release) Severity.ERROR else Severity.WARNING
                Problem(ProblemCode.BIND_REGION_BOUNDS, severity, message, place.ref)
            }
        }
    }

    companion object {
        const val KEY = "cut"

        /** The place was there before its picture. */
        const val NONE = "none"
        private const val LETTERS = 8
    }
}
