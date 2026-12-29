package studio.apps.evidence.`object`

/** One serialized session per question. The host supplies localized labels and already-authorized text entries. */
internal class ObjectA11yII(
    first: Item,
    second: Item? = null,
    private val pair: PairLabels? = null,
    light: LightLabels? = null,
    private val send: (Request) -> Unit,
    private val announce: (String) -> Unit,
) {
    data class Named(val id: String, val label: String)
    data class Item(
        val asset: String,
        val title: String,
        val parts: List<Named>,
        val states: List<Named> = emptyList(),
    )
    data class PairLabels(val upper: String, val lower: String, val link: String)
    data class StillKey(val asset: String, val state: String?, val still: String)
    data class LightLabels(val left: String, val right: String, val above: String, val low: String)
    data class Shown(
        val state: String? = null,
        val entries: Map<String, String> = emptyMap(), // hotspot to bound words for the displayed state
        val kept: List<Named> = emptyList(),
    )
    enum class Direction { Left, Right, Above, Low }

    sealed interface Request {
        data class Select(val asset: String, val state: String) : Request
        data class Pick(val asset: String, val hotspot: String) : Request
        data class SetLight(val direction: Direction) : Request {
            /** The host owns the step type and the rig's increments and limits. */
            fun <T> step(counterclockwise: T, clockwise: T, raise: T, lower: T): T = when (direction) {
                Direction.Left -> counterclockwise
                Direction.Right -> clockwise
                Direction.Above -> raise
                Direction.Low -> lower
            }
        }
        data class Link(val enabled: Boolean) : Request
        data class Restore(val asset: String, val view: String) : Request
        data class Rename(val asset: String, val view: String, val name: String) : Request
    }

    class Action(val label: String, val activate: () -> Boolean)
    class Choice(val action: Action, val selected: Boolean)
    class Part(val action: Action, val readEntry: (() -> Boolean)?)
    class View(val action: Action, val rename: (String) -> Boolean)
    class Group(
        val position: String?,
        val title: String,
        val states: List<Choice>,
        val parts: List<Part>,
        val kept: List<View>,
    )
    class Screen(
        val objects: List<Group>,
        val lights: List<Action>,
        val linkSwitch: Choice?,
        private val navigate: (Int) -> Part?,
    ) {
        fun nextPart() = navigate(1)
        fun previousPart() = navigate(-1)
        fun focusedPart() = navigate(0)
    }

    private val items = listOfNotNull(first, second).map {
        it.copy(parts = it.parts.toList(), states = it.states.toList())
    }
    private val directions = light?.run {
        listOf(
            left.trim() to Request.SetLight(Direction.Left),
            right.trim() to Request.SetLight(Direction.Right),
            above.trim() to Request.SetLight(Direction.Above),
            low.trim() to Request.SetLight(Direction.Low),
        )
    }.orEmpty()
    private val validLights = directions.map { it.first }.distinctLabels()
    private var token: Any? = null
    // The ordered part catalogs are immutable for this question. Both sides can use the same hotspot IDs.
    private var focus = -1
    private val previous = arrayOfNulls<String>(items.size)
    private var bound: StateSwitch? = null
    private var pendingLight: Pair<Float, Float>? = null

    private fun List<String>.distinctLabels() = none { it.isBlank() } && distinct().size == size

    private fun List<Named>.valid() = map { it.id }.distinctLabels() && map { it.label }.distinctLabels()

    private fun Item.accepts(now: Shown) =
        title.isNotBlank() && states.valid() && parts.valid() &&
            (if (states.isEmpty()) now.state == null else states.any { it.id == now.state }) &&
            now.entries.all { (key, value) -> value.isNotBlank() && parts.any { it.id == key } } &&
            now.kept.size <= 6 && now.kept.valid()

    /** Bind a single object's displayed layer. A pending wipe grants no access to the incoming words. */
    fun showState(
        viewer: StateSwitch,
        entriesByState: Map<String, Map<String, String>> = emptyMap(),
        kept: List<Named> = emptyList(),
    ): Screen? {
        val frame = viewer.frame()
        val state = frame?.shown?.pose?.state
        val item = items.singleOrNull()
        if (state == null || item == null || frame.asset != item.asset ||
            viewer.choices.map { Named(it.id, it.label) } != item.states
        ) {
            close()
            return null
        }
        return bind(Shown(state, entriesByState[state].orEmpty(), kept), null, null, viewer, frame.shown.still)
    }

    /** Ignore old callbacks before checking for a closed viewer, so they cannot retire its replacement. */
    private fun boundFrame(viewer: StateSwitch, elapsedMs: Long = 0): StateSwitch.Frame? {
        if (viewer !== bound) return null
        val frame = viewer.frame(elapsedMs)
        if (frame == null) close()
        return frame
    }

    /** The handle sends absolute angles, so a later step supersedes any undrawn change. */
    fun queueLight(viewer: StateSwitch, azimuth: Float, elevation: Float): Boolean {
        if (boundFrame(viewer) == null || directions.isEmpty() ||
            !azimuth.isFinite() || elevation !in 5f..80f
        ) return false
        pendingLight = azimuth to elevation
        return true
    }

    /** Before drawing, merge the latest key into the first settled layer's own pose. */
    fun prepareFrame(viewer: StateSwitch, elapsedMs: Long = 0): StateSwitch.Frame? {
        val frame = boundFrame(viewer, elapsedMs) ?: return null
        val (azimuth, elevation) = pendingLight ?: return frame
        if (frame.incoming != null) return frame
        val pose = frame.shown.pose.copy(lightAzimuth = azimuth, lightElevation = elevation)
        if (!viewer.updatePose(pose)) return frame
        pendingLight = null
        return viewer.frame()
    }

    /** Rebind only after a state, still or link change actually reaches the screen. Retire stale callbacks first. */
    fun show(first: Shown, second: Shown? = null, linked: Boolean? = null): Screen? =
        bind(first, second, linked, null)

    /** Use the two confirmed P37.14 still frames. Never refresh the pair or open a viewer while exploring. */
    fun showPairStills(
        frames: List<ObjectPair.Frame>,
        linked: Boolean,
        authorized: Map<StillKey, Shown>,
    ): Screen? {
        fun row(index: Int): Shown? {
            val frame = frames.getOrNull(index) ?: return null
            val still = frame.still ?: return null
            if (frame.live || still.isBlank() || frame.asset != items.getOrNull(index)?.asset ||
                !frame.spanPx.isFinite() || frame.spanPx <= 0
            ) return null
            val key = StillKey(frame.asset, frame.pose.state, still)
            return authorized[key]?.takeIf { it.state == key.state }
        }
        val upper = row(0)
        val lower = row(1)
        if (frames.size != 2 || upper == null || lower == null) {
            close()
            return null
        }
        return show(upper, lower, linked)
    }

    private fun bind(
        first: Shown,
        second: Shown?,
        linked: Boolean?,
        viewer: StateSwitch?,
        still: String? = null,
    ): Screen? {
        token = null
        if (bound !== viewer) pendingLight = null
        bound = viewer
        val rows = listOfNotNull(first, second)
        if (items.size != rows.size || (items.size == 2) != (pair != null) || (pair != null) != (linked != null) ||
            !items.map { it.asset }.distinctLabels() || !validLights ||
            items.indices.any { !items[it].accepts(rows[it]) } ||
            (pair != null && (!listOf(pair.upper, pair.lower).distinctLabels() || pair.link.isBlank()))
        ) {
            close() // Returning from detail is a fresh display, even if the state label matches.
            return null
        }

        val current = Any()
        token = current
        fun isCurrent(): Boolean {
            if (current !== token) return false
            if (viewer == null) return true
            val shown = boundFrame(viewer)?.shown ?: return false
            if (shown.pose.state == first.state && shown.still == still) return true
            token = null // Retire stale actions, preserving focus and queued light for the next display.
            return false
        }
        fun runIfCurrent(block: () -> Unit): Boolean {
            if (!isCurrent()) return false
            block()
            return true
        }
        fun action(label: String, request: Request) = Action(label) { runIfCurrent { send(request) } }

        val groups = items.mapIndexed { index, item ->
            val position = if (index == 0) pair?.upper else pair?.lower
            val now = rows[index]
            val states = item.states.map {
                Choice(action(it.label, Request.Select(item.asset, it.id)), it.id == now.state)
            }
            val parts = item.parts.map {
                val read = now.entries[it.id]?.let { words -> { runIfCurrent { announce(words) } } }
                Part(action(it.label, Request.Pick(item.asset, it.id)), read)
            }
            val kept = now.kept.toList()
            val views = kept.map { view ->
                View(action(view.label, Request.Restore(item.asset, view.id))) { name ->
                    name.isNotBlank() && kept.none { it.id != view.id && it.label == name } &&
                        runIfCurrent { send(Request.Rename(item.asset, view.id, name)) }
                }
            }
            Group(position, item.title, states, parts, views)
        }
        return publish(groups, linked, ::action, ::isCurrent)
    }

    private fun publish(
        groups: List<Group>,
        linked: Boolean?,
        action: (String, Request) -> Action,
        isCurrent: () -> Boolean,
    ): Screen? {
        val lights = directions.map { (label, request) -> action(label, request) }
        val link = pair?.let { Choice(action(it.link, Request.Link(linked != true)), linked == true) }
        groups.forEachIndexed { index, group ->
            val label = group.states.firstOrNull { it.selected }?.action?.label
            if (label != null && previous[index] != label) {
                previous[index] = label
                announce(label)
                if (!isCurrent()) return null
            }
        }
        val order = groups.flatMap { group -> group.parts.map { group to it } }
        return Screen(groups, lights, link) navigate@{ delta ->
            if (!isCurrent()) return@navigate null
            val index = focus + delta
            val (group, part) = order.getOrNull(index) ?: return@navigate null
            if (delta != 0) {
                focus = index
                for (label in listOfNotNull(group.position, group.title, part.action.label)) {
                    announce(label)
                    if (!isCurrent() || focus != index) return@navigate null
                }
            }
            part
        }
    }

    fun close() {
        token = null
        focus = -1
        bound = null
        pendingLight = null
        previous.fill(null)
    }
}
