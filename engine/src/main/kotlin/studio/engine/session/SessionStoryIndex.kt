package studio.engine.session

import studio.engine.vm.Step
import studio.engine.vm.StoryRows

/** The one fold from rows to operations. Each frame takes [rows] along, so a reader needs no session. */
internal class SessionStoryIndex : SessionIndex {
    var rows: StoryRows = StoryRows.EMPTY
        private set

    override fun begin(
        playback: Long,
        step: Step,
        boot: Restored?,
    ) {
        rows = boot?.story ?: StoryRows.Builder().record(step).build()
    }

    override fun append(step: Step) {
        rows = StoryRows.Builder(rows).record(step).build()
    }

    override fun clear() {
        rows = StoryRows.EMPTY
    }
}
