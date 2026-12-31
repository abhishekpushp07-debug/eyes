package studio.script.cli.story

import org.tomlj.Toml
import org.tomlj.TomlArray
import org.tomlj.TomlTable
import studio.kernel.Hash
import studio.kernel.SourceRef
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

/** Something the studio found, with the [also] that belongs to it, such as the first of two spellings. */
internal data class Doubt(
    val code: String,
    val ref: SourceRef,
    val also: SourceRef? = null,
)

/** A doubt with its mark, by which book/answers.toml names it. */
internal data class Question(
    val id: String,
    val doubt: Doubt,
    val ask: Ask,
)

/**
 * What only the writer can say. She picks one of [choices], and [otherwise] tells what happens when she never does.
 * The words come from docs/questions.md alone, so nothing of the story is ever in them.
 */
internal data class Ask(
    val words: String,
    val choices: List<String>,
    val otherwise: String,
    val stops: Boolean,
)

/**
 * Turns doubts into questions, those that stop the evening first. [line] gives the text a question stands on. Words take none of
 * those away, only the cure does.
 */
internal class Questions(
    private val line: (SourceRef) -> String?,
) {
    /**
     * Without those whose mark is among the [answered]. Where he can only guess, "I show it to him earlier" is a promise and
     * not yet a cure: there the mark has to be among the [meant].
     */
    fun of(
        doubts: List<Doubt>,
        answered: Set<String> = emptySet(),
        meant: Set<String> = answered,
    ): List<Question> {
        val seen = mutableMapOf<String, Int>()
        return doubts
            .distinct()
            .sortedWith(compareBy({ it.ref.file }, { it.ref.line }))
            .mapNotNull { doubt -> rows[doubt.code]?.let { row -> doubt to row } }
            .map { (doubt, row) ->
                // A line further down is the same question. The same words twice are two of them.
                val mark =
                    listOf(
                        doubt.code,
                        doubt.ref.file,
                        line(doubt.ref)?.trim() ?: doubt.ref.line,
                    ).joinToString("\n")
                val times = seen.merge(mark, ONE, Int::plus)
                val id = Hash.sha256("$mark\n$times".encodeToByteArray()).hex.take(MARK)
                Question(id, doubt, row)
            }.filterNot { !it.ask.stops && it.id in (if (it.doubt.code in Moved.guesses) meant else answered) }
            .sortedByDescending { it.ask.stops }
    }

    companion object {
        private const val MARK = 8
        private const val ONE = 1
        private const val FILE = "/questions.md"
        private val cell = Regex("""(?<!\\)\|""")

        /** By code. */
        val rows: Map<String, Ask> by lazy {
            val lines = checkNotNull(Question::class.java.getResourceAsStream(FILE)).bufferedReader().readLines()
            lines
                .filter { it.startsWith("| `") }
                .associate { line ->
                    val (code, words, choices, otherwise, stops) =
                        line
                            .trim(
                                '|',
                            ).split(cell)
                            .map { it.trim().replace("\\|", "|") }
                    code.trim('`') to Ask(words, choices.split(" / "), otherwise, stops == "yes")
                }
        }

        /** The marks that book/answers.toml of a title names, with an answer that holds [word]. A row without words is none yet. */
        fun answered(
            title: Path,
            word: String = "",
        ): Set<String> {
            val file = title.resolve("book/answers.toml").takeIf { it.exists() } ?: return emptySet()
            val rows = Toml.parse(file.readText()).get("answer") as? TomlArray ?: return emptySet()
            return List(rows.size(), rows::get)
                .filterIsInstance<TomlTable>()
                .filter { row ->
                    row
                        .get("say")
                        ?.toString()
                        .orEmpty()
                        .let { it.isNotBlank() && it.contains(word, ignoreCase = true) }
                }.mapNotNull { it.get("id")?.toString() }
                .toSet()
        }
    }
}
