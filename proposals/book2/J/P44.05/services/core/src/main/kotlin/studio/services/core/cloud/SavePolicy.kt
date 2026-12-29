package studio.services.core.cloud

import studio.engine.save.Order

public sealed interface SaveDecision {
    public data object Nothing : SaveDecision
    public data object Upload : SaveDecision
    public data object TakeCloud : SaveDecision
    public data class Ask(val local: CloudMeta, val cloud: CloudMeta) : SaveDecision
}

public object SavePolicy {
    /** Order compares local to remote. Pass null until the two saves can be compared. */
    public fun decide(
        local: CloudMeta?,
        cloud: CloudResult<CloudMeta?>,
        order: Order?,
        sessionOpen: Boolean,
        consent: Boolean,
    ): SaveDecision {
        if (!consent || local == null || cloud !is CloudResult.Success) return SaveDecision.Nothing
        val remote = cloud.value
        if (remote == null) return if (order == null) SaveDecision.Upload else SaveDecision.Nothing
        return when (order) {
            null, Order.Same -> SaveDecision.Nothing
            Order.Descendant -> SaveDecision.Upload
            Order.Ancestor -> if (sessionOpen) SaveDecision.Nothing else SaveDecision.TakeCloud
            Order.Diverged -> if (sessionOpen) SaveDecision.Nothing else SaveDecision.Ask(local, remote)
        }
    }
}
