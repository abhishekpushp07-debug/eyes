package studio.ui.hub.account

/** One serialized settings host. Supply actions bound to the displayed profile, title and offer. */
public class AccountSection {
    public sealed interface View
    public data object Unavailable : View

    private var current: View? = null
    private var pending: Confirmation? = null

    private var visit = Any()

    public fun leave() {
        visit = Any()
        current = null
        pending = null
    }

    private suspend fun perform(action: suspend () -> Boolean): Boolean {
        leave()
        val waiting = visit
        return action() && visit === waiting
    }

    public fun unavailable(): Unavailable {
        leave()
        return Unavailable
    }

    public fun signedOut(signIn: suspend () -> Boolean): SignedOut {
        leave()
        return SignedOut(signIn).also { current = it }
    }

    public fun signedIn(
        displayName: String,
        keepingProgress: Boolean,
        edit: (Boolean) -> Boolean,
        delete: (suspend () -> Boolean)?,
    ): SignedIn {
        leave()
        return SignedIn(displayName, keepingProgress, edit, delete).also { current = it }
    }

    public inner class SignedOut internal constructor(private val signIn: suspend () -> Boolean) : View {
        public suspend fun press(): Boolean {
            if (current !== this) return false
            return perform(signIn)
        }
    }

    public inner class SignedIn internal constructor(
        public val displayName: String,
        public val keepingProgress: Boolean,
        private val edit: (Boolean) -> Boolean,
        private val delete: (suspend () -> Boolean)?,
    ) : View {
        public val canDelete: Boolean get() = current === this && delete != null

        public fun setEnabled(enabled: Boolean): Boolean {
            if (current !== this) return false
            leave()
            return edit(enabled)
        }

        public fun requestDelete(): Confirmation? {
            if (current !== this || delete == null) return null
            return pending ?: Confirmation(delete).also { pending = it }
        }
    }

    public inner class Confirmation internal constructor(private val delete: suspend () -> Boolean) {
        public suspend fun answer(confirmed: Boolean): Boolean {
            if (pending !== this) return false
            pending = null
            if (!confirmed) return false
            return perform(delete)
        }
    }
}
