package studio.apps.stream

import java.util.Collections
import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage
import studio.script.model.STREAM_APP_KIND
import studio.script.model.ir.StreamEffect

/** Retained by the shell for one opening. Never reconstruct it from a stream id on a notice tap. */
internal class Opening<A : Any>(val app: A, val id: String)

/** Accept only the selector's already-visible caption. A is the host's AppId. */
internal data class OnAir<A : Any>(
    val opening: Opening<A>,
    val app: A,
    val id: String,
    val title: String,
    val account: String,
    val viewers: Long?,
    val caption: List<String>,
    val reactions: String?,
    val effect: StreamEffect?
)

/** Pure part of the plugin. The host supplies one title's label, icon, account and localized words. */
internal class StreamPlugin<A : Any>(
    private val app: A,
    val label: String,
    val iconKey: String,
    private val account: String,
    private val liveMark: String,
    idleLine: String,
    private val stage: Stage
) {
    val kind = STREAM_APP_KIND
    private val idle = StreamPage.Idle(account, idleLine)

    /** Null declines a foreign route. A stale same-app notice must never expose a successor. */
    fun page(
        routeApp: A,
        current: OnAir<A>?,
        fromNotice: Opening<A>? = null,
        reduceMotion: Boolean = false
    ): StreamPage? {
        if (routeApp != app || (fromNotice != null && fromNotice.app != app)) return null
        if (current == null || current.app != app || current.account != account ||
            current.opening.app != app || current.opening.id != current.id ||
            (fromNotice != null && fromNotice !== current.opening) ||
            (current.viewers != null && current.viewers < 0)
        ) return idle
        return StreamPage.Live(
            account, current.title, liveMark, current.viewers, stage, current.effect,
            Collections.unmodifiableList(current.caption.toList()), current.reactions,
            current.reactions != null && !reduceMotion
        )
    }
}
