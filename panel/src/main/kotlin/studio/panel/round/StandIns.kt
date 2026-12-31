package studio.panel.round

/** Something a player meets that is not the real one yet. Episode 0 is the title itself, which he sees first. */
@Suppress("LongParameterList") // One row of the list.
public data class StandIn(
    val episode: Int,
    val kind: String,
    val asset: String,
    /** SHA-256 of what stands in for it, or null while there is no file. Nobody can say yes to what he cannot look at. */
    val digest: String?,
    /** It is the real one. The owner is asked about it only when he said yes to it and the file was exchanged since. */
    val real: Boolean = false,
    /** Every season counts its episodes from one. */
    val season: Int = 1,
    /** What the digest covers when that is more than one file: a room and its views. Only for whoever is asked. */
    val files: List<String> = emptyList(),
)

/** What the owner has said about one [StandIn]. A yes to a file that was exchanged since is no yes to this one. */
public enum class OwnersWord { YES, YES_TO_ANOTHER_FILE, NOTHING }

public data class StandInRow(
    val standIn: StandIn,
    val word: OwnersWord,
)

/**
 * Everything of a round that is not the real one yet, each with the owner's word on it, and every real one that is no
 * longer the file he said yes to. [all] holds the whole title, in the order in which a player meets it. There is no yes to
 * all of them: he says it to what he has seen.
 */
public class StandIns(
    story: RoundStory,
    all: List<StandIn>,
) {
    private val met: List<StandInRow> =
        all
            .filter { story.holds(it.season, it.episode) }
            .sortedWith(compareBy({ it.season }, { it.episode }))
            .distinctBy { it.kind to it.asset }
            .map { StandInRow(it, story.wordOn(it)) }

    public val rows: List<StandInRow> =
        met.filterNot { it.standIn.real && it.word != OwnersWord.YES_TO_ANOTHER_FILE }

    /** Real ones without any yes. They stand in nobody's way, but nobody would notice if one of them was exchanged. */
    public val unseen: List<StandIn> =
        met.filter { it.standIn.real && it.word == OwnersWord.NOTHING }.map { it.standIn }

    /** What keeps the round from strangers. */
    public val open: List<StandInRow> = rows.filter { it.word != OwnersWord.YES }

    /** The real one is there, so these can leave the file. A yes for a later episode is not done with: it waits. */
    public val doneWith: List<PlaceholderYes> =
        story.placeholders.filter { yes -> all.none { !it.real && it.asset == yes.asset } }

    private fun RoundStory.wordOn(standIn: StandIn): OwnersWord {
        val list = if (standIn.real) accepted.orEmpty() else placeholders
        val said = list.filter { it.asset == standIn.asset }
        return when {
            said.any { it.digest == standIn.digest } -> OwnersWord.YES
            said.isNotEmpty() -> OwnersWord.YES_TO_ANOTHER_FILE
            else -> OwnersWord.NOTHING
        }
    }
}
