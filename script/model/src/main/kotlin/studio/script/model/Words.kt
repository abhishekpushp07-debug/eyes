package studio.script.model

import studio.kernel.Lexicon
import studio.script.model.words.Line
import studio.script.model.words.P51Words
import studio.script.model.words.P52Words
import studio.script.model.words.P53Words
import studio.script.model.words.P54Words
import studio.script.model.words.P55Words
import studio.script.model.words.P56Words
import studio.script.model.words.P57Words
import studio.script.model.words.P58Words
import studio.script.model.words.P59Words
import studio.script.model.words.P60Words
import studio.script.model.words.P61Words
import studio.script.model.words.P62Words
import studio.script.model.words.P63Words
import studio.script.model.words.P64Words
import studio.script.model.words.P65Words
import studio.script.model.words.P66Words
import studio.script.model.words.P67Words
import studio.script.model.words.P68Words
import studio.script.model.words.P69Words
import studio.script.model.words.P70Words
import studio.script.model.words.P71Words
import studio.script.model.words.P72Words
import studio.script.model.words.P73Words
import studio.script.model.words.P74Words
import studio.script.model.words.P75Words
import studio.script.model.words.PhaseWords

/** The words of Phases 51 to 75. They belong to the engine and never enter a pack, a save or the story state. */
public object Words {
    internal val phases: List<PhaseWords> =
        listOf(
            P51Words.words,
            P52Words.words,
            P53Words.words,
            P54Words.words,
            P55Words.words,
            P56Words.words,
            P57Words.words,
            P58Words.words,
            P59Words.words,
            P60Words.words,
            P61Words.words,
            P62Words.words,
            P63Words.words,
            P64Words.words,
            P65Words.words,
            P66Words.words,
            P67Words.words,
            P68Words.words,
            P69Words.words,
            P70Words.words,
            P71Words.words,
            P72Words.words,
            P73Words.words,
            P74Words.words,
            P75Words.words,
        )

    internal val keys: Set<String> = phases.flatMap { phase -> phase.lines.map { it.first } }.toSet()

    /** All built-in words for the language tag of a title or a reader. Without a tag they are English. */
    public fun of(language: String?): Lexicon {
        val tag = language.orEmpty()
        val words = phases.flatMap { it.lines.asList() }.associate { (key, line) -> key to line.form(tag) }
        return Lexicon.layered(Lexicons.defaults, Lexicon(words))
    }

    internal fun Line.form(tag: String): String =
        when {
            tag.startsWith("hi-Latn", ignoreCase = true) -> hinglish
            tag.substringBefore('-').equals("hi", ignoreCase = true) -> hindi
            else -> english
        }
}
