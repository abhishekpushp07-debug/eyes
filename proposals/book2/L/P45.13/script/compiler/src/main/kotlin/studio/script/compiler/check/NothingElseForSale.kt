package studio.script.compiler.check

import studio.script.compiler.bind.AccessBinding
import java.util.IdentityHashMap

object NothingElseForSale {
    private val productKeys = setOf("product", "products", "productid", "productids", "storeid", "passid")

    // Only the binder can distinguish a symbol reference from a string with the same spelling.
    data class Reference(val symbol: String)

    fun checkStory(
        access: AccessBinding,
        hints: Any?,
        cadence: Any?,
        timePolicy: Any?,
        meters: Any?,
        choices: Any?,
        definitions: Map<String, Any?> = emptyMap(),
    ): String? {
        val ids = buildSet {
            for (pass in access.passes) {
                add(pass.id)
                add(pass.storeId)
            }
        }
        return checkTable(listOf(hints, cadence, timePolicy, meters, choices), ids, definitions)
    }

    fun checkTable(
        table: Any?,
        productIds: Set<String>,
        definitions: Map<String, Any?> = emptyMap(),
    ): String? {
        val expanded = mutableSetOf<String>()
        val pending = ArrayDeque<Any?>()
        // Decoded aliases can share a container or refer back to it. Structural hashing would recurse.
        val seen = IdentityHashMap<Any, Boolean>()
        pending.addLast(table)
        while (pending.isNotEmpty()) {
            val value = pending.removeLast()
            if ((value is Map<*, *> || value is List<*>) && seen.put(value, true) != null) continue
            when (value) {
                is Reference -> {
                    if (value.symbol in productIds) return "PAY_NOT_FOR_SALE"
                    if (expanded.add(value.symbol)) pending.addLast(definitions[value.symbol])
                }
                is Map<*, *> -> for ((key, item) in value) {
                    val name = (key as? String)?.lowercase()?.replace("_", "")?.replace("-", "")
                    if (name in productKeys || key is String && key in productIds) return "PAY_NOT_FOR_SALE"
                    if (key is Reference) pending.addLast(key)
                    pending.addLast(item)
                }
                is List<*> -> pending.addAll(value)
                is String -> if (value in productIds) return "PAY_NOT_FOR_SALE"
            }
        }
        return null
    }
}
