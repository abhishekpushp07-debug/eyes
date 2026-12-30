package studio.desk

import kotlinx.serialization.Serializable
import studio.sim.DeskSide

/** How a line stands out: it waits for the player, the last move brought it, it has played, or it has not. */
internal enum class Look { NOW, NEW, SEEN, REST }

/** One line of a pane with the short [mark] before it. */
@Serializable
internal data class Line(
    val text: String,
    val mark: String,
    val look: Look,
)

/** What stands around the phone. */
@Serializable
internal data class DeskLists(
    val script: List<Line>,
    val answers: List<Line>,
    val flags: List<Line>,
    val pins: List<Line>,
    val pen: PenView,
)

@Serializable
internal data class Row(
    val side: DeskSide,
    val text: String,
    val name: String?,
    val time: String?,
    /** Where it stands in the script. */
    val line: Int? = null,
)

@Serializable
internal data class Talk(
    val place: String,
    val rows: List<Row>,
    val question: String,
    /** Counts the hands that were done. Who answers says which question that is for: the one of this turn. */
    val turn: Int,
)

/** All that the page shows, read from the run in one go. [message] is what the last hand came to, when the rest does not show it. */
@Serializable
internal data class DeskView(
    val title: String,
    val lines: DeskLists,
    val talk: Talk,
    val message: String,
    val busy: Boolean,
)
