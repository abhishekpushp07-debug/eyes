package studio.ui.phone.dev

import java.io.IOException

/** A debug-only tap router. Bind once for each mode, scene or live occurrence change. */
public class Inspector<P : Any>(
    private val selected: () -> P?,
    private val describe: (P, String) -> Item?,
    private val lookup: (P, Int) -> Int?,
    private val resolve: (P, String) -> List<String>,
    private val clipboard: (String) -> Unit,
) {
    public sealed interface Details

    public data class Message(public val castEntry: String, public val typingProfile: String) : Details

    public enum class Shape { RECT, CIRCLE, POLYGON }

    public data class Outline(public val id: String, public val shape: Shape, public val coords: List<Float>)

    public data class Picture(
        public val asset: String,
        public val artBlock: String,
        public val outlines: List<Outline>,
    ) : Details

    public data class Option(
        public val id: String,
        public val targets: List<String>,
        public val result: String,
        public val destination: String,
    )

    public data class Question(
        public val skill: String,
        public val form: String,
        public val options: List<Option>,
    ) : Details

    public data class Staged(public val stageBlock: String, public val keys: Map<String, String>) : Details

    /** All fields come from the same immutable projection. Anchors are in order of preference. */
    public class Item(
        public val instruction: Int,
        public val anchors: List<String>,
        public val details: Details,
    )

    public class Panel internal constructor(
        internal val target: String,
        internal val item: Item,
        public val line: Int?,
    ) {
        public val details: Details get() = item.details
    }

    private var bound: Surface? = null

    public fun bind(enabled: Boolean): Surface? {
        bound = null
        val pin = selected() ?: return null
        return Surface(pin, enabled).also { bound = it }
    }

    public inner class Surface internal constructor(private val pin: P, private val enabled: Boolean) {
        private var shown: Panel? = null

        private fun live(): Boolean {
            if (bound !== this) return false
            bound = null
            if (selected() !== pin) return false
            bound = this
            return true
        }

        // Observe even a missing or lost reply before the host can restore its previous reader.
        private inline fun <T> observe(block: () -> T): T {
            val reply = try {
                block()
            } catch (failure: Throwable) {
                bound = null
                try {
                    selected().let { Unit }
                } catch (other: Throwable) {
                    if (failure is IOException && other !is IOException) {
                        other.addSuppressed(failure)
                        throw other
                    }
                    if (other !== failure) failure.addSuppressed(other)
                }
                throw failure
            }
            live()
            return reply
        }

        /** Consume the tap even on missing metadata. Only this function can forward it. */
        public fun tap(target: String, story: () -> Unit): Panel? {
            shown = null
            if (!live()) return null
            if (!enabled) {
                observe(story)
                return null
            }
            if (target.isBlank()) return null
            val item = observe { describe(pin, target) } ?: return null
            if (bound !== this || item.instruction < 0) return null
            val line = observe { lookup(pin, item.instruction) }
            if (bound !== this) return null
            return Panel(target, item, line?.takeIf { it > 0 }).also { shown = it }
        }

        /** Copy only a binder-verified unique hit on this exact displayed occurrence. */
        public fun copy(panel: Panel): Boolean {
            if (!live() || shown !== panel) return false
            for (anchor in panel.item.anchors) {
                if (anchor.isBlank()) continue
                val match = observe { resolve(pin, anchor).singleOrNull() }
                if (bound !== this) return false
                if (match != panel.target) continue
                observe { clipboard(anchor) }
                return true
            }
            return false
        }
    }
}
