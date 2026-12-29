package studio.script.compiler.check

import studio.script.compiler.bind.AccessBinding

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
        pending.addLast(table)
        while (pending.isNotEmpty()) {
            when (val value = pending.removeLast()) {
                is Map<*, *> -> for ((key, item) in value) {
                    val name = (key as? String)?.lowercase()?.replace("_", "")?.replace("-", "")
                    if (name in productKeys || key in productIds) return "PAY_NOT_FOR_SALE"
                    pending.addLast(item)
                }
                is List<*> -> pending.addAll(value)
                is String -> if (value in productIds) return "PAY_NOT_FOR_SALE"
            }
        }
        return null
    }
}
