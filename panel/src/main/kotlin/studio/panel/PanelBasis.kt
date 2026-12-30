package studio.panel

/**
 * Whose files stand under the counts. The page is written anew with every file, and whoever still has the last page
 * sees what the numbers moved by. After one file that would be the evening of one player, who never opened his road. So
 * the counts go on only when five of those who keep their road to themselves have brought something new, and until then
 * they stay as they were. "One of these five stopped here" does not say who.
 */
public class PanelBasis private constructor(
    /** Everybody as he was when the counts last went on, and nothing in the place of one who has left since. */
    private val last: List<PanelFile?>,
    /** Everything that players have handed in. Roads and ticked words are read from here at once. */
    public val handedIn: List<PanelFile>,
    /** What is counted. Nobody, while somebody is in the last counts who no longer wants to be. */
    public val counted: List<PanelFile>,
    /** Somebody has brought something new, and the counts do not have it yet. */
    public val isHeld: Boolean,
) {
    /** The next page, when these are the files that are there. */
    public fun next(files: List<PanelFile>): PanelBasis {
        val now =
            files
                .groupBy { it.mark }
                .values
                .map { Player(it).asOne() }
                .filter { it.yes.counts != null }
        val before = last.closed()
        val both = (before.filterNotNull() + now.closed().filterNotNull()).groupBy { it.mark }.values
        val moved = before.count { it == null } + both.count { it.size == ONCE || it.first() != it.last() }
        val goesOn = moved == NOBODY || moved >= GroupCounts.SMALLEST
        return if (goesOn) PanelBasis(now, files, now, false) else PanelBasis(last, files, asBefore(now), true)
    }

    /** The files of the last counts, under what each of them says today. */
    private fun asBefore(now: List<PanelFile>): List<PanelFile> {
        val today = now.associate { it.mark to it.yes }
        if (last.closed().any { it == null || it.mark !in today }) return emptyList()
        return last.filterNotNull().mapNotNull { old -> today[old.mark]?.let { old.copy(yes = it) } }
    }

    /** Nothing stays of him, only that there was somebody. An open road is not missed: everybody could see it. */
    public fun without(shown: String): PanelBasis {
        val (his, others) = last.partition { it != null && it.mark.shown == shown }
        val missed: List<PanelFile?> = his.filter { it?.yes?.road == null }.map { null }
        return PanelBasis(others + missed, emptyList(), emptyList(), true)
    }

    /** What has to be kept for the next page. It holds what players did, so it lies where their files lie. */
    public fun text(): String = last.joinToString(BETWEEN) { it?.text(it.paper.handed) ?: LEFT }

    /** Those who keep their road to themselves, and nobody where they are too few to be counted. */
    private fun List<PanelFile?>.closed(): List<PanelFile?> =
        filter { it?.yes?.road == null }.takeIf { it.size >= GroupCounts.SMALLEST }.orEmpty()

    public companion object {
        private const val NOBODY = 0
        private const val ONCE = 1
        private const val BETWEEN = "\n\n"
        private const val LEFT = "{}"

        /** Reads what [text] kept, or begins when there is nothing. */
        public fun read(text: String): PanelBasis {
            val last = text.split(BETWEEN).filter(String::isNotBlank).map(PanelFile::read)
            return PanelBasis(last, emptyList(), emptyList(), true)
        }
    }
}
