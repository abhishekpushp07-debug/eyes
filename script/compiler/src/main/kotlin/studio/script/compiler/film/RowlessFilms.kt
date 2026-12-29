package studio.script.compiler.film

import studio.kernel.AssetId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

/**
 * Answers in a film that has no row in the file of its episode. They count frames, so twelve seconds would become
 * twelve frames without a word. What is no film, a recording for one, is counted in frames on purpose.
 */
internal class RowlessFilms(
    private val episode: LoweredEpisode,
    private val shelf: FilmShelf,
) {
    private val rows by lazy {
        episode.tables
            .of(FilmRows.TABLE)
            ?.value
            ?.film
            .orEmpty()
            .map { it.id }
    }
    private val sent by lazy {
        episode.pack.ops
            .mapNotNull { (it as? Op.Say)?.body as? Body.Media }
            .filter { it.kind == "video" }
            .flatMap { it.assets }
    }

    /** What is wrong with each option that names such a film. */
    fun faults(options: List<OptionDef>): List<String> =
        options.flatMap { option ->
            val films =
                option.targets
                    .flatMap { it.inside() }
                    .mapNotNull { it.clip() }
                    .distinct()
            films.filter { it !in rows && (it in sent || it in shelf) }.map { film ->
                "option '${option.label}': '$film' is a film and has no [[film]] in this file, so its numbers would " +
                    "count frames. Write [[film]] with id = \"$film\" and its size, and they are seconds"
            }
        }
}

/** The film or the recording in which an answer lies. */
internal fun Target.clip(): AssetId? =
    when (this) {
        is Moment -> clip
        is Stretch -> clip
        is RegionAt -> clip
        else -> null
    }
