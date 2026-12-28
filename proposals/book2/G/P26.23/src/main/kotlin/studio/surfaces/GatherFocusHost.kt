package studio.surfaces

/** Retain one slot per semantic node on the UI thread, across overlapping attachments. */
internal class GatherFocusHost<A : Any> {
    private var active: Attachment? = null

    fun attach(action: A, destination: () -> A?, remember: (A?) -> Boolean): Attachment =
        Attachment(action, destination, remember).also { active = it }

    inner class Attachment internal constructor(
        private val action: A,
        private val destination: () -> A?,
        private val remember: (A?) -> Boolean,
    ) {
        private var latest: Any? = null

        /** Keep the returned completion with this particular platform focus request. */
        fun issue(): ((Boolean) -> Boolean)? {
            if (active !== this) return null
            val ticket = Any()
            latest = ticket
            fun current() = active === this && latest === ticket
            if (destination() !== action || !current()) return null
            var answered = false
            return complete@{ focused ->
                if (answered || !current()) return@complete false
                answered = true
                focused && destination() === action && current() && remember(action)
            }
        }

        /** Genuine user focus, or false when focus leaves the board. A request miss is a completion instead. */
        fun userFocus(onNode: Boolean): Boolean {
            if (active !== this) return false
            latest = null
            return remember(if (onNode) action else null)
        }

        fun dispose() {
            if (active === this) active = null
        }
    }
}
