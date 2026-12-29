import java.io.File
import org.junit.Assert.assertEquals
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

    private fun compare(graph: Map<String, List<String>>, expected: List<String>?) {
        assertEquals(expected, CheckPayBoundaryTask.forbiddenPath(graph))
        val policy = File.createTempFile("policy", ".txt")
        try {
            policy.writeText(graph.entries.joinToString("\n") { (k, v) -> (listOf(k) + v).joinToString(" ") })
            val edges = graph.flatMap { (k, v) -> v.map { "$k $it" } }
            fun verify() = checkStoryPath(policy, graph.keys, edges)
            if (expected == null) verify() else {
                val failure = assertThrows(IllegalArgumentException::class.java) { verify() }
                assertTrue(failure.message!!.contains("${expected.first()} reaches ${expected.last()}"))
            }
        } finally {
            policy.delete()
        }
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
