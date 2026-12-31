package studio.script.compiler.text

internal sealed interface InventoryMatch {
    data class Ready(val idsByAddress: Map<String, String>) : InventoryMatch
    data class Invalid(val reason: String) : InventoryMatch
}

/**
 * Match independent source rows to compiled leaves before key allocation.
 * T is an immutable record whose equality includes raw text, speaker, kind and scope.
 * Keep physical rows until both identities and addresses have been checked.
 */
internal fun <T : Any> matchTextInventory(
    source: List<Pair<String, T>>,
    compiled: List<T>,
    addressOf: (T) -> String,
): InventoryMatch {
    val rows = mutableMapOf<String, T>()
    val ids = mutableMapOf<String, String>()
    for ((id, row) in source) {
        if (id.isBlank() || rows.put(id, row) != null) return InventoryMatch.Invalid("invalid or repeated identity")
        val address = addressOf(row)
        if (address.isBlank() || ids.put(address, id) != null) {
            return InventoryMatch.Invalid("invalid or repeated source address")
        }
    }
    for (row in compiled) {
        val id = ids[addressOf(row)] ?: return InventoryMatch.Invalid("unexpected compiled address")
        val original = rows.remove(id) ?: return InventoryMatch.Invalid("repeated compiled address")
        if (original != row) return InventoryMatch.Invalid("changed display record")
    }
    if (rows.isNotEmpty()) return InventoryMatch.Invalid("missing compiled record")
    return InventoryMatch.Ready(ids)
}
