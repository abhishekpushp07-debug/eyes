package studio.ui.hub.live

import studio.services.core.access.EpisodeAccess

/** Under the title writer, current rechecks access and retains a Visit only while its inputs are unchanged. */
class WaitingRow(
    private val current: () -> Visit?,
    private val formatDayAndTime: (Long) -> String,
    private val sendOpenNow: (Visit) -> Unit,
) {
    class Display internal constructor(val access: EpisodeAccess, val arrival: String?)

    private var owner: Visit? = null
    private var visible: Display? = null

    /** Observe on entry, relevant state changes and the access deadline. No countdown or independent clock. */
    fun observe(): Display? {
        val visit = current()
        if (visit === owner) return visible
        owner = null
        visible = null
        if (visit == null || visit.title.isBlank() || visit.surface != Surface.TitlePage) return null
        val access = visit.access ?: return null
        owner = visit // A nested observation during formatting must not mint a second action.
        val arrival = when (access) {
            is EpisodeAccess.Waiting -> formatDayAndTime(access.untilEpochMs)
            EpisodeAccess.Ready, is EpisodeAccess.Unavailable -> null
        }
        if (owner !== visit || current() !== visit) return null
        return Display(access, arrival).also { visible = it }
    }

    /** Spend the exact display before dispatch. The writer still owns the independent occurrence and gate. */
    fun openNow(row: Display): Boolean {
        val visit = owner ?: return false
        if (row !== visible || row.access !is EpisodeAccess.Waiting) return false
        visible = null
        if (current() !== visit) return false
        sendOpenNow(visit)
        return true
    }
}
