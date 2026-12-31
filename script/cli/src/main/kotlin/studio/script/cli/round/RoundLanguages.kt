package studio.script.cli.round

import studio.panel.PanelLanguage
import studio.panel.round.RoundStory
import studio.script.compiler.text.Glossary
import studio.script.compiler.text.ReadState
import studio.script.compiler.text.SecondReader
import studio.script.compiler.text.TwinFault
import studio.script.compiler.text.TwinLine
import studio.script.compiler.text.TwinRule
import studio.script.compiler.text.Twins
import studio.script.compiler.text.TypedAnswer

/** Every line of a title beside its words in one language, by episode and in the order of the story. */
internal class LanguageTable(
    val language: PanelLanguage,
    val lines: List<Pair<Int, TwinLine>>,
    val glossary: Glossary,
    val reader: SecondReader,
)

/** How far one language is through the last episode of a round. */
internal data class RoundLanguage(
    val language: PanelLanguage,
    val lines: Int,
    /** How many of the [lines] have words, and how many of those a second person has read. */
    val withWords: Int,
    val read: Int,
    /** What a player would stumble over. A clue with another number in it is as much a gap as a line without words. */
    val gaps: List<TwinFault>,
) {
    /** A language is whole or it is not there. Nobody is handed half a story in his language and half in another one. */
    val whole: Boolean get() = gaps.isEmpty() && lines > NONE

    companion object {
        private const val NONE = 0

        /** An episode after the round may still be in the making. */
        fun of(
            table: LanguageTable,
            story: RoundStory,
            typed: List<Pair<Int, TypedAnswer>> = emptyList(),
        ): RoundLanguage {
            val said = table.lines.filter { (episode, _) -> episode <= story.through }.map { it.second }
            val lines = said.filter { it.source.isNotBlank() }
            val answers = typed.filter { (episode, _) -> episode <= story.through }.map { it.second }
            val gaps = Twins(lines, table.glossary, table.language.tag, answers).faults()
            return RoundLanguage(
                table.language,
                lines.size,
                lines.size - gaps.count { it.rule == TwinRule.MISSING },
                lines.count { it.target.isNotBlank() && table.reader.state(it) == ReadState.READ },
                gaps,
            )
        }
    }
}

/** The language a title is written in. It is in every build of it, and there is nothing to translate. */
internal fun languageOf(locale: String): PanelLanguage =
    PanelLanguage.entries.first { it == PanelLanguage.ENGLISH || locale.startsWith(it.tag, ignoreCase = true) }

/** Hinglish is Hindi in Latin letters, so it comes first where a tag is compared by its beginning. */
internal val PanelLanguage.tag: String
    get() =
        when (this) {
            PanelLanguage.HINGLISH -> "hi-Latn"
            PanelLanguage.HINDI -> "hi"
            PanelLanguage.ENGLISH -> "en"
        }
