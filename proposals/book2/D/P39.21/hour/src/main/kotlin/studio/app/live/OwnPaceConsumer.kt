package studio.app.live

import studio.app.live.ArrivalCoordinator.*
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings.OwnEdit
import studio.ui.hub.live.LiveSettings.OwnJournal

/** One synchronous writer. Gate reads check the full key and unspent release. Unknown reads return null. */
internal class OwnPaceConsumer(
    private val app: ArrivalCoordinator,
    private val visit: Visit,
    private val edit: OwnEdit,
    private val writer: OwnJournal,
    private val cadence: ChoiceCadence,
    private val waiting: (Key) -> Boolean?,
    private val installed: () -> Effects?,
    private val clearGate: (OwnPace) -> Boolean,
) {
    data class Effects(val key: Key, val alarm: Wake?, val posted: Boolean)

    fun state(): OwnPaceState? {
        val key = app.selectedKey(visit) ?: return null
        val selection = edit.after.selection
        if (selection.title != key.title || selection.occurrence != key.occurrence || !edit.current(writer, cadence)) {
            return null
        }
        val gate = waiting(key) ?: return null
        val actual = installed() ?: return null
        if (actual.key != key || actual.alarm?.let { it.title != key.title } == true ||
            app.selectedKey(visit) != key || !edit.current(writer, cadence)) return null
        return OwnPaceState(OwnPace(key, selection.revision), actual.key, gate, actual.alarm, actual.posted)
    }

    fun reconcile(): Boolean {
        val choice = state()?.edit ?: return false
        return app.reconcileOwnPace(visit, choice, ::state, clearGate)
    }
}
