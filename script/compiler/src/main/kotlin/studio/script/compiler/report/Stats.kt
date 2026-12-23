package studio.script.compiler.report

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.validate
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.RawEpisode
import studio.script.compiler.parse.RawItem
import studio.script.compiler.read.TomlSource
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

// Preserve the seven columns and their order in the reference season table.
@Suppress("LongParameterList")
public data class StatsRow(
    val episode: Int,
    val title: String,
    val words: Int,
    val messages: Int,
    val pins: Int,
    val proof: Int,
    val otherChoices: Int,
)

public object Stats {
    private const val NO_WORDS = 0
    private const val PROOF_KEYWORDS = "proofKeywords"

    public fun proofKeywords(rulesFile: Path): Outcome<Set<String>> {
        if (Files.notExists(rulesFile, NOFOLLOW_LINKS)) return Outcome.Ok(emptySet())
        return TomlSource.read(rulesFile).flatMap { source ->
            validate {
                val value = source.data[PROOF_KEYWORDS] ?: return@validate emptySet()
                val array = value as? JsonArray
                val prefixes =
                    array.orEmpty().mapNotNull {
                        (it as? JsonPrimitive)
                            ?.takeIf { item ->
                                item.isString
                            }?.content
                    }
                check(
                    array != null && prefixes.size == array.size && prefixes.none { it.isBlank() },
                    ProblemCode.PARSE_VALUE_INVALID,
                    SourceRef(rulesFile.fileName.toString(), source.line(PROOF_KEYWORDS)),
                ) { "Expected an array of nonblank proof keywords" }
                prefixes.toSet()
            }
        }
    }

    public fun season(
        episodes: List<RawEpisode>,
        proofKeywords: Set<String> = emptySet(),
    ): List<StatsRow> = episodes.sortedBy { it.n }.map { row(it, proofKeywords) }

    private fun row(
        episode: RawEpisode,
        keywords: Set<String>,
    ): StatsRow {
        val choices = episode.items.filterIsInstance<RawItem.Choice>()
        val proof =
            choices.count { choice ->
                choice.options.any { it.kind == OptionKind.PIN } || keywords.any { choice.prompt.startsWith(it) }
            }
        return StatsRow(
            episode.n,
            episode.title,
            words(episode.logline) + episode.items.sumOf(::words),
            episode.items.count { it is RawItem.Message },
            episode.items.count { it is RawItem.Pin },
            proof,
            choices.size - proof,
        )
    }

    // One exhaustive expression per raw line kind so new kinds require an explicit count.
    @Suppress("CyclomaticComplexMethod")
    private fun words(item: RawItem): Int =
        when (item) {
            is RawItem.Message -> words(item.text)
            is RawItem.Event -> words(item.text)
            is RawItem.Note -> words(item.text)
            is RawItem.Pin -> words(item.title) + words(item.desc)
            is RawItem.Choice -> words(item.prompt) + item.options.sumOf { words(it.label) + words(it.outcome) }
            is RawItem.LedgerLine -> words(item.text)
            is RawItem.Notif -> words(item.text)
            is RawItem.ThreadSwitch -> words(item.name)
            is RawItem.BranchOpen -> words(item.name) + words(item.desc)
            is RawItem.BranchClose -> words(item.name)
        }

    private fun words(text: String): Int {
        var count = NO_WORDS
        var inWord = false
        for (character in text) {
            // Python also treats NEXT LINE as whitespace in str.split().
            val wordCharacter = !character.isWhitespace() && character != '\u0085'
            if (wordCharacter && !inWord) count++
            inWord = wordCharacter
        }
        return count
    }
}
