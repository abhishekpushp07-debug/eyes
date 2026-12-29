package studio.script.compiler

import studio.script.compiler.bind.AccessBinding

object AccessBindingTest {
    @JvmStatic fun main(args: Array<String>) {
        val episodes = mapOf(1 to 1, 2 to 1, 3 to 2)
        val pass = mapOf("kind" to "pass", "id" to "p", "store_id" to "fixture",
            "name_key" to "key.name", "description_key" to "key.description")
        val paid = pass + ("episodes" to listOf(2L, 3L))
        fun table(product: Map<String, *>, free: List<Int> = listOf(1)) =
            mapOf("free" to free, "products" to listOf(product))
        fun reject(expected: String, data: Map<String, *>) {
            val reason = AccessBinding.bind(data, episodes).exceptionOrNull()?.message
            check(reason == expected) { "expected $expected, got $reason" }
        }

        check(AccessBinding.bind(null, episodes).getOrThrow().free == episodes.keys)
        check(AccessBinding.bind(table(paid), episodes).getOrThrow().coverage ==
            mapOf(1 to emptySet(), 2 to setOf("fixture"), 3 to setOf("fixture")))
        val season = AccessBinding.bind(table(pass + ("season" to 1L), listOf(1, 3)), episodes).getOrThrow()
        check(season.passes.single().episodes == setOf(1, 2) && season.coverage[1]!!.isEmpty())
        reject("ACCESS_EPISODE_UNCOVERED", table(pass + ("episodes" to listOf(2))))
        reject("ACCESS_FIRST_NOT_FREE", table(paid, listOf(3)))
        reject("ACCESS_UNKNOWN_KEY", table(paid + ("price" to 0)))
        reject("ACCESS_UNKNOWN_KEY", table(paid + ("quantity" to 1)))
        reject("ACCESS_UNKNOWN_KEY", table(paid) + ("other" to true))
        reject("ACCESS_EMPTY_PASS", table(pass + ("season" to 9)))
        reject("ACCESS_UNKNOWN_EPISODE", table(pass + ("episodes" to listOf(4))))
        reject("ACCESS_KIND", table(paid + ("kind" to "item")))
        reject("ACCESS_TARGET", table(paid + ("season" to 1)))
        reject("ACCESS_NUMBER", table(pass + ("season" to 4294967297L)))
        reject("ACCESS_TEXT", table(paid - "description_key"))
        reject("ACCESS_DUPLICATE_PRODUCT", table(paid) + ("products" to listOf(paid, paid)))
        reject("ACCESS_EMPTY_PASS", table(pass + ("episodes" to listOf(1)), listOf(1, 2, 3)))
        reject("ACCESS_EMPTY_PASS", table(pass + ("season" to 1), listOf(1, 2, 3)))
        val titleKeys = setOf("key.name", "key.description")
        check(AccessBinding.bind(null, episodes, emptySet()).getOrThrow().free == episodes.keys)
        check(AccessBinding.bind(table(paid), episodes, titleKeys).getOrThrow().passes.single().nameKey == "key.name")
        fun rejectText(products: List<Map<String, *>>, keys: Set<String>) {
            val data = table(paid) + ("products" to products)
            check(AccessBinding.bind(data, episodes, keys).exceptionOrNull()?.message == "ACCESS_UNKNOWN_TEXT_KEY")
        }
        rejectText(listOf(paid), titleKeys - "key.name")
        rejectText(listOf(paid), titleKeys - "key.description")
        val other = paid + mapOf("id" to "p2", "store_id" to "fixture2", "name_key" to "other.name")
        rejectText(listOf(paid, other), titleKeys)
        val both = table(paid) + ("products" to listOf(paid, other))
        check(AccessBinding.bind(both, episodes, titleKeys + "other.name").getOrThrow().coverage[2]?.toList() ==
            listOf("fixture", "fixture2"))
        println("AccessBindingTest 23 checks passed")
    }
}
