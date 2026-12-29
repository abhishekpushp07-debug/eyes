package studio.apps.recorder.play

import studio.apps.recorder.play.RecordingView.Selection
import studio.engine.search.RecordingDestination

/** One serial writer retains this owner and the question claim outside both screen copies. */
internal class SearchPlayback(
    private val occurrence: String,
    private val hit: RecordingDestination,
    private val resolve: (String) -> RecordingDestination?,
    openQuestion: () -> RecordingView.Question?,
    submit: (RecordingView.Request) -> Unit,
) {
    private val question = openQuestion()
    private var active: RecordingView? = null
    private var saved = false
    private val screens = Selection(
        occurrence,
        hit.rows.map { row ->
            RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(hit.thread, it) })
        },
        hit.writtenLengthMs,
        {
            val pending = openQuestion()
            if (current() && pending === question) question else null
        },
        { if (current()) submit(it) },
    )

    // Each finished take owns one immutable row list. A requery can return a fresh destination.
    private fun current(): Boolean {
        val selected = resolve(occurrence)
        if (selected != null && selected.rows === hit.rows && selected.selectedRow == hit.selectedRow) return true
        withdraw()
        return false
    }

    fun replace(copy: Selection.Saved? = null): RecordingView? {
        if (!current() || (!saved && copy != null)) return null
        val view = screens.replace(copy) ?: return null
        if (!saved) view.tap(hit.selectedRow)
        active = view
        return view
    }

    /** The search shortcut follows the selected caption, never the last tick at a tied offset. */
    fun resultMenu(view: RecordingView): RecordingView.Menu? {
        if (view !== active || !current()) return null
        val row = view.rows[hit.selectedRow]
        if (view.selected !== row || view.scrubber.positionMs != row.offsetMs) return null
        return view.longPress(hit.selectedRow)
    }

    fun save(view: RecordingView): Selection.Saved? {
        if (!current()) return null
        val copy = screens.save(view) ?: return null
        active = null
        saved = true
        return copy
    }

    fun withdraw() {
        active = null
        screens.withdraw()
    }
}
