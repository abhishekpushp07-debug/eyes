package studio.ui.hub.account

/** One serialized host. Rebind on each visit, selection, client or profile change. */
public class EarnedLink {
    public enum class Surface { TitlePage, Hub, Phone, Ending, Notification, Other }

    public fun interface PlatformList {
        public fun open()
    }

    private var active: Action? = null

    public fun leave() {
        active = null
    }

    /** The current check is bound to the original signed-in visit, including the exact client. */
    public fun present(
        surface: Surface,
        signedIn: Boolean,
        current: () -> Boolean,
        prepare: (ready: (PlatformList?) -> Unit) -> Unit,
    ): Action? {
        leave()
        if (surface != Surface.TitlePage || !signedIn || !current()) return null
        return Action(current, prepare).also { active = it }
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
