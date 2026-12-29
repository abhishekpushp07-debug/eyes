package studio.script.compiler.check

import studio.script.compiler.bind.AccessBinding
import java.util.IdentityHashMap

object NothingElseForSale {
    private val productKeys = setOf("product", "products", "productid", "productids", "storeid", "passid")

    fun checkStory(
        access: AccessBinding,
        hints: Any?,
        cadence: Any?,
        timePolicy: Any?,
        meters: Any?,
        choices: Any?,
    ): String? {
        val ids = buildSet {
            for (pass in access.passes) {
                add(pass.id)
                add(pass.storeId)
            }
        }
        return checkTable(listOf(hints, cadence, timePolicy, meters, choices), ids)
    }

    fun checkTable(table: Any?, productIds: Set<String>): String? {
        val pending = ArrayDeque<Any?>()
        // Decoded aliases can share a container or refer back to it. Structural hashing would recurse.
        val seen = IdentityHashMap<Any, Boolean>()
        pending.addLast(table)
        while (pending.isNotEmpty()) {
            val value = pending.removeLast()
            if ((value is Map<*, *> || value is List<*>) && seen.put(value, true) != null) continue
            when (value) {
                is Map<*, *> -> for ((key, item) in value) {
                    val name = (key as? String)?.lowercase()?.replace("_", "")?.replace("-", "")
                    if (name in productKeys || key is String && key in productIds) return "PAY_NOT_FOR_SALE"
                    pending.addLast(item)
                }
                is List<*> -> pending.addAll(value)
                is String -> if (value in productIds) return "PAY_NOT_FOR_SALE"
            }
        }
        return null
    }
}
