package studio.script.compiler.book

import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.Narration
import java.text.Normalizer
import java.util.Locale

/**
 * The places of a title under their ids. An id keeps Latin letters and digits alone, and as it stands in every save, it
 * stays as it is. So of two names with one id the second is told, with the line of the first.
 */
internal class PlaceNames {
    private val written = linkedMapOf<PlaceId, Pair<String, SourceRef>>()
    val all: Map<PlaceId, String> get() = written.mapValues { it.value.first }

    /** The place called [name]. Null when another one has its id already, and [no] hears of it. */
    fun add(
        name: String,
        ref: SourceRef,
        no: (String) -> Unit,
    ): PlaceId? {
        val id = PlaceId(Slug.of(name))
        val (first, line) = written.getOrPut(id) { name to ref }
        if (letters(first) == letters(name)) return id
        no(
            "\"$name\" and \"$first\" (${line.file}, line ${line.line}) would be one place: the game knows a place " +
                "by its Latin letters and digits. Give one of the two another number, or none",
        )
        return null
    }

    /** Every scene in the order of the story. */
    fun scenes(
        source: TitleSource,
        trees: List<SeasonTree>,
        no: (SourceRef, String) -> Unit = { _, _ -> },
    ) {
        val grammar = EventGrammar(source.manifest)
        for (item in trees.flatMap { it.episodes }.flatMap { it.ast?.items.orEmpty() }) {
            val event = (item as? Item.Event)?.let { grammar.classify(it.text) } ?: continue
            val name =
                Narration()
                    .apply { read(event) }
                    .places.values
                    .singleOrNull() ?: continue
            add(name, item.ref) { no(item.ref, it) }
        }
    }

    private companion object {
        /** With their signs, for one vowel sign makes another word. An accent on a Latin letter is no other place. */
        fun letters(name: String): String =
            Normalizer
                .normalize(name, Normalizer.Form.NFKD)
                .lowercase(Locale.ROOT)
                .replace(ACCENTS, "$1")
                .replace(OTHERS, "")

        val ACCENTS = Regex("([a-z0-9])\\p{M}+")
        val OTHERS = Regex("[^\\p{L}\\p{M}\\p{N}]\\p{M}*")
    }
}

/** Two scenes that the game would take for one place, told once for each name. */
internal fun placeNameProblems(input: SeasonInput): List<Problem> {
    val problems = mutableListOf<Problem>()
    PlaceNames().scenes(input.source, listOf(input.tree)) { ref, told ->
        problems.add(Problem(ProblemCode.BIND_PLACE_INVALID, Severity.ERROR, told, ref))
    }
    return problems.distinctBy { it.message }
}
