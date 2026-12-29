package studio.apps.recorder

import studio.apps.recorder.list.RecordingsList
import studio.apps.recorder.list.RecordingsList.Recording
import studio.engine.session.RecorderState
import studio.kernel.ThreadId

/** Presentation and navigation only. Install for one declared recorder on a serial host. */
internal class RecorderPlugin private constructor(
    val title: Title,
    private val current: () -> Visit?,
    private val navigate: (Visit, ThreadId) -> Unit,
) {
    class Title(val name: String, val iconKey: String, val emptyLine: String)

    /** The writer supplies a fresh identity for each authorized take, history or navigation change. */
    class Visit(
        val title: Title,
        val state: RecorderState,
        finished: List<Recording>,
        val liveDate: String? = null,
    ) {
        val history = buildList { addAll(finished) }
    }

    companion object {
        const val KIND = "recorder"

        fun forTitle(declaration: Title?, current: () -> Visit?, navigate: (Visit, ThreadId) -> Unit): RecorderPlugin? {
            if (declaration == null || declaration.name.isBlank() || declaration.iconKey.isBlank()) return null
            if (declaration.emptyLine.isBlank() || declaration.emptyLine.lines().size != 1) return null
            return RecorderPlugin(declaration, current, navigate)
        }
    }

    private var owner: Visit? = null
    private var visible: RecordingsList? = null

    fun home(): RecordingsList? {
        val visit = current()
        if (visit === owner) return visible
        owner = visit
        visible = null
        if (visit == null || visit.title !== title) return null
        val live = visit.state as? RecorderState.Live
        val ids = mutableSetOf<ThreadId>()
        if (live != null) {
            if (visit.liveDate.isNullOrBlank() || live.place.isBlank() || live.elapsedMs < 0) return null
            ids.add(live.thread)
        }
        if (visit.history.any { !ids.add(it.thread) }) return null
        return RecordingsList(title.emptyLine, visit.history, live, visit.liveDate).also { visible = it }
    }

    fun open(list: RecordingsList, index: Int): Boolean {
        val visit = owner ?: return false
        val row = list.rows.getOrNull(index) ?: return false
        if (list !== visible || current() !== visit) return false
        visible = null // A failed handoff also consumes this gesture.
        navigate(visit, row.thread)
        return true
    }
}
