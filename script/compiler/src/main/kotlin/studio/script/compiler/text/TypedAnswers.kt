package studio.script.compiler.text

import studio.kernel.Fold
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import java.lang.Character.UnicodeScript

/** A word that the player types to answer a question. [origin] says which one, and never the word itself. */
public data class TypedAnswer(
    val key: String,
    val word: String,
    val origin: String = "",
)

/** What he types in this episode, a wrong word too, since the story has something to say to it. */
public fun EpisodePack.typedAnswers(): List<TypedAnswer> =
    interactions.flatMapIndexed { question, asked ->
        asked.options
            .flatMap { it.targets }
            .mapNotNull { it.typed() }
            .distinct()
            .mapIndexed { answer, word ->
                val where = "e${header.episode} · question ${question.inc()} · answer ${answer.inc()}"
                TypedAnswer("typed.${header.episode}.$question.$answer", word, where)
            }
    }

private fun Target.typed(): String? =
    when (this) {
        is Target.Text -> folded
        is Target.Against -> (target as? Target.Text)?.folded
        else -> null
    }

/** Holds the words he types against the language he plays in: its letters, and what he has read there. */
internal class TypedWords(
    lines: List<TwinLine>,
    private val glossary: Glossary,
    private val letters: UnicodeScript,
) {
    private val read = lines.map { Fold.tokens(it.source) to Fold.tokens(it.target) }
    private val fixed = glossary.fixed.map(Fold::tokens)
    private val names = glossary.names.entries.associate { (name, twin) -> Fold.tokens(name) to Fold.tokens(twin) }

    /**
     * A row of its own says what the word is in this language, else the cast does, else it stays as it is. He reads it in at
     * least one of the lines where the story has it. A row without words is a gap of its own and not said twice.
     */
    fun fault(answer: TypedAnswer): TwinFault? {
        val word = Fold.tokens(answer.word)
        if (word.none(::spelled) || fixed.any { it.containsAll(word) }) return null
        val rows = read.filter { (source, _) -> source == word }.map { it.second }
        if (rows.isNotEmpty() && rows.all { it.isEmpty() }) return null
        val twins = rows.filter { it.isNotEmpty() } + listOfNotNull(names[word])
        val lines = read.filter { (source, _) -> source.containsAll(word) && source != word }.map { it.second }
        val faults = twins.ifEmpty { listOf(word) }.map { fault(it, lines, told = twins.isNotEmpty()) }
        val rule = if (null in faults) null else faults.first()
        return rule?.let { TwinFault(TwinLine(answer.key, answer.word, "", answer.origin), it) }
    }

    /** What a row or the cast has [told] needs no line of the story. */
    private fun fault(
        twin: List<String>,
        lines: List<List<String>>,
        told: Boolean,
    ): TwinRule? =
        when {
            twin.any(::foreign) -> TwinRule.TYPED
            told && lines.isEmpty() -> null
            lines.any { it.containsAll(twin) } -> null
            else -> TwinRule.UNREAD
        }

    /** Numbers and signs are typed alike in every language. */
    private fun spelled(word: String): Boolean = word.any(Char::isLetter)

    private fun foreign(word: String): Boolean {
        val strange = word.codePoints().filter { Character.isLetter(it) && UnicodeScript.of(it) != letters }.count()
        return strange > UNIT && fixed.none { word in it }
    }

    private companion object {
        /** Rs, km and OK are at home in every language. */
        const val UNIT = 2
    }
}
