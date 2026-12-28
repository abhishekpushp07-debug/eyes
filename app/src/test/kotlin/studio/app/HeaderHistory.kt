package studio.app

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.SemanticsNode

// Compare consecutive observations of this registry in this root. Siblings share a sample, never a source.
internal class HeaderHistory {
    internal class Sample(
        val press: Any?,
        val token: Any?,
        val interval: Any,
    ) {
        fun changes(prior: Sample?): String {
            if (prior == null) return "$ABSENT $ABSENT $ABSENT"
            return "${bit(prior.press !== press)} ${bit(prior.token !== token)} ${bit(prior.interval !== interval)}"
        }
    }

    private var last = ABSENT
    private var previous = emptyMap<Pair<Any, Any>, Sample>()
    private var current = mutableMapOf<Pair<Any, Any>, Sample>()

    fun sample(
        routes: Any,
        source: SemanticsNode,
        observation: Int,
        raw: Collection<SemanticsNode>,
    ): String? {
        if (observation != last) {
            previous = if (observation == last + STEP) current else emptyMap()
            current = mutableMapOf()
            last = observation
        }
        val key = checkNotNull(source.root) to routes
        val now =
            current.getOrPut(key) {
                val press = routes.member("attached")
                Sample(press, press?.read("getToken"), checkNotNull(routes.read("getInterval")))
            }
        if (routes.read("token") != null) return null
        val changes = now.changes(previous[key])
        val coordinates = now.press?.member("coordinates") as LayoutCoordinates?
        val owner = coordinates?.let { frame -> raw.singleOrNull { it.ownsPress(frame) } }
        val placed = owner?.layoutInfo?.isPlaced
        val full = if (owner != null && placed == true) bit(owner.shortSide() == null) else ABSENT
        val token = if (now.press == null) ABSENT else bit(now.token != null)
        val measured = now.press != null && routes.read("getHeader") === now.press
        return "${bit(source.layoutInfo.isPlaced)} ${bit(now.press != null)} ${placed?.let(::bit) ?: ABSENT} " +
            "$full $token ${bit(measured)} $changes"
    }

    private fun Any.member(name: String) = javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)
}

private fun bit(value: Boolean) = if (value) STEP else ZERO

private const val STEP = 1
private const val ZERO = 0
private const val ABSENT = -1

// Equal bounds and labels cannot distinguish two overlapping messages. Stay inside this layout's modifiers.
internal fun SemanticsNode.ownsPress(exposed: LayoutCoordinates): Boolean {
    val coordinates = layoutInfo.coordinates
    return generateSequence(coordinates) { it.parentCoordinates }
        .takeWhile { it !== coordinates.parentLayoutCoordinates }
        .any { it === exposed }
}
