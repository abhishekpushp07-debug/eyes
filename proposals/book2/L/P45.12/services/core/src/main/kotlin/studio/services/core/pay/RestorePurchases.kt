package studio.services.core.pay

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** One store session. The coordinator serializes refreshes and returns only complete, verified snapshots. */
class RestorePurchases private constructor(
    private val current: () -> Boolean,
    private val query: suspend () -> StoreResult<Entitlements>,
) {
    /** Keep one owner on the service writer. Replace even when returning to the same account. */
    class Sessions {
        private var active: Session? = null

        fun replace() = replace {}

        /** End the outgoing account's play on this writer. The hook must be synchronous and non-throwing. */
        fun replace(onRetire: () -> Unit): Session {
            val previous = active
            val next = Session(onRetire)
            active = next
            previous?.retire()
            return next
        }

        inner class Session internal constructor(private var onRetire: (() -> Unit)?) {
            fun current() = active === this

            fun retire() {
                if (current()) active = null
                val end = onRetire ?: return
                onRetire = null
                end()
            }
        }
    }

    companion object {
        /** For a fixed session whose owner cancels all work before replacement. */
        suspend fun start(
            query: suspend () -> StoreResult<Entitlements>,
            onFirstQuery: (StoreResult<Entitlements>) -> Unit,
        ): RestorePurchases = start({ true }, query, onFirstQuery)

        /** Bind current to the coordinator's exact session on the service writer. Retirement is permanent. */
        suspend fun start(
            current: () -> Boolean,
            query: suspend () -> StoreResult<Entitlements>,
            onFirstQuery: (StoreResult<Entitlements>) -> Unit,
        ): RestorePurchases {
            val session = RestorePurchases(current, query)
            val result = session.restore()
            if (current()) onFirstQuery(result)
            return session
        }
    }

    /** Offer and settings count purchased() only on success. A failure never means zero purchases. */
    suspend fun restore(): StoreResult<Entitlements> {
        currentCoroutineContext().ensureActive()
        if (!current()) return StoreResult.Failure(StoreFailure.Rejected)
        val result = query()
        currentCoroutineContext().ensureActive()
        return if (current()) result else StoreResult.Failure(StoreFailure.Rejected)
    }
}
