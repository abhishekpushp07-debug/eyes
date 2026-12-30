package studio.ui.hub.account

/** One title-page owner. Retire the visit on selection, local revision or host changes. */
public class RestoreOffer {
    public enum class Review { Matched, Refused, UpdateRequired, Pending, Retired }

    private var visit: Any? = null
    private var dispose: (() -> Unit)? = null

    public fun leave() {
        val retire = dispose
        visit = null
        dispose = null
        retire?.invoke()
    }

    /** Bind both callbacks to the original observation. Check that the local slot is still empty. */
    public fun present(
        episode: Int,
        fraction: Float,
        writtenAtEpochMs: Long,
        current: () -> Boolean,
        retire: () -> Unit = {},
        inspect: suspend (selected: () -> Boolean) -> Review,
    ): Sheet? {
        val prior = visit
        if (episode < 1 || fraction !in 0f..1f || writtenAtEpochMs < 0 || !current() || visit !== prior) {
            retire()
            return null
        }
        leave()
        if (visit != null || !current() || visit != null) {
            retire()
            return null
        }
        val token = Any()
        visit = token
        dispose = retire
        return Sheet(episode, fraction, writtenAtEpochMs, token, current, inspect)
    }

    public inner class Sheet internal constructor(
        public val episode: Int,
        public val fraction: Float,
        public val writtenAtEpochMs: Long,
        private val token: Any,
        private val current: () -> Boolean,
        private val inspect: suspend (selected: () -> Boolean) -> Review,
    ) {
        private var spent = false

        private fun selected(): Boolean = visit === token && current() && visit === token

        /** A delayed dismissal belongs only to the sheet that registered it. */
        public fun dismiss() {
            if (visit === token) leave()
        }

        /** A local request only. The host must recheck ownership before starting a new lineage. */
        public fun startAgain(): Boolean {
            if (spent || visit !== token) return false
            spent = true
            try {
                return selected()
            } finally {
                dismiss()
            }
        }

        /** A match describes the original download only. No install or upload takes place here. */
        public suspend fun review(): Review {
            if (spent || visit !== token) return Review.Retired
            spent = true
            try {
                if (!selected()) return Review.Retired
                val result = inspect(::selected)
                return if (selected()) result else Review.Retired
            } finally {
                dismiss()
            }
        }
    }
}
