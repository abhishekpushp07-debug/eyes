package studio.ui.settings.panel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import studio.panel.LostWhy
import studio.panel.PanelLine

/** A tap that can still be taken back. [at] is the line the player stood at in that moment, wherever the story is now. */
public class LostReport internal constructor(
    public val at: PanelLine,
) {
    public var why: LostWhy? by mutableStateOf(null)
        internal set
}

/**
 * "This lost me": one tap is the whole report. It is on the disk in the moment of the tap, and it is written down once,
 * when nothing can change it any more. The host calls [settle] when the app leaves the screen.
 */
@Stable
public class LostMeState(
    /** The line on the screen now, or null while there is none, for example between two episodes. */
    private val line: () -> PanelLine?,
    /** What he has said by now, or null when he took it back. Nobody promises that the app lives for six more seconds. */
    private val keep: (PanelLine?, LostWhy?) -> Unit,
    private val write: (PanelLine, LostWhy?) -> Unit,
) {
    public var report: LostReport? by mutableStateOf(null)
        private set

    /** The first tap is the report, the next one takes it back. */
    public fun tap() {
        report = if (report == null) line()?.let(::LostReport) else null
        told()
    }

    public fun undo() {
        report = null
        told()
    }

    public fun because(why: LostWhy) {
        val open = report ?: return
        open.why = why
        told()
    }

    private fun told() = keep(report?.at, report?.why)

    /** The time in which he can add a reason or take it back. */
    internal suspend fun settleAfter(ms: Long) {
        delay(ms)
        settle()
    }

    public fun settle() {
        val last = report ?: return
        report = null
        write(last.at, last.why)
    }
}
