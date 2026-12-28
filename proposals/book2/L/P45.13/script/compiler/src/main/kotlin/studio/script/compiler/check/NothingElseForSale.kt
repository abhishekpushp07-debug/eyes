package studio.script.compiler.check

/** Apply separately to the decoded hint, cadence, time-policy, meter and choice tables. */
object NothingElseForSale {
    private val productKeys = setOf("product", "products", "productid", "productids", "storeid", "passid")

    fun checkTable(table: Any?, productIds: Set<String>): String? {
        fun mentionsProduct(value: Any?): Boolean = when (value) {
            is Map<*, *> -> value.any { (key, item) ->
                val name = (key as? String)?.lowercase()?.replace("_", "")?.replace("-", "")
                name in productKeys || key in productIds || mentionsProduct(item)
            }
            is List<*> -> value.any(::mentionsProduct)
            is String -> value in productIds
            else -> false
        }
        return if (mentionsProduct(table)) "PAY_NOT_FOR_SALE" else null
    }
}
