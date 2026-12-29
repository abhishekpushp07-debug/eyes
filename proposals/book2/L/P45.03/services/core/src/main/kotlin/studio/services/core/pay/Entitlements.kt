package studio.services.core.pay

// Stand-ins for shared IDs. ProductId is unique across the app's store catalogue.
@JvmInline value class TitleId(val value: String)
@JvmInline value class ProductId(val value: String)

sealed interface EntitlementSource {
    data class Purchase(val receipt: String, val signature: String) : EntitlementSource
    data class Grant(val why: String) : EntitlementSource {
        init { require(why.isNotBlank()) }
    }
}

enum class Build { Internal, Beta, Release }
enum class Removal { Refunded, Revoked }

class Entitlements internal constructor(
    private val access: Map<TitleId, Map<Int, Set<ProductId>>>,
    private val held: Map<ProductId, EntitlementSource>,
) {
    // A known episode with no required pass is free. Missing data never grants access.
    fun covers(title: TitleId, episode: Int): Boolean {
        val products = access[title]?.get(episode) ?: return false
        return products.isEmpty() || products.any(held::containsKey)
    }

    fun owned(): Set<ProductId> = held.keys.toSet()

    // Build grants open episodes but never appear in the store account's purchase history.
    fun purchased(): Set<ProductId> = held.filterValues { it is EntitlementSource.Purchase }.keys.toSet()

    internal fun productsFor(title: TitleId, episode: Int): Set<ProductId>? = access[title]?.get(episode)?.toSet()
}
