package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.oneSlip
import java.time.DayOfWeek
import java.time.Month
import kotlin.math.abs

/** A name that stands in the story in two spellings, one letter apart. Marks belong to their letter, so पिता is not पति. */
internal class Names(
    private val source: TitleSource,
    lines: List<Said>,
) {
    private val words =
        lines.flatMap { said ->
            word.findAll(said.text).map { Word(it.value, it.opens(said.text), said.ref) }
        }
    private val ordinary = words.map { it.text }.filter { it.first().isLowerCase() }.toSet() + calendar
    private val people =
        source.cast.contacts
            .flatMap { it.aliases + it.name }
            .flatMap { name -> word.findAll(name).map { it.value } }
            .filter { it.lowercase() !in ordinary }

    /** Whoever is not in the cast has a name too, once the story has said it a few times inside its sentences. */
    private val others =
        words
            .filter { !it.opens && it.text.first().isUpperCase() && it.text.lowercase() !in ordinary }
            .groupingBy { it.text }
            .eachCount()
            .filterValues { it >= OFTEN }
            .keys
    private val names = (people + others).associateBy { it.lowercase() }

    fun slips(): List<Problem> =
        words.filter { it.mayBeName() }.sortedBy { it.opens }.distinctBy { it.text.lowercase() }.mapNotNull { said ->
            val name = names.entries.find { (key) -> said.isLike(key) }
            name?.let { (_, right) ->
                val message = "'${said.text}' is one letter away from the name '$right'"
                clash(ProblemCode.STORY_NAME_CLASH, message, said.ref, place(right))
            }
        }

    /** Where the story says the name first, or else the line of the cast. */
    private fun place(name: String): SourceRef {
        val person = source.cast.contacts.indexOfFirst { one -> (one.aliases + one.name).any { name in it } }
        return words.find { it.text.equals(name, ignoreCase = true) }?.ref ?: source.ref("contacts[$person]")
    }

    /** A script without capitals gives no sign of a name, so there every word is compared. */
    private fun Word.mayBeName(): Boolean {
        val plain = text.lowercase()
        return text.length >= SHORT && !text.first().isLowerCase() && plain !in names && plain !in ordinary
    }

    /** Many short words are one letter apart, so those need the same first letter and a capital inside a sentence. */
    private fun Word.isLike(name: String): Boolean {
        val said = text.lowercase()
        val sure =
            minOf(said.length, name.length) >= LONG ||
                (!opens && text.first().isUpperCase() && said.first() == name.first())
        return sure && name.length >= SHORT && said != name + PLURAL && name != said + PLURAL && oneSlip(said, name)
    }

    private class Word(
        val text: String,
        val opens: Boolean,
        val ref: SourceRef,
    )

    private companion object {
        const val SHORT = 4
        const val LONG = 5
        const val OFTEN = 3
        const val PLURAL = "s"

        /** These have a capital without being anybody's name. */
        val calendar =
            (Month.entries.map { it.name } + DayOfWeek.entries.map { it.name }).mapTo(mutableSetOf()) { it.lowercase() }
        val word = Regex("""\p{L}[\p{L}\p{M}]*""")

        /** The first word of a sentence has a capital in any case. */
        fun MatchResult.opens(text: String) =
            text
                .take(range.first)
                .trimEnd { !it.isLetterOrDigit() && it !in ".!?:" }
                .lastOrNull()
                ?.isLetterOrDigit() !=
                true
    }
}

/** Somebody tells when a call came, and the line of the call says another time. */
internal class Calls(
    private val input: SeasonInput,
    private val lines: List<Said>,
) {
    private val cast = input.source.cast
    private val grammar = EventGrammar(input.source.manifest)
    private val calls =
        input.tree.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .filterIsInstance<Item.Event>()
            .mapNotNull(::call)
    private val days = lines.associate { it.ref to it.day }

    private class Call(
        val who: ContactId,
        val at: StoryClock,
        val ref: SourceRef,
    )

    private fun call(item: Item.Event): Call? {
        val event = grammar.classify(item.text)
        if (event.kind != EventKinds.CALL_MISSED) return null
        val who = event.fields["who"]?.let(cast::resolve) ?: return null
        val at = event.fields["at"]?.let { StoryClock.parse(it).getOrNull() } ?: return null
        return Call(who.id, at, item.ref)
    }

    fun slips(): List<Problem> =
        lines.flatMap { said ->
            sentence.split(said.text).mapNotNull { words ->
                val at = clock.findAll(words).singleOrNull()?.let { StoryClock.parse(it.value).getOrNull() }
                val call = if (at == null || !told.containsMatchIn(words)) null else only(caller(said, words), said.day)
                if (at == null || call == null || same(at, call.at)) return@mapNotNull null
                val message = "This tells of a call at $at, but it came at ${call.at}"
                clash(ProblemCode.STORY_DATE_CLASH, message, said.ref, call.ref)
            }
        }

    /** Whoever is named, or the writer who says I. With both nobody can tell who called whom. */
    private fun caller(
        said: Said,
        words: String,
    ): ContactId? {
        val named =
            cast.contacts.filter { one ->
                (one.aliases + one.name).any { Regex(EDGE + Regex.escape(it) + END).containsMatchIn(words) }
            }
        val writer = said.by.takeIf { own.containsMatchIn(words) }
        return (named.map { it.id } + listOfNotNull(writer)).distinct().singleOrNull()
    }

    /** One call of that person on that day. Two would both be meant. */
    private fun only(
        who: ContactId?,
        day: StoryDate,
    ): Call? = calls.filter { it.who == who && days[it.ref] == day }.distinctBy { it.at }.singleOrNull()

    /** Seven may be the evening, and people round to five minutes. */
    private fun same(
        said: StoryClock,
        real: StoryClock,
    ): Boolean {
        val apart = abs(said.minuteOfDay - real.minuteOfDay) % HALF_DAY
        val rounded = said.minuteOfDay.mod(ROUND) == EXACT
        return minOf(apart, HALF_DAY - apart) <= if (rounded) ROUND.dec() else EXACT
    }

    private companion object {
        const val EXACT = 0
        const val HALF_DAY = 720
        const val ROUND = 5

        /** A name stands alone in any alphabet. */
        const val EDGE = """(?<![\p{L}\p{M}])"""
        const val END = """(?![\p{L}\p{M}])"""
        val sentence = Regex("""[.!?]+(?=\s|"|$)""")
        val clock = Regex("""\b\d{1,2}[:.]\d{2}\b""")
        val told = Regex("""\b(?:called|rang|phoned|(?:missed|your|my|the|his|her) call)\b""", RegexOption.IGNORE_CASE)
        val own = Regex("""\b(?:I|my|My)\b""")
    }
}
