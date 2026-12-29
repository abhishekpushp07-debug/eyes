package studio.apps.chat.media

import studio.apps.chat.media.WaitingPhoto.Effect
import studio.apps.chat.media.WaitingPhoto.Input
import studio.apps.chat.media.WaitingPhoto.Preview
import studio.kernel.AssetId

// Bind once to the exact arrival. The shared session owns active time and the media.open wait.
internal class ClipBubble(
    private val session: WaitingPhoto.Session,
    private val owner: WaitingPhoto,
    private val message: WaitingPhoto.Bubble,
    private val poster: AssetId,
    width: Int,
    height: Int,
    private val caption: String?,
    watched: Boolean = false,
) {
    init {
        require(width > 0 && height > 0)
    }

    class Tap internal constructor()
    class Visit internal constructor(val clip: AssetId)
    data class Tile(
        val aspect: Float,
        val length: String,
        val preview: Preview,
        val poster: AssetId?,
        val caption: String?,
        val watched: Boolean,
        val tap: Tap?,
    ) {
        val showPlay: Boolean get() = preview == Preview.OPEN
    }

    private val aspect = width.toFloat() / height
    private var watchedToEnd = watched
    private var key = Tap()
    private var visit: Visit? = null
    private var deleted = false
    private val live get() = !deleted && session.current === owner

    // Reuse this projection in the grid. GLASS takes the micro preview only. Tint takes no image.
    fun tile(glass: Boolean, loaded: AssetId?): Tile? {
        if (!live) return null
        val mode = owner.display(message, glass).preview
        val open = mode == Preview.OPEN
        return Tile(
            aspect, message.sizeLabel, mode, poster.takeIf { open && loaded == poster },
            caption.takeIf { open }, open && watchedToEnd, key.takeIf { visit == null },
        )
    }

    // Give quote and forward only the live, revealed message. The host applies its own permissions.
    fun shared(): WaitingPhoto.Bubble? = message.takeIf { live && it.opened }

    // A synchronous host routes the visit before applying any returned CONTINUE.
    fun tap(shown: Tap, nowMs: Long, route: (Visit) -> Unit): List<Effect> {
        if (!live || shown !== key || visit != null) return emptyList()
        if (!message.opened) return input(Input.TAP, nowMs, route)
        open(route)
        return emptyList()
    }

    fun tick(nowMs: Long, route: (Visit) -> Unit): List<Effect> =
        if (live) input(Input.CLOCK, nowMs, route) else emptyList()

    private fun input(input: Input, nowMs: Long, route: (Visit) -> Unit): List<Effect> {
        val effects = owner.handle(message, input, nowMs)
        if (effects.any { it == Effect.OPEN_MANUAL || it == Effect.OPEN_FALLBACK }) open(route)
        return effects
    }

    private fun open(route: (Visit) -> Unit) {
        key = Tap()
        val next = Visit(AssetId(message.asset))
        visit = next
        route(next)
    }

    fun ended(from: Visit) {
        if (live && visit === from) watchedToEnd = true
    }

    fun closed(from: Visit, nowMs: Long): List<Effect> {
        if (!live || visit !== from) return emptyList()
        val effects = owner.handle(message, Input.VIEWER_CLOSED, nowMs)
        if (owner.viewer !== message) visit = null
        return effects
    }

    // Script deletion follows the wait. Retire message actions only, never the asset or a saved pin.
    fun delete(): Boolean {
        if (!live || visit != null || owner.pending === message || owner.viewer === message) return false
        deleted = true
        return true
    }
}
