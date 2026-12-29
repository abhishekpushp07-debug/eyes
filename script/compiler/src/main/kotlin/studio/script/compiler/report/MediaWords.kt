package studio.script.compiler.report

import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.story.FilmWords

/**
 * What a question asks of this row and only an eye or an ear could tell: two things under one label, where just one of them
 * is right, and a film without a word about what is seen and heard in it.
 */
internal fun MediaRow.unspoken(pack: EpisodePack): List<MediaFault> {
    if (questions.isEmpty()) return emptyList()
    val silent = pack.films().films.filter { it.id.value in rich && it.words == FilmWords() }
    return questions.flatMap { twins(it, pack.interactions[it].options) } +
        silent.map {
            val sentence = "film ${it.id} is asked about and says nothing in words. Tell what is seen and heard in it."
            film(it.id).has(Wrong.NO_WORDS, sentence)
        }
}

private fun MediaRow.twins(
    question: Int,
    options: List<OptionDef>,
): List<MediaFault> {
    val right =
        options
            .filter { it.result == ChoiceResult.RIGHT }
            .flatMap { it.targets }
            .flatMap(::touchedBy)
            .toSet()
    val others = plain.names.filterKeys { it !in right }
    return right.flatMap { name ->
        val label = plain.names[name].orEmpty().trim()
        others.filterValues { label.isNotEmpty() && it.trim().equals(label, ignoreCase = true) }.keys.map { twin ->
            val sentence =
                "$this: question ${question.inc()} is answered with $name, and $twin has the same label. " +
                    "Who cannot see it cannot tell them apart. Give them two."
            thing.has(Wrong.SAME_LABEL, sentence)
        }
    }
}
