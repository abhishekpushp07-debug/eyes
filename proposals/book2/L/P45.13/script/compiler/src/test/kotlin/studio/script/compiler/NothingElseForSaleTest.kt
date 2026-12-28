package studio.script.compiler

import studio.script.compiler.check.NothingElseForSale

object NothingElseForSaleTest {
    @JvmStatic fun main(args: Array<String>) {
        val ids = setOf("fixture.pass")
        fun diagnostic(value: Any) = NothingElseForSale.checkTable(value, ids)
        for (kind in listOf("hint", "cadence", "time_policy", "meter", "choice")) {
            check(diagnostic(mapOf(kind to listOf(mapOf("product" to "unknown")))) == "PAY_NOT_FOR_SALE")
            check(diagnostic(mapOf(kind to mapOf("gate" to "fixture.pass"))) == "PAY_NOT_FOR_SALE")
            check(diagnostic(mapOf(kind to mapOf("ordinal" to 1))) == null)
        }
        check(diagnostic(mapOf("product_id" to null)) == "PAY_NOT_FOR_SALE")
        println("NothingElseForSaleTest 16 checks passed")
    }
}
