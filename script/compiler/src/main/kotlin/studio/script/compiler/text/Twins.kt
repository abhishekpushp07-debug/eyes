package studio.script.compiler.text

import java.lang.Character.UnicodeScript
import java.text.Normalizer
import java.util.Locale

/** One text of the story and its twin in another language. [key] names it and [origin] says where it stands. */
public data class TwinLine(
    val key: String,
    val source: String,
    val target: String,
    val origin: String = "",
)

/**
 * What a language calls people, groups and apps, and the words that stay as they are in every language. A whole sentence
 * may stand among the fixed ones: somebody who says it in English says it in English in every language.
 */
public data class Glossary(
    val names: Map<String, String> = emptyMap(),
    val fixed: Set<String> = emptySet(),
)

public enum class TwinRule(
    public val says: String,
) {
    MISSING("has no translation"),
    COPIED("still stands in the language it came from"),
    SCRIPT("is not written in the letters of this language"),
    SLOT("does not carry the same places in braces"),
    NUMBER("does not carry the same numbers, times and sums"),
    DIGITS("writes a number in other digits than 0 to 9"),
    NAME("calls somebody by another name than the cast"),
    FIXED("changes a word that stays the same in every language"),
    SIGN("does not carry the same emoji"),
    QUOTE("quotes a line in other words than that line has"),
    TYPED("wants a word that nobody can type in this language"),
    UNREAD("wants a word that he reads nowhere in this language"),
}

public data class TwinFault(
    val line: TwinLine,
    val rule: TwinRule,
    val detail: String = "",
) {
    override fun toString(): String =
        listOfNotNull(line.origin.ifBlank { null }, line.key, rule.says, detail.ifBlank { null }).joinToString(" · ")
}

/**
 * Holds a language against its source. Times, sums and quoted words are evidence in this game, so they arrive unchanged.
 * It judges what can be counted; whether a sentence sounds right is for the second reader.
 */
public class Twins(
    private val lines: List<TwinLine>,
    private val glossary: Glossary,
    locale: String,
    private val answers: List<TypedAnswer> = emptyList(),
) {
    private val devanagari = locale.split('-').run { first() == "hi" && LATIN !in this }
    private val typed = TypedWords(lines, glossary, if (devanagari) UnicodeScript.DEVANAGARI else UnicodeScript.LATIN)
    private val twinsOf = lines.groupBy({ it.source.plain() }, { it.target.plain() })

    public fun faults(): List<TwinFault> =
        lines.flatMap { line -> faults(line).map { (rule, what) -> TwinFault(line, rule, what) } } +
            answers.mapNotNull(typed::fault)

    private fun faults(line: TwinLine): List<Pair<TwinRule, String>> {
        val (_, source, target) = line
        if (source.isBlank()) return emptyList()
        if (target.isBlank()) return listOf(TwinRule.MISSING to "")
        return copied(source, target) +
            compare(TwinRule.SLOT, slot, source, target) +
            compare(TwinRule.NUMBER, number, source.without(slot), target.without(slot)) +
            compare(TwinRule.SIGN, sign, source, target) +
            words(source, target) + quotes(source, target) +
            foreignDigit.findAll(target).map { TwinRule.DIGITS to it.value }
    }

    private fun copied(
        source: String,
        target: String,
    ): List<Pair<TwinRule, String>> {
        val words = target.bare().split(' ').filter { word -> word.any(Char::isLetter) }
        val (indian, latin) = words.partition { word -> word.any { it in DEVANAGARI } }
        val foreign = if (devanagari) latin.count { it.count(Char::isLetter) > UNIT } else indian.size
        return when {
            source.plain() == target.plain() && words.size >= SENTENCE -> listOf(TwinRule.COPIED to "")
            foreign > words.size - foreign -> listOf(TwinRule.SCRIPT to "")
            else -> emptyList()
        }
    }

    /** Names, fixed words, places and links may stand in Latin letters in every language. */
    private fun String.bare(): String =
        (glossary.fixed + glossary.names.values + glossary.names.keys)
            .sortedByDescending { it.length }
            .fold(without(slot).without(link)) { text, word -> text.replace(word, " ", ignoreCase = true) }

    private fun compare(
        rule: TwinRule,
        pattern: Regex,
        source: String,
        target: String,
    ): List<Pair<TwinRule, String>> {
        val wanted =
            pattern
                .findAll(source)
                .map { it.value }
                .sorted()
                .toList()
        val found =
            pattern
                .findAll(target.latinDigits())
                .map { it.value }
                .sorted()
                .toList()
        return if (wanted == found) emptyList() else listOf(rule to "$wanted became $found")
    }

    private fun words(
        source: String,
        target: String,
    ): List<Pair<TwinRule, String>> {
        val names = glossary.names.filter { (name, twin) -> source.finds(name) != null && !target.starts(twin) }
        val fixed =
            glossary.fixed.filter { word ->
                source.finds(word)?.let { it !in target && word !in target } == true
            }
        return names.map { (name, twin) -> TwinRule.NAME to "$name is $twin" } + fixed.map { TwinRule.FIXED to it }
    }

    /** What a prompt or a kept line quotes has to be what the player finds in the conversation. */
    private fun quotes(
        source: String,
        target: String,
    ): List<Pair<TwinRule, String>> =
        quoted
            .findAll(source)
            .mapNotNull { quote ->
                val said = quote.groupValues.drop(ONE).first { it.isNotEmpty() }
                val twins = twinsOf[said.plain()].orEmpty()
                val found = target.plain()
                if (twins.isEmpty() || twins.any { it in found }) null else TwinRule.QUOTE to twins.joinToString(" / ")
            }.toList()

    /** The word as this text spells it. */
    private fun String.finds(word: String): String? =
        Regex(BEFORE + Regex.escape(word) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).find(this)?.value

    /** Names take endings in many languages, so only their beginning is held. */
    private fun String.starts(name: String): Boolean =
        Regex(BEFORE + Regex.escape(name.composed())).containsMatchIn(composed())

    private companion object {
        const val ONE = 1

        /** hi-Latn is Hindi in Latin letters. */
        const val LATIN = "Latn"
        const val SENTENCE = 3
        const val BEFORE = "(?<![\\p{L}\\p{M}\\p{N}])"

        /** Rs, km and OK are at home in every language. */
        const val UNIT = 2
        val DEVANAGARI = '\u0900'..'\u097F'
        val slot = Regex("\\{[^{}]*\\}")
        val link = Regex("https?://\\S+|\\S+@\\S+")
        val number = Regex("[0-9]+(?:[.:,/][0-9]+)*")
        val foreignDigit = Regex("[\\p{Nd}&&[^0-9]]+")
        val sign = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2300}-\\x{23FF}\\x{25A0}-\\x{27BF}\\x{2B00}-\\x{2BFF}]")
        val quoted = Regex("“([^”]+)”|\"([^\"]+)\"|«([^»]+)»|‘([^’]+)’")

        fun String.without(pattern: Regex): String = replace(pattern, " ")

        /** Spaces, capitals and the mark at the end do not make another sentence. */
        fun String.plain(): String =
            composed()
                .trim()
                .trimEnd('.', '।', '?', '!')
                .replace(Regex("\\s+"), " ")
                .lowercase(Locale.ROOT)

        /** ड़ can be typed as one letter or as two that look the same. */
        fun String.composed(): String = Normalizer.normalize(this, Normalizer.Form.NFC)

        fun String.latinDigits(): String = map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")
    }
}
