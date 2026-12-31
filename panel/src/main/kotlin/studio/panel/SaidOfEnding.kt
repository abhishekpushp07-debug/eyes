package studio.panel

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.EndingId
import studio.script.model.seal.BuildMark
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.text.Normalizer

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
        clear(home)
        val cut = book.cut()
        for ((ending, players) in said) {
            val rows = players.flatten().map { it.day.toString() to it.text.oneForm().replace(cut, GAP) }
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

    /**
     * Whole names, and each part of one that is long enough to be a name and not an "of". The longest goes first.
     * A mark or a code is found with O for 0, too, as the door reads it.
     */
    private fun PanelBook.cut(): Regex {
        val parts = guests.flatMap { guest -> Regex("$LETTER{$NAME,}").findAll(guest.name).map { it.value } }
        val whole = guests.flatMap { listOf(it.name, it.phone) }
        val known = (parts + whole).map(String::trim).filter(String::isNotEmpty).sortedByDescending(String::length)
        val signs = guests.flatMap { listOf(it.door.code, it.door.mark) }
        val kind = signs.map { it.replace("0", "[0O]").replace("1", "[1IL]").replace("-", BETWEEN) }
        val all = (known.map { Regex.escape(it.oneForm()) } + kind).joinToString("|", "(?<!$LETTER)(?:", ")(?!$LETTER)")
        return Regex("$all|$NUMBER|$TIME", RegexOption.IGNORE_CASE)
    }

    /** A nukta or an accent is one sign on one keyboard and two on another. */
    private fun String.oneForm() = Normalizer.normalize(this, Normalizer.Form.NFC)

    public companion object {
        private const val HOME = "said-of-endings"
        private const val ROWS = "jsonl"
        private const val GAP = "[…]"
        private const val NAME = 3
        private const val LETTER = "[\\p{L}\\p{M}\\p{N}]"
        private const val BETWEEN = "[ \\u00a0\\u2010-\\u2015-]{0,3}"

        /** Seven digits and more, as somebody writes a telephone number. */
        private const val NUMBER = "\\p{Nd}(?:[ -]?\\p{Nd}){6,}"

        /** `23:40:12`, `9 PM`, `11.30pm`, and the word for the hour in both scripts. Also behind a letter: `at9:30`. */
        private const val HOUR = "\\s?(?:[ap]\\.?m|o.clock|baje|बजे)(?!$LETTER)"
        private const val TIME = "(?<!\\p{Nd})\\p{Nd}{1,2}(?:(?:[:.]\\p{Nd}{2})*$HOUR|(?:[:.]\\p{Nd}{2})+)"

        /**
         * Deletes what was filed in [folder], because nothing in it says whose words they are. A file of the owner's own
         * stays there, and what lies behind a link is left to him.
         */
        public fun forget(folder: File) {
            val home = File(folder, HOME)
            if (!Files.isDirectory(home.toPath(), NOFOLLOW_LINKS)) return
            clear(home)
            home.delete()
        }

        private fun clear(home: File) {
            val rows = home.listFiles().orEmpty().filter { it.extension == ROWS }
            rows.forEach { Files.delete(it.toPath()) }
        }

        /**
         * [files] in the order in which they arrived: of several with one mark the one he handed in last holds, whatever
         * was copied last, so words that he has taken back are gone. [reached] says who came to which ending, because no
         * file of a player tells it. Behind the episode [last] the ending stands, and what is said of the epilogue is said
         * of the ending.
         */
        public fun of(
            files: List<PanelFile>,
            reached: Map<BuildMark, EndingId>,
            last: PanelEpisode,
        ): SaidOfEnding {
            val said = mutableMapOf<EndingId, MutableList<Set<PanelWords>>>()
            for ((mark, file) in files.sortedBy { it.paper.handed }.associateBy { it.mark }) {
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
