package studio.ui.hub.account

/** One title-page owner on a serialized host. Retire on any change of visit or observation. */
public class TwoSaves {
    public enum class Phone { ThisPhone, OtherPhone }

    public data class Card(
        val phone: Phone,
        val episode: Int,
        val fraction: Float,
        val playSeconds: Long,
        val lastPlayedAtEpochMs: Long,
    ) {
        internal fun valid(): Boolean =
            episode > 0 && fraction in 0f..1f && playSeconds >= 0 && lastPlayedAtEpochMs >= 0
    }

    public enum class Review { Verified, Pending, UpdateRequired, Refused }
    public enum class Result { KeptLocal, Installed, Pending, UpdateRequired, Refused, Retired }

    private var active: Sheet? = null
    private var writing = false

    public fun leave() {
        active = null
    }

    /** Only for a diverged pair. Bind the callbacks to these exact versions under one writer. */
    public fun present(
        local: Card,
        cloud: Card,
        current: () -> Boolean,
        verify: suspend (selected: () -> Boolean) -> Review,
        retain: (Phone) -> Unit,
        installCloud: () -> Unit,
    ): Sheet? {
        leave()
        if (writing || local.phone != Phone.ThisPhone || cloud.phone != Phone.OtherPhone) return null
        if (!local.valid() || !cloud.valid()) return null
        val sheet = Sheet(local, cloud, current, verify, retain, installCloud)
        active = sheet
        if (current() && active === sheet) return sheet
        sheet.close()
        return null
    }

    public inner class Sheet internal constructor(
        public val local: Card,
        public val cloud: Card,
        private val current: () -> Boolean,
        private val verify: suspend (selected: () -> Boolean) -> Review,
        private val retain: (Phone) -> Unit,
        private val installCloud: () -> Unit,
    ) {
        private var spent = false

        public fun close() {
            if (active === this) leave()
        }

        private fun selected(): Boolean {
            if (active !== this) return false
            if (!current()) close()
            return active === this
        }

        /** A fresh explicit choice is required after every attempt, even a failed check. */
        public suspend fun choose(phone: Phone): Result {
            if (spent || active !== this) return Result.Retired
            spent = true
            try {
                if (!selected()) return Result.Retired
                val review = verify(::selected)
                if (!selected()) return Result.Retired
                when (review) {
                    Review.Pending -> return Result.Pending
                    Review.UpdateRequired -> return Result.UpdateRequired
                    Review.Refused -> return Result.Refused
                    Review.Verified -> Unit
                }
                // An exception leaves this owner blocked until the host reconciles and replaces it.
                writing = true
                retain(if (phone == Phone.ThisPhone) Phone.OtherPhone else Phone.ThisPhone)
                val result = when {
                    !selected() -> Result.Retired
                    phone == Phone.ThisPhone -> Result.KeptLocal
                    else -> {
                        installCloud()
                        Result.Installed
                    }
                }
                writing = false
                return result
            } finally {
                close()
            }
        }
    }
}
