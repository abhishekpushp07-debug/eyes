package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.script.compiler.bind.AccessBinding
import studio.script.compiler.check.NothingElseForSale
import studio.script.compiler.check.NothingElseForSale.Reference

class NothingElseForSaleTest {
    private val episodes = mapOf(1 to 1, 2 to 1)
    private val pass = mapOf(
        "kind" to "pass", "id" to "local.pass", "store_id" to "store.pass",
        "name_key" to "name", "description_key" to "description", "episodes" to listOf(2),
    )
    private val catalogue = mapOf("free" to listOf(1), "products" to listOf(pass))
    private val access = AccessBinding.bind(catalogue, episodes).getOrThrow()

    @Test fun productFieldsAreForbiddenEvenWithoutACatalogue() {
        val free = AccessBinding.bind(null, episodes).getOrThrow()
        for (key in listOf("product", "products", "product_id", "productIds", "store-id", "passId")) {
            val hints = listOf(mapOf(key to "unknown"))
            assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkStory(free, hints, null, null, null, null))
        }
        assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkTable(mapOf("product_id" to null), emptySet()))
    }

    @Test fun everyTableRejectsBothIdsInKeysAndValues() {
        for (id in listOf("local.pass", "store.pass")) {
            for (row in listOf(mapOf(id to 1), mapOf("gate" to listOf(id)))) {
                for (i in 0..4) {
                    val tables = List(5) { if (it == i) listOf(row) else null }
                    val (hints, cadence, timePolicy, meters, choices) = tables
                    assertEquals("PAY_NOT_FOR_SALE",
                        NothingElseForSale.checkStory(access, hints, cadence, timePolicy, meters, choices))
                }
            }
        }
    }

    @Test fun boundReferencesReachProductsThroughCyclesAndSharedDefinitions() {
        val root = Reference("root")
        val definitions = mapOf(
            "root" to listOf(Reference("branch"), Reference("branch")),
            "branch" to listOf(Reference("leaf"), root),
            "leaf" to mapOf("gate" to Reference("store.pass")),
        )
        for (i in 0..4) {
            val (h, c, t, m, choices) = List(5) { if (it == i) root else null }
            assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkStory(access, h, c, t, m, choices, definitions))
        }
        assertNull(NothingElseForSale.checkStory(access, "root", null, null, null, null, definitions))
        assertNull(NothingElseForSale.checkStory(access, root, null, null, null, null, definitions - "leaf"))
    }

    @Test fun deepBoundKeysReachLocalProductsWithoutRecursion() {
        val definitions = (0 until 10_000).associate { "ref$it" to Reference("ref${it + 1}") }
        val data = mapOf(Reference("ref0") to 1)
        assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkStory(
            access, null, data, null, null, null, definitions + ("ref10000" to "local.pass"),
        ))
    }

    @Test fun ordinaryValuesRemainLegal() {
        val row = mapOf("ordinal" to 1, "key" to "store.pass.extra", "production" to null)
        assertNull(NothingElseForSale.checkStory(access, row, row, row, row, row))
    }

    @Test fun repeatedAliasesAreBoundedAndDoNotHideProductReferences() {
        val cycle = mutableListOf<Any>()
        val row = mutableMapOf<String, Any>("next" to cycle)
        cycle.add(row)
        var shared: Any = row
        repeat(40) { shared = listOf(shared, shared) }
        assertNull(NothingElseForSale.checkStory(access, shared, null, null, null, null))
        row["condition"] = "store.pass"
        assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkStory(access, shared, null, null, null, null))
    }

    @Test fun deeplyNestedInputStillReturnsADiagnostic() {
        var data: Any = mapOf("product" to "unknown")
        repeat(10_000) { data = listOf(data) }
        assertEquals("PAY_NOT_FOR_SALE", NothingElseForSale.checkTable(data, emptySet()))
    }
}
