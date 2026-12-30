package studio.ui.phone.envelope

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import studio.engine.query.CaseFile

/** Which envelope is being closed on his screen. Each one is shown once, also when the app was gone in the middle of it. */
@Stable
internal class PutAway(
    private var last: String? = null,
) {
    var shown by mutableStateOf<CaseFile.Envelope?>(null)
        private set

    /** [closed] is what the story has just put away, or nothing. */
    fun see(closed: CaseFile.Envelope?) {
        if (closed?.said == null || closed.id == last) return
        last = closed.id
        shown = closed
    }

    fun done() {
        shown = null
    }

    companion object {
        val saver: Saver<PutAway, String> = Saver({ it.last.orEmpty() }, { PutAway(it.ifEmpty { null }) })
    }
}
