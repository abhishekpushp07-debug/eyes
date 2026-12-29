package studio.panel

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.EndingId
import studio.script.model.seal.BuildMark
import java.io.File

/**
 * What the panel wrote about the endings: the words for the owner, in a folder of his own, and counts for the gate.
 * The words lie under the ending, by day and then by the alphabet, so nothing says any more who wrote which.
 */
public class SaidOfEnding private constructor(
    /** For each ending one set of words for each player. */
    private val said: Map<EndingId, List<Set<PanelWords>>>,
) {
    /**
     * How many answers are filed for each ending. Where fewer than five players wrote about one ending no ending has a
     * number, as in [SeasonReach.stoppedAfter].
     */
    public val counts: Map<EndingId, Int> =
        if (GroupCounts.split(said) == null) emptyMap() else said.mapValues { (_, all) -> all.sumOf { it.size } }

    /**
     * Writes `said-of-endings/<id>.jsonl` in [folder], a day and an answer in each line. All of them are written anew
     * each time, so nothing stays of somebody who left. What the [book] knows of a player is cut out of the words, and
     * so is every time of day.
     */
    public fun file(
        folder: File,
        book: PanelBook,
    ) {
        val home = File(folder, HOME).canonicalFile
        // Through links and `..`. Any working copy counts: what lies in one is pushed some day.
        require(generateSequence(home, File::getParentFile).none { it.resolve(".git").exists() }) {
            "What the panel wrote belongs into the owner's own folder, never into a repository"
        }
        home.mkdirs()
        home
            .listFiles()
            .orEmpty()
            .filter { it.extension == ROWS }
            .forEach(File::delete)
        val cut = book.cut()
        for ((ending, players) in said) {
            val rows = players.flatten().map { it.day.toString() to it.text.replace(cut, GAP) }
            val sorted = rows.sortedWith(compareBy({ it.first }, { it.second }))
            home.resolve("$ending.$ROWS").writeText(sorted.joinToString("") { (day, text) -> row(day, text) })
        }
    }

    private fun row(
        day: String,
        text: String,
    ) = buildJsonObject {
        put("day", day)
        put("text", text)
    }.toString() + "\n"

    /** Whole names, and each part of one that is long enough to be a name and not an "of". The longest goes first. */
    private fun PanelBook.cut(): Regex {
        val parts = guests.flatMap { it.name.split(Regex("\\s+")) }.filter { it.length >= NAME }
        val whole = guests.flatMap { listOf(it.name, it.phone) }
        val known = (parts + whole).map(String::trim).filter(String::isNotEmpty).sortedByDescending(String::length)
        val signs = guests.flatMap { listOf(it.door.code, it.door.mark) }.map { it.replace("-", "[- ]?") }
        val all = known.map(Regex::escape) + signs + TIME
        return Regex(all.joinToString("|", "(?<!$LETTER)(?:", ")(?!$LETTER)"), RegexOption.IGNORE_CASE)
    }

    public companion object {
        private const val HOME = "said-of-endings"
        private const val ROWS = "jsonl"
        private const val GAP = "[…]"
        private const val NAME = 3
        private const val LETTER = "[\\p{L}\\p{M}\\p{N}]"
        private const val TIME = "\\p{Nd}{1,2}(?:(?:[:.]\\p{Nd}{2})+|\\s?[ap]\\.?m)"

        /**
         * [files] in the order in which they arrived: of several with one mark the last one holds, so words that he
         * has taken back are gone. [reached] says who came to which ending, because no file of a player tells it.
         * Behind the episode [last] the ending stands, and what is said of the epilogue is said of the ending.
         */
        public fun of(
            files: List<PanelFile>,
            reached: Map<BuildMark, EndingId>,
            last: PanelEpisode,
        ): SaidOfEnding {
            val said = mutableMapOf<EndingId, MutableList<Set<PanelWords>>>()
            for ((mark, file) in files.associateBy { it.mark }) {
                val ending = reached[mark] ?: continue
                val words =
                    file.words.filter {
                        it.ticked && it.at.season == last.season && it.at.episode >= last.episode
                    }
                if (words.isNotEmpty()) said.getOrPut(ending, ::mutableListOf).add(words.toSet())
            }
            return SaidOfEnding(said)
        }
    }
}
