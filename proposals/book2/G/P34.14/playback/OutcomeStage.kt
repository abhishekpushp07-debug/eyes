package studio.engine.director

import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.script.model.ir.OutcomePoint

/** Mirror the replay anchor in UpdatePolicy. Bookmarks do not own presentation. */
internal class OutcomeStage(journal: Journal, delays: Map<OutcomePoint, Long>) {
    val position = journal.inputs.indexOfLast { it !is Input.SavePin && it !is Input.DropPin }.inc()
    val trailingBookmark = position < journal.inputs.size
    val schedule = delays.toMap()
}
