package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.model.story.FilmTable

/**
 * What the opening films show and say. A player may skip them, so what stands in the story nowhere else is not known: it
 * is a [Thing] that no line brings.
 */
internal class OpeningFilms(
    private val input: SeasonInput,
) {
    private val films =
        input.episodes.mapNotNull { episode ->
            val table = FilmTable.TABLE.of(episode.pack)
            table?.opening?.let(table::get)
        }
    private val told = films.flatMap { film -> film.words.run { seen.map { it.text } + heard.map { it.text } } }

    fun film(asset: String): Thing? =
        films.find { it.id.value == asset }?.let { Thing("the film $asset", NOWHERE, ONLY) }

    /** Null when no opening says these words, or when the story says them too, outside the question [asked] there. */
    fun words(
        words: String,
        asked: SourceRef,
    ): Thing? {
        if (told.none { it.says(words) }) return null
        val questions =
            input.tree.episodes
                .flatMap { it.ast?.items.orEmpty() }
                .filterIsInstance<Item.Choice>()
        val own = questions.filter { it.ref == asked }.flatMap { it.options }.map { it.ref } + asked
        val again =
            input.tree.episodes
                .flatMap { it.said(input) }
                .any { it.ref !in own && it.text.says(words) }
        return if (again) null else Thing("'$words'", NOWHERE, ONLY)
    }

    private fun String.says(words: String): Boolean {
        val part = Fold.normalize(words)
        return part.isNotEmpty() && " $part " in " ${Fold.normalize(this)} "
    }

    private companion object {
        const val ONLY = "only in the opening film, which a player may skip"
        val NOWHERE = emptySet<Spot>()
    }
}
