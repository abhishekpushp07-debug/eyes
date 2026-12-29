package studio.surfaces.hearing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.shell.PageBackHandler

/** What he has in his hands and before his eyes during one sitting. Nothing in here knows whether the room waits for something. */
@Stable
internal class HearingState(
    settled: Int,
) {
    val pen = RecordPen(settled)
    val table = Table()

    /** The line of the record he answers. Without one it is what was just said. */
    var held: Int? by mutableStateOf(null)
        private set

    /** What the bench says to a paper that it does not take. */
    var word: String? by mutableStateOf(null)

    fun take(line: Int) {
        held = line.takeIf { it != held }
    }

    fun release() {
        held = null
    }
}

@Immutable
internal class HearingActs(
    val lay: (paper: String, mark: Int?) -> Unit,
    val fetch: () -> Unit,
)

/** The room, the record and his table, always in this order and always all three. */
@Composable
internal fun hearing(
    sheet: RecordSheet,
    plan: RoomPlan,
    state: HearingState,
    acts: HearingActs,
    still: (@Composable () -> Unit)? = null,
) {
    val reading = state.table.reading
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        room(plan, folded = reading != null, still = still)
        Box(Modifier.weight(END)) {
            // A screen reader does not wander into what the paper covers.
            Column(if (reading == null) Modifier else Modifier.clearAndSetSemantics {}) {
                recordPage(
                    sheet,
                    state.pen,
                    state.held,
                    state::take,
                    Modifier.weight(END).padding(horizontal = SIDE.dp),
                )
                state.word?.let { benchWord(it) }
                tableEdge(state.table, acts.fetch)
            }
            if (reading != null) paperInHand(reading, state, acts)
        }
    }
}

@Composable
private fun paperInHand(
    paper: TablePaper,
    state: HearingState,
    acts: HearingActs,
) {
    val table = state.table
    val hands =
        remember(paper.id, state, acts) {
            PaperActs(table::mark, { acts.lay(paper.id, table.markOn(paper.id)) }, table::putBack)
        }
    PageBackHandler(table::putBack)
    openPaper(paper, table.markOn(paper.id), state.held, hands, Modifier.fillMaxSize().padding(horizontal = SIDE.dp))
}

/** Dry words on the edge of the table. No colour and no sign tells what they mean for him. */
@Composable
private fun benchWord(words: String) =
    Text(
        words,
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.onPaper)
            .padding(start = EDGE_ROOM.dp, top = COLUMN.dp, end = EDGE_ROOM.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        Studio.type.bodySmall,
        Studio.colors.paper,
    )

private const val SIDE = 8
