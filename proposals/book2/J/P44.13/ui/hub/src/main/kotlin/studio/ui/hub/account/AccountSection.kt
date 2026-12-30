package studio.ui.hub.account

/** One serialized settings host. Supply actions bound to the displayed profile, title and offer. */
public class AccountSection(
    public val consent: CloudConsent = CloudConsent(),
    public val restore: RestoreOffer = RestoreOffer(),
    public val choice: TwoSaves = TwoSaves(),
) {
    public sealed interface View
    public data object Unavailable : View

    private var current: View? = null
    private var pending: Confirmation? = null

    private var visit = Any()

    private fun retire(): Any {
        val token = Any()
        visit = token
        current = null
        pending = null
        consent.leave()
        choice.leave()
        // Dispose last. A restore callback can synchronously open a replacement visit.
        restore.leave()
        return token
    }

    public fun leave() {
        retire()
    }

    public fun isCurrent(view: View): Boolean = current === view

    private fun <T : View> present(view: T): T {
        val token = retire()
        if (visit === token) current = view
        return view
    }

    private suspend fun perform(action: suspend () -> Boolean): Boolean {
        val waiting = retire()
        return visit === waiting && action() && visit === waiting
    }

    public fun unavailable(): Unavailable = present(Unavailable)

    public fun signedOut(signIn: suspend () -> Boolean): SignedOut = present(SignedOut(signIn))

    public fun signedIn(
        displayName: String,
        keepingProgress: Boolean,
        edit: (Boolean) -> Boolean,
        delete: (suspend () -> Boolean)?,
    ): SignedIn = present(SignedIn(displayName, keepingProgress, edit, delete))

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
            val waiting = retire()
            return visit === waiting && edit(enabled) && visit === waiting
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
