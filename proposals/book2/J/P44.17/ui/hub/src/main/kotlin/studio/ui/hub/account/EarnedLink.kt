package studio.ui.hub.account

/** Read the exact live client binding on the serialized UI writer. Null means unavailable. */
public class EarnedLink(private val client: () -> Any?) {
    public enum class Surface { TitlePage, Hub, Phone, Ending, Notification, Other }

    public fun interface PlatformList {
        public fun open()
    }

    private var active: Action? = null

    public fun leave() {
        active = null
    }

    /** Bind current to the original signed-in visit and its verified revision. */
    public fun present(
        surface: Surface,
        signedIn: Boolean,
        current: () -> Boolean,
        prepare: (ready: (PlatformList?) -> Unit) -> Unit,
    ): Action? {
        leave()
        if (surface != Surface.TitlePage || !signedIn) return null
        val original = client() ?: return null
        val eligible = { current() && client() === original }
        if (!eligible()) return null
        return Action(eligible, prepare).also { active = it }
    }

    public inner class Action internal constructor(
        private val current: () -> Boolean,
        private val prepare: ((PlatformList?) -> Unit) -> Unit,
    ) {
        private var pressed = false

        public fun press() {
            if (active !== this || pressed) return
            pressed = true
            if (!current()) return
            prepare { list ->
                if (active === this) {
                    leave()
                    if (list != null && current()) list.open()
                }
            }
        }
    }
}
