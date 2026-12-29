package studio.ui.hub.account

/** One serialized host. Present on entry and on title, completion or identity changes. */
public class CloudConsent {
    private var current: Any? = null

    /** The app supplies a local, title-bound action only for an unanswered signed-in profile. */
    public fun present(episodeOneFinished: Boolean, firstAnswer: () -> ((Boolean) -> Boolean)?): Sheet? {
        leave()
        if (!episodeOneFinished) return null
        val visit = Any()
        current = visit
        val record = firstAnswer() ?: return null
        return if (current === visit) Sheet(visit, record) else null
    }

    public fun leave() {
        current = null
    }

    public inner class Sheet internal constructor(
        private val visit: Any,
        private val record: (Boolean) -> Boolean,
    ) {
        /** Both buttons use the original action. False means the answer was stale. */
        public fun answer(allowed: Boolean): Boolean {
            if (current !== visit) return false
            leave()
            return record(allowed)
        }
    }
}
