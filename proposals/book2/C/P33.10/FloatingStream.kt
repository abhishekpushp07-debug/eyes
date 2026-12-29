package studio.ui.phone.shell

import studio.engine.director.RealtimeRun
import studio.ui.phone.shell.FloatDock.*

/** Serial JVM model. The shell supplies the measured minimum target in pixels
 * and an existing accessible actions surface outside the floating layer.
 */
internal class FloatingStream(
    bounds: IntSize, window: IntSize, tab: IntSize, minimumPx: Int,
    private val selected: ((RealtimeRun.Host) -> Boolean)? = null
) {
    /** A fixed run suffices only when its owner never transfers to a replacement run. */
    constructor(bounds: IntSize, window: IntSize, tab: IntSize, minimumPx: Int, run: RealtimeRun) :
        this(bounds, window, tab, minimumPx, { run.current(it) })

    /** Retain one token per opening, across page changes and controller replacement. */
    class Opening
    class Host internal constructor(internal val opening: Opening?, internal val director: RealtimeRun.Host?)
    enum class Scene { Phone, InHand, Away }
    data class Miniature(val stageKey: String, val liveMark: String, val newest: String?) {
        val maxLines = 2
    }
    class Live(
        val opening: Opening, stageKey: String, liveMark: String,
        revealed: List<String>, sceneShowsItem: Boolean = false
    ) {
        val content = Miniature(stageKey, liveMark, if (sceneShowsItem) null else revealed.lastOrNull())
    }

    data class Shell(
        val live: Live?, val scene: Scene = Scene.Phone, val pageOpen: Boolean = false,
        val locked: Boolean = false, val enabled: Boolean = true,
        val occupied: List<IntRect> = emptyList()
    )

    init { require(minimumPx > 0) }

    private fun IntSize.reserve(minimum: Int) = IntSize(maxOf(width, minimum), maxOf(height, minimum))
    private val dock = FloatDock(bounds, window.reserve(minimumPx))
    private val handle = FloatDock(bounds, tab.reserve(minimumPx))

    enum class Surface { Window, Tab, ShellAction }
    enum class Action { OpenPage, RestoreWindow }

    /** Identity fences callbacks. Only Window paints the miniature. All three
     * surfaces expose the current live mark and newest beat to semantics.
     */
    class Target(val surface: Surface, content: Miniature, origin: Offset?) {
        val action = if (surface == Surface.Tab) Action.RestoreWindow else Action.OpenPage
        var content = content
            internal set
        var translation = origin
            internal set
    }

    private data class Scope(val occurrence: Opening, val scene: Scene, val regions: Set<IntRect>) {
        val occupied = regions.toList()
    }
    private var scope: Scope? = null
    private var tuckedBy: Opening? = null
    var target: Target? = null
        get() = if (owner?.active() == true) field else null
        private set

    private fun Host.active(): Boolean =
        if (director == null) selected == null else selected?.invoke(director) == true

    private val direct = Host(null, null)
    private var owner: Host? = direct

    /** A replacement keeps settled positions and the tuck but cancels any drag in progress. */
    fun attach(opening: Opening, director: RealtimeRun.Host? = null): Host? {
        val host = Host(opening, director)
        if (!host.active()) return null
        scope = null
        target = null
        if (tuckedBy !== opening) tuckedBy = null
        owner = host
        return host
    }

    fun pause(sender: Host): Boolean {
        if (sender !== owner || !sender.active()) return false
        owner = null
        scope = null
        target = null
        return true
    }

    /** Direct binding is only for a single host. After attach, require its exact token. */
    fun bind(shell: Shell, sender: Host = direct): Boolean {
        if (sender !== owner || !sender.active()) return false
        val live = shell.live
        if (sender !== direct && live != null && live.opening !== sender.opening) return false
        if (live?.opening != tuckedBy) tuckedBy = null
        if (live == null || shell.locked || shell.pageOpen || !shell.enabled || shell.scene == Scene.Away) {
            scope = null
            target = null
            if (live == null && sender !== direct) owner = null
            return true
        }
        val next = Scope(live.opening, shell.scene, shell.occupied.toSet())
        val content = live.content
        if (scope == next) {
            // Never re-settle an in-flight pointer on a content refresh.
            checkNotNull(target).content = content
            return true
        }
        scope = next
        place(next, content)
        return true
    }

    private fun place(current: Scope, content: Miniature, swipe: Offset? = null) {
        val full = dock.avoid(current.occupied)
        val tucked = tuckedBy == current.occurrence
        val small = when {
            !tucked || full == null -> null
            swipe != null -> handle.settle(swipe, current.occupied)
            else -> handle.avoid(current.occupied)
        }
        // A tab that fits but has no room to restore is a dead end.
        target = when {
            small != null -> Target(Surface.Tab, content, small.origin)
            !tucked && full != null -> Target(Surface.Window, content, full.origin)
            else -> Target(Surface.ShellAction, content, null)
        }
    }

    fun drag(sender: Target, at: Offset) {
        if (sender === target && sender.surface == Surface.Window) sender.translation = at
    }

    fun release(sender: Target) {
        if (sender !== target || sender.surface != Surface.Window) return
        val current = checkNotNull(scope)
        // The current window proves that this immutable occupancy snapshot has room.
        sender.translation = checkNotNull(dock.settle(checkNotNull(sender.translation), current.occupied)).origin
    }

    fun swipeOff(sender: Target) {
        if (sender !== target || sender.surface != Surface.Window) return
        val current = checkNotNull(scope)
        tuckedBy = current.occurrence
        place(current, sender.content, sender.translation)
    }

    /** Return the occurrence to open. Navigation and subsequent page state belong to the host. */
    fun activate(sender: Target): Opening? {
        if (sender !== target) return null
        val current = checkNotNull(scope)
        if (sender.action == Action.OpenPage) return current.occurrence
        tuckedBy = null
        place(current, sender.content)
        return null
    }
}
