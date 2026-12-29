package studio.services.core.pay

/** One store session. The coordinator serializes each refresh and returns only complete, verified snapshots. */
class RestorePurchases private constructor(private val query: suspend () -> StoreResult<Entitlements>) {
    companion object {
        /** Start on the service writer, independently of opening a save or playing an installed episode. */
        suspend fun start(
            query: suspend () -> StoreResult<Entitlements>,
            onFirstQuery: (StoreResult<Entitlements>) -> Unit,
        ): RestorePurchases = RestorePurchases(query).also { onFirstQuery(it.restore()) }
    }

    /** Offer and settings use the same query. Count purchased() on success. Failure is never an empty result. */
    suspend fun restore(): StoreResult<Entitlements> = query()
}
