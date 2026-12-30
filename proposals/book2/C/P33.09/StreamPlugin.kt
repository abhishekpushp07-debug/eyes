package studio.apps.stream

import java.util.Collections
import java.util.Objects
import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage
import studio.script.model.STREAM_APP_KIND
import studio.script.model.ir.StreamEffect

/** Retained by the shell for one opening. Never reconstruct it from a stream id on a notice tap. */
internal class Opening<A : Any>(val app: A, val id: String, val position: () -> Any? = { Unit })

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
    val effect: StreamEffect?,
    private val issued: Any? = opening.position()
) {
    fun selected() = issued != null && issued === opening.position()

    // Copies retain their original authority. Equality still compares only the visible projection.
    override fun equals(other: Any?) = this === other || other is OnAir<*> &&
        opening === other.opening && app == other.app && id == other.id && title == other.title &&
        account == other.account && viewers == other.viewers && caption == other.caption &&
        reactions == other.reactions && effect == other.effect
    override fun hashCode() = Objects.hash(opening, app, id, title, account, viewers, caption, reactions, effect)
}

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
            (current.viewers != null && current.viewers < 0) || !current.selected()
        ) return idle
        // A deferred caption read can finish the episode or retire the writer before delivery.
        val caption = Collections.unmodifiableList(current.caption.toList())
        if (!current.selected()) return idle
        return StreamPage.Live(
            account, current.title, liveMark, current.viewers, stage, current.effect,
            caption, current.reactions,
            current.reactions != null && !reduceMotion
        )
    }
}
