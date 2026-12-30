package studio.ui.hub.account

/** One serialized host. Read a fresh binding per client mount, or null when unavailable. */
public class AccountSection(
    public val consent: CloudConsent = CloudConsent(),
    public val restore: RestoreOffer = RestoreOffer(),
    public val choice: TwoSaves = TwoSaves(),
    private val client: () -> Any?,
) {
    public sealed interface View
    public data object Unavailable : View

    private var current: View? = null
    private var pending: Confirmation? = null
    private var binding: Any? = null
    private var visit = Any()

    private fun retire(): Any {
        val token = Any()
        visit = token
        current = null
        pending = null
        binding = null
        consent.leave()
        choice.leave()
        // Dispose last. A restore callback can synchronously open a replacement visit.
        restore.leave()
        return token
    }

    public fun leave() {
        retire()
    }

    public fun isCurrent(view: View): Boolean = current === view && client() === binding

    private fun live(token: Any, original: Any?): Boolean = visit === token && client() === original

    private fun <T : View> present(view: T): T {
        val original = client()
        val token = retire()
        if (live(token, original) && (original != null || view === Unavailable)) {
            current = view
            binding = original
        }
        return view
    }

    private inline fun perform(action: () -> Boolean): Boolean {
        val original = binding ?: return false
        if (client() !== original) return false
        val waiting = retire()
        return live(waiting, original) && action() && live(waiting, original)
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
            return perform { signIn() }
        }
    }

    public inner class SignedIn internal constructor(
        public val displayName: String,
        public val keepingProgress: Boolean,
        private val edit: (Boolean) -> Boolean,
        private val delete: (suspend () -> Boolean)?,
    ) : View {
        public val canDelete: Boolean get() = isCurrent(this) && delete != null

        public fun setEnabled(enabled: Boolean): Boolean {
            if (current !== this) return false
            return perform { edit(enabled) }
        }

        public fun requestDelete(): Confirmation? {
            if (!isCurrent(this) || delete == null) return null
            return pending ?: Confirmation(delete).also { pending = it }
        }
    }

    public inner class Confirmation internal constructor(private val delete: suspend () -> Boolean) {
        public suspend fun answer(confirmed: Boolean): Boolean {
            if (pending !== this) return false
            pending = null
            if (!confirmed) return false
            return perform { delete() }
        }
    }
}
