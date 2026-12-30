package studio.panel

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Whose files stand under the counts. The page is written anew with every file, and whoever kept an earlier one sees what
 * the numbers have moved by since. After one file that would be the evening of one player, who never opened his road. So
 * those who keep their road to themselves are counted anew only when the new counts differ from every earlier page by
 * nobody or by five of them, and until then they stay as they were. "One of these five stopped here" does not say who.
 *
 * An open road hides nobody and waits for nobody. Whoever changes his mind about it would give the others away, because
 * his part could be taken out of an earlier page. So whoever has been counted without his road stays in the counts as he
 * was, and his road begins after that. Whoever has shown it is counted only as long as it is open.
 */
@Suppress("LongParameterList") // Everything that one page is made of.
public class PanelBasis private constructor(
    private val past: Past,
    /** Those who keep their road to themselves, as they stand under the last numbers. */
    private val last: List<PanelFile>,
    /** Everything that players have handed in, without what an open road must not tell. Roads and words wait for nobody. */
    public val handedIn: List<PanelFile>,
    /** What is counted. Nobody, while somebody is in the last counts who no longer wants to be. */
    public val counted: List<PanelFile>,
    /** How many players more have to bring something new before the counts go on. */
    public val waitsFor: Int = NOBODY,
    /** Somebody opened his road after he had been counted, or closed it after it had stood on a page. */
    public val isRoadCut: Boolean = false,
) {
    public val isHeld: Boolean get() = waitsFor > NOBODY

    /** The next page, when these are the files that are there. */
    public fun next(files: List<PanelFile>): PanelBasis {
        val people =
            files
                .groupBy { it.mark }
                .values
                .map { Player(it).asOne() }
                .filter { it.yes.counts != null }
        val seen = past.copy(roads = past.roads + people.filter { it.yes.road != null }.map { it.mark.shown })
        val (changed, steady) =
            people.partition { it.mark.shown in seen.roads && (it.yes.road == null || past.counted(it)) }
        val (open, shut) = (steady + changed.mapNotNull(::asCounted)).partition { it.yes.road != null }
        val roads = files.map { file -> if (changed.any { it.mark == file.mark }) past.after(file) else file }
        // Who has not played yet is behind no number, so he hides nobody.
        val crowd = shut.filter { it.records.isNotEmpty() }
        val now = Numbers(crowd.associate { it.mark.shown to it.evening() })
        val waits = past.pages.maxOfOrNull { it.missingTo(now) } ?: NOBODY
        val isCut = changed.isNotEmpty()
        return when {
            crowd.size < GroupCounts.SMALLEST -> PanelBasis(seen, last, roads, shut + open, NOBODY, isCut)
            waits == NOBODY -> PanelBasis(seen.with(now), crowd, roads, shut + open, NOBODY, isCut)
            isAllThere(people) -> PanelBasis(seen, last, roads, last + open, waits, isCut)
            else -> PanelBasis(seen, last, roads, emptyList(), waits, isCut)
        }
    }

    /** As he was when he was counted last, without what he has deleted since. Nothing when he was not in the last counts. */
    private fun asCounted(his: PanelFile): PanelFile? =
        last.find { it.mark == his.mark }?.let { old -> old.copy(records = old.records.filter { it in his.records }) }

    /** The last counts may stand on only while everybody in them wants to be there, with everything they say of him. */
    private fun isAllThere(people: List<PanelFile>): Boolean =
        past.pages.last().left == NOBODY &&
            last.all { old -> people.any { it.mark == old.mark && it.records.containsAll(old.records) } }

    /** Nothing stays of him, only that there was somebody. */
    public fun without(shown: String): PanelBasis {
        val pages = past.pages.map { if (shown in it.who) Numbers(it.who - shown, it.left.inc()) else it }
        val others = last.filter { it.mark.shown != shown }
        return PanelBasis(Past(pages, past.roads - shown), others, emptyList(), emptyList())
    }

    /** What has to be kept for the next page. It holds what players did, so it lies where their files lie. */
    public fun text(): String =
        (listOf(Json.encodeToString(Past.serializer(), past)) + last.map { it.text(it.paper.handed) })
            .joinToString(BETWEEN)

    public companion object {
        private const val BETWEEN = "\n\n"

        /**
         * Reads what [text] kept, or begins when there is nothing. Throws [IllegalArgumentException] when it is damaged:
         * to begin anew then would move the numbers by one player.
         */
        public fun read(text: String): PanelBasis {
            if (text.isBlank()) return PanelBasis(Past(), emptyList(), emptyList(), emptyList())
            val rows = text.split(BETWEEN)
            val last = rows.drop(ONE).map { requireNotNull(PanelFile.read(it)) { "A counted file is damaged" } }
            return PanelBasis(Json.decodeFromString(Past.serializer(), rows.first()), last, emptyList(), emptyList())
        }
    }
}

private const val NOBODY = 0
private const val ONE = 1

/** What the earlier pages told, as far as the next one has to know it. */
@Serializable
private data class Past(
    val pages: List<Numbers> = emptyList(),
    /** Whose road has ever stood on a page. Everybody can take his part out of a count. */
    val roads: Set<String> = emptySet(),
) {
    fun counted(his: PanelFile): Boolean = pages.any { his.mark.shown in it.who }

    /** The same numbers twice are one page. The last one is the one that a writer waits in front of. */
    fun with(now: Numbers): Past = copy(pages = pages - now + now)

    /** Only what he did after the last evening that he was counted with. */
    fun after(file: PanelFile): PanelFile {
        val until = pages.mapNotNull { it.who[file.mark.shown]?.day }.maxOrNull() ?: return file
        return file.copy(records = file.records.filter { it.day > until })
    }
}

/** Who stood under the numbers of one page, and how many of them have left the panel since. */
@Serializable
private data class Numbers(
    val who: Map<String, Evening>,
    val left: Int = NOBODY,
) {
    /** How many players are missing before nobody can say who made the difference. */
    fun missingTo(next: Numbers): Int {
        val moved = left + (who.keys + next.who.keys).count { who[it] != next.who[it] }
        return if (moved in ONE..<GroupCounts.SMALLEST) GroupCounts.SMALLEST - moved else NOBODY
    }
}

/** How far somebody was, and a sum over everything that can move a number. The day of his file alone moves none. */
@Serializable
private data class Evening(
    val day: PanelDay,
    val sum: Int,
)

private fun PanelFile.evening(): Evening {
    val isSilent = Player(listOf(this)).facts().values.any { PanelFact.Loss.SILENT in it }
    return Evening(records.maxOf { it.day }, (records.map { lineFor(it).orEmpty() }.sorted() to isSilent).hashCode())
}
