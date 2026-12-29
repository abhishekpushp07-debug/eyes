package studio.apps.social

import studio.kernel.Lexicon
import java.io.File

private const val PAGE = "../../docs/book3/social-look.md"
private const val ENGLISH = 1
private const val HINDI = 2
private const val HINGLISH = 3
private const val COLUMNS = 4
private val row = Regex("""\| `((?:social|stream)\.[^`]+)` \|.*""")

/** The table of the look page is the one place that holds the words until the lexicon of this phase has them. */
internal object SampleWords {
    private val table: List<List<String>> =
        File(PAGE).readLines().filter(row::matches).map { line ->
            line.trim('|').split(" | ").map { it.trim(' ', '`') }
        }

    val english: Map<String, String> = language(ENGLISH)
    val hindi: Map<String, String> = language(HINDI)
    val hinglish: Map<String, String> = language(HINGLISH)

    fun lexicon(words: Map<String, String>): Lexicon = Lexicon(words)

    private fun language(column: Int): Map<String, String> =
        table.associate { cells ->
            check(cells.size == COLUMNS) { "Three languages are needed for ${cells.first()}" }
            cells.first() to cells[column]
        }
}
