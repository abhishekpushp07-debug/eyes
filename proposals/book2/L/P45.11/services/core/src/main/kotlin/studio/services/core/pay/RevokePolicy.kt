package studio.services.core.pay

import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId

/** Issue once on authorized local entry. Retire on finish, profile change, restore or replacement. */
class InProgress(val unit: UnitId)

class RevokePolicy private constructor(
    val removals: Map<ProductId, Removal>,
    private val finish: InProgress?,
) {
    companion object {
        /** Only a complete, verified query for the same account is a Value. Additions are handled elsewhere. */
        fun decide(
            before: Entitlements,
            after: StoreResult<Set<ProductId>>,
            current: InProgress?,
            reason: Removal,
            prior: RevokePolicy? = null,
        ): RevokePolicy {
            val missing = when (after) {
                is StoreResult.Failure -> emptySet()
                is StoreResult.Value -> before.purchased() - after.value.toHashSet()
            }
            return plan(before, missing.associateWith { reason }, current, prior)
        }

        /** A mixed decision must explain exactly the losses in this complete query. */
        fun decide(
            before: Entitlements,
            after: StoreResult.Value<Set<ProductId>>,
            current: InProgress?,
            reasons: Map<ProductId, Removal>,
            prior: RevokePolicy? = null,
        ): RevokePolicy? {
            val removals = reasons.toMap()
            if (removals.keys != before.purchased() - after.value.toHashSet()) return null
            return plan(before, removals, current, prior)
        }

        private fun plan(
            before: Entitlements,
            removals: Map<ProductId, Removal>,
            current: InProgress?,
            prior: RevokePolicy?,
        ): RevokePolicy {
            val finish = current?.takeIf {
                val products = before.productsFor(TitleId(it.unit.title), it.unit.chapter).orEmpty()
                it === prior?.finish || products.any { id -> id in removals }
            }
            return RevokePolicy(removals, finish)
        }
    }

    /** Use fresh disk ownership after removal. The exception cannot request a download or outlive this playthrough. */
    fun access(
        policy: AccessPolicy,
        title: TitleSnapshot,
        selected: UnitId,
        completed: Set<Pair<String, Int>>,
        delivery: AccessDelivery,
        ownership: Entitlements,
        current: InProgress?,
    ): EpisodeAccess {
        val row = policy.access(title, selected, completed, delivery, ownership)
        if (row !is NeedsPass || current == null || current !== finish || current.unit != selected ||
            delivery.state != DeliveryState.Installed ||
            completed.any { it.first == selected.title && it.second == selected.chapter }
        ) return row
        return policy.access(title, selected, completed, delivery)
    }
}
