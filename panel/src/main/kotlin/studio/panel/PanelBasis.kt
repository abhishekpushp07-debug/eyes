package studio.panel

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the page may tell. It is written anew with every file, and whoever kept an earlier one sees what the numbers have
 * moved by since. After one file that would be the evening of one player, who never opened his road. So an evening is
 * counted once, when he is through with it, and only together with four others or more: between any two pages lie the
 * whole evenings of five, or of nobody. "One of these five stopped here" does not say who.
 *
 * Counted is what stands in a sum, and no sum knows who is in it. So nothing moves when somebody leaves, and nothing of
 * him stays.
 *
 * An open road hides nobody and waits for nobody. Whoever changes his mind about it would give the others away, because
 * his part could be taken out of an earlier page. So the evenings that were counted without his road never stand on it,
 * and whoever has shown it is counted only as long as it is open.
 */
public class PanelBasis private constructor(
    private val kept: PageMemory,
    /** Everything that players have handed in, without what an open road must not tell. */
    public val handedIn: List<PanelFile>,
    /** Every number and every road of the page. Roads and words wait for nobody. */
    public val report: PanelReport,
    /** Somebody opened his road after he had been counted, or closed it after it had stood on a page. */
    public val isRoadCut: Boolean = false,
) {
    /** The next page, when these are the files that are there. For [place] see [PanelReport.of]. */
    public fun next(
        files: List<PanelFile>,
        today: PanelDay,
        place: (PanelLine) -> PanelLine = { it },
    ): PanelBasis {
        val all = players(files, place).filter { it.yes.counts != null }
        val roads = kept.roads + all.filter { it.yes.road != null }.map { it.mark.shown }
        val shut = all.filter { it.mark.shown !in roads }
        val known = kept.crowds.map { it.episode }
        val new = shut.flatMap { it.episodes }.distinct() - known.toSet()
        val crowds = (kept.crowds + new.map { Crowd(it) }).map { it.next(shut, today) }.filter { it.isCounted }
        val told = files.map { if (it.mark.shown in roads) it.without(crowds) else it }
        // Of a panel that has shrunk below five there is no number at all, however many there have been.
        val sums = if (all.size < GroupCounts.SMALLEST) emptyMap() else crowds.associate { it.episode to it.told }
        val isCut = told != files || all.any { it.yes.road == null && it.mark.shown in roads }
        return PanelBasis(PageMemory(crowds, roads), told, PanelReport.of(players(told, place), sums), isCut)
    }

    private fun players(
        files: List<PanelFile>,
        place: (PanelLine) -> PanelLine,
    ) = files.groupBy { it.mark }.values.map { Player(it, place) }

    private fun PanelFile.without(crowds: List<Crowd>): PanelFile {
        val counted = crowds.filter { mark.shown in it.who }.map { it.episode }
        return copy(records = records.filter { it.at.whole !in counted })
    }

    /** Nothing stays of him. */
    public fun without(shown: String): PanelBasis =
        fresh(PageMemory(kept.crowds.map { it.copy(who = it.who - shown) }, kept.roads - shown))

    /** What has to be kept for the next page. It says who has been counted, so it lies where their files lie. */
    public fun text(): String = json.encodeToString(PageMemory.serializer(), kept)

    public companion object {
        private val json =
            Json {
                allowStructuredMapKeys = true
                useArrayPolymorphism = true
            }

        /**
         * Reads what [text] kept, or begins when there is nothing. Throws [IllegalArgumentException] when it is damaged:
         * to begin anew then would count everybody twice.
         */
        public fun read(text: String): PanelBasis =
            fresh(if (text.isBlank()) PageMemory() else json.decodeFromString(PageMemory.serializer(), text))

        private fun fresh(kept: PageMemory) = PanelBasis(kept, emptyList(), PanelReport.of(emptyList()))
    }
}

@Serializable
private data class PageMemory(
    val crowds: List<Crowd> = emptyList(),
    /** Whose road has ever stood on a page. Everybody can take his part out of a count, so he hides nobody. */
    val roads: Set<String> = emptySet(),
)

/** Who has been counted in one edition of an [episode], and what they did there, all in one sum. */
@Serializable
private data class Crowd(
    val episode: PanelLine,
    val who: Set<String> = emptySet(),
    val told: Evenings = Evenings(),
    /** What all of them said alike of themselves so far. */
    val waiting: Map<AfterQuestion, Answers> = emptyMap(),
) {
    val isCounted: Boolean get() = told != Evenings()

    fun next(
        players: List<Player>,
        today: PanelDay,
    ): Crowd {
        val come = players.filter { it.mark.shown !in who && it.isThrough(episode, today) }
        if (come.size < GroupCounts.SMALLEST) return this
        // "One of them never came back" is a name when only one of them handed in late enough for that.
        val isSilenceTold = come.count { it.hadTime(episode) } >= GroupCounts.SMALLEST
        val (new, still) = Evenings.of(come, episode, isSilenceTold).told(waiting)
        return copy(who = who + come.map { it.mark.shown }, told = told + new, waiting = still)
    }
}
