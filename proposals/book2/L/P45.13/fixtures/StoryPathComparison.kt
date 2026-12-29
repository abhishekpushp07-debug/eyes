import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// Synthetic policy rows for J P43.15. H's TOML reader and resolved inventory are not exercised here.
internal fun modulePolicy(policy: File) = policy.readLines().associate { row ->
    val fields = row.split(' ')
    fields.first() to fields.drop(1)
}

internal fun inventoryProblems(rules: Map<String, List<String>>, inventory: List<String>) =
    inventory.filter { it.substringAfter(' ') !in rules[it.substringBefore(' ')].orEmpty() }

class StoryPathComparison {
    private val allowed = mapOf(
        ":app" to listOf(":services:core"),
        ":ui:hub" to listOf(":services:core"),
        ":services:core" to emptyList(),
        ":services:play" to emptyList(),
    )

    private fun compare(
        graph: Map<String, List<String>>,
        expected: List<String>?,
        storyPathFailure: List<String>? = expected,
    ) {
        assertEquals(expected, CheckPayBoundaryTask.forbiddenPath(graph))
        val policy = File.createTempFile("policy", ".txt")
        try {
            policy.writeText(graph.entries.joinToString("\n") { (k, v) -> (listOf(k) + v).joinToString(" ") })
            val edges = graph.flatMap { (k, v) -> v.map { "$k $it" } }
            fun verify() = checkStoryPath(policy, graph.keys, edges)
            if (storyPathFailure == null) verify() else {
                val failure = assertThrows(IllegalArgumentException::class.java) { verify() }
                assertTrue(failure.message!!.contains("${storyPathFailure.first()} reaches ${storyPathFailure.last()}"))
            }
        } finally {
            policy.delete()
        }
    }

    @Test fun paymentWrappersDoNotNeedADirectServicePayImportToLeak() {
        val types = listOf(
            "studio.app.pay.PurchaseCoordinator",
            "studio.ui.hub.pay.PurchasesSection",
            "studio.services.core.access.NeedsPass",
            "studio.services.core.fake.FakeStore",
            "studio.services.core.pay.RestorePurchases.Sessions.Session",
            "studio.services.core.pay.RevokePolicy",
        )
        for (type in types) {
            val alias = "import ${type.replace(".", " /* gap */ . ")} as Local"
            assertTrue(type, CheckPayBoundaryTask.forbiddenSource(":apps:sample", alias))
            assertTrue(type, CheckPayBoundaryTask.forbiddenApi("public fun get ()L${type.replace('.', '/')};"))
            assertFalse(type, CheckPayBoundaryTask.forbiddenSource(":app", alias))
        }
        for (type in listOf("app.payment.Example", "ui.hub.payout.Row", "services.core.fake.FakeStorehouse")) {
            assertFalse(type, CheckPayBoundaryTask.forbiddenSource(":engine", "import studio.$type"))
            assertFalse(type, CheckPayBoundaryTask.forbiddenApi("fun get(): studio.$type"))
        }
    }

    @Test fun hostAndServiceSourcesStayOutsideStoryModules() {
        val files = mapOf(
            ":app" to listOf(
                "P45.10/app/src/main/kotlin/studio/app/pay/PurchaseCoordinator.kt",
                "P45.10/app/src/test/kotlin/studio/app/PurchaseCoordinatorTest.kt",
                "P45.11/app/src/test/kotlin/studio/app/ReconciliationTest.kt",
                "P45.12/app/src/test/kotlin/studio/app/RestoreSessionTest.kt",
            ),
            ":services:core" to listOf(
                "P45.11/services/core/src/main/kotlin/studio/services/core/pay/RevokePolicy.kt",
                "P45.11/services/core/src/test/kotlin/studio/services/core/RevokePolicyTest.kt",
                "P45.12/services/core/src/main/kotlin/studio/services/core/pay/RestorePurchases.kt",
                "P45.12/services/core/src/test/kotlin/studio/services/core/RestorePurchasesTest.kt",
                "P45.21/services/core/src/test/kotlin/studio/services/core/PurchaseDrillTest.kt",
            ),
        )
        for ((owner, paths) in files) for (path in paths) {
            val source = File(path).readText()
            assertFalse(path, CheckPayBoundaryTask.forbiddenSource(owner, source))
            for (module in listOf(":kernel", ":engine", ":sim", ":apps:sample", ":surfaces:test")) {
                assertTrue("$path in $module", CheckPayBoundaryTask.forbiddenSource(module, source))
            }
        }
    }

    @Test fun drillDoesNotAuthorizeAnAppDependencyFromServices() {
        // P45.21 combines app and service tests. A production reverse edge would reach services from itself.
        val graph = allowed + (":services:core" to listOf(":app"))
        compare(graph, null, storyPathFailure = listOf(":services:core", ":app", ":services:core"))
    }

    @Test fun allowedHostCannotRelayPaymentsToAnyStoryModule() {
        for (module in listOf(":kernel", ":engine", ":sim", ":apps:chat", ":surfaces:test")) {
            compare(allowed + (module to emptyList()), null)
            compare(allowed + (module to listOf(":services:play")), listOf(module, ":services:play"))
            for (host in listOf(":app", ":ui:hub")) {
                compare(allowed + (module to listOf(host)), listOf(module, host, ":services:core"))
            }
        }
    }

    @Test fun cyclesAndSharedDependenciesTerminateWithoutHidingAPath() {
        val graph = allowed + mapOf(
            ":engine" to listOf(":a", ":b"),
            ":a" to listOf(":b"),
            ":b" to listOf(":a"),
        )
        compare(graph, null)
        compare(graph + (":b" to listOf(":a", ":ui:hub")), listOf(":engine", ":b", ":ui:hub", ":services:core"))
    }

    @Test fun resolvedVariantCanDifferFromThePolicy() {
        val policy = allowed + (":apps:test" to emptyList())
        val resolved = policy + (":apps:test" to listOf(":ui:hub"))
        assertNull(CheckPayBoundaryTask.forbiddenPath(policy))
        assertEquals(listOf(":apps:test", ":ui:hub", ":services:core"), CheckPayBoundaryTask.forbiddenPath(resolved))
    }
}
