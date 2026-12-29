package studio.ui.hub.account

/** One serialized host. Present on entry and on title, completion or identity changes. */
public class CloudConsent {
    private var current: Sheet? = null

    /** The app supplies a local, title-bound action only for an unanswered signed-in profile. */
    public fun present(episodeOneFinished: Boolean, firstAnswer: () -> ((Boolean) -> Boolean)?): Sheet? {
        leave()
        if (!episodeOneFinished) return null
        val record = firstAnswer() ?: return null
        return Sheet(record).also { current = it }
    }

    public fun leave() {
        current = null
    }

    public inner class Sheet internal constructor(private val record: (Boolean) -> Boolean) {
        /** Both buttons use the original action. False means the answer was stale. */
        public fun answer(allowed: Boolean): Boolean {
            if (current !== this) return false
            leave()
            return record(allowed)
        }
    }
}
