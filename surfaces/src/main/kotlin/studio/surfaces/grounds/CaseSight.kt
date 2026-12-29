package studio.surfaces.grounds

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.Cases
import studio.engine.query.OptionView
import studio.script.model.Contact
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

/** One frame of the table. [offers] are the writer's own ways to say it, empty until the listener has refused three times. */
@Immutable
internal data class CaseSight(
    val listener: Contact,
    val board: Cases.Board,
    val laid: Laid,
    val papers: PersistentList<PaperSight>,
    val offers: PersistentList<OptionView> = persistentListOf(),
) {
    /** What he is about to say. Null while he has not chosen among several. */
    val words: String?
        get() {
            if (board.sentences.isEmpty()) return board.asked
            return board.sentences.firstOrNull { it.id == laid.sentence }?.words
        }

    val ready: Boolean get() = laid.waits && papers.isNotEmpty() && words != null
}

/** What a hand can do at the table. The state decides whether it may. */
@Stable
internal class CaseHands(
    val choose: (ClaimId) -> Unit = {},
    val take: (Target) -> Unit = {},
    val pick: () -> Unit = {},
    val fetch: () -> Unit = {},
    val say: () -> Unit = {},
)
