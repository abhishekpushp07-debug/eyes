package studio.ui.hub.account

/** One title-page owner. Retire the visit on selection, local revision or host changes. */
public class RestoreOffer {
    public enum class Review { Matched, Refused, UpdateRequired, Pending, Retired }

    private var visit = Any()
    private var dispose: (() -> Unit)? = null

    public fun leave() {
        // Leaving an empty host also invalidates a claim still waiting to attach.
        replace(Any())
    }

    private fun replace(token: Any): Boolean {
        val retire = dispose
        visit = token
        dispose = null
        retire?.invoke()
        // Retirement may synchronously open another sheet or leave even an empty host.
        return visit === token
    }

    /** Bind claim, current, retire and inspect to one original observation and empty local slot. */
    public fun present(
        episode: Int,
        fraction: Float,
        writtenAtEpochMs: Long,
        current: () -> Boolean,
        retire: () -> Unit = {},
        claim: () -> Boolean = { true },
        inspect: suspend (selected: () -> Boolean) -> Review,
    ): Sheet? {
        val prior = visit
        // A rejected duplicate owns no disposal, even on a different title-page host.
        if (!claim()) return null
        var attached = false
        try {
            if (visit !== prior || episode < 1 || fraction !in 0f..1f || writtenAtEpochMs < 0) return null
            if (!current() || visit !== prior) return null
            val token = Any()
            if (!replace(token) || !current() || visit !== token) return null
            dispose = retire
            attached = true
            return Sheet(episode, fraction, writtenAtEpochMs, token, current, inspect)
        } finally {
            if (!attached) retire()
        }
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

        private fun selected(): Boolean {
            var valid = false
            try {
                valid = visit === token && current() && visit === token
                return valid
            } finally {
                // Inspection may catch a failed observation as a storage failure.
                if (!valid) dismiss()
            }
        }

        /** A delayed dismissal belongs only to the sheet that registered it. */
        public fun dismiss() {
            if (visit === token) leave()
        }

        /** A local request only. The host must recheck ownership before starting a new lineage. */
        public fun startAgain(): Boolean {
            if (spent || visit !== token) return false
            spent = true
            try {
                return selected() && replace(Any())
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
                return if (selected() && replace(Any())) result else Review.Retired
            } finally {
                dismiss()
            }
        }
    }
}
