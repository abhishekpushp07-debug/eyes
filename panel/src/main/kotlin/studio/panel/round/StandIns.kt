package studio.panel.round

/** Something a player meets that is not the real one yet. Episode 0 is the title itself, which he sees first. */
public data class StandIn(
    val episode: Int,
    val kind: String,
    val asset: String,
    /** SHA-256 of what stands in for it, or null while there is no file. Nobody can say yes to what he cannot look at. */
    val digest: String?,
)

/** What the owner has said about one [StandIn]. A yes to a file that was changed since is no yes to this one. */
public enum class OwnersWord { YES, YES_TO_ANOTHER_FILE, NOTHING }

public data class StandInRow(
    val standIn: StandIn,
    val word: OwnersWord,
)

/**
 * Everything of a round that is not the real one yet, each with the owner's word on it. [all] holds what is open in the
 * whole title, in the order in which a player meets it. There is no yes to all of them: he says it to what he has seen.
 */
public class StandIns(
    story: RoundStory,
    all: List<StandIn>,
) {
    public val rows: List<StandInRow> =
        all
            .filter { it.episode <= story.through }
            .sortedBy { it.episode }
            .distinctBy { it.kind to it.asset }
            .map { StandInRow(it, story.wordOn(it)) }

    /** What keeps the round from strangers. */
    public val open: List<StandInRow> = rows.filter { it.word != OwnersWord.YES }

    /** The real one is there, so these can leave the file. A yes for a later episode is not done with: it waits. */
    public val doneWith: List<PlaceholderYes> = story.placeholders.filter { yes -> all.none { it.asset == yes.asset } }

    private fun RoundStory.wordOn(standIn: StandIn): OwnersWord {
        val said = placeholders.filter { it.asset == standIn.asset }
        return when {
            said.any { it.digest == standIn.digest } -> OwnersWord.YES
            said.isNotEmpty() -> OwnersWord.YES_TO_ANOTHER_FILE
            else -> OwnersWord.NOTHING
        }
    }
}
