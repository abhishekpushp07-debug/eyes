import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CheckStoryPathTaskTest {
    private val policy = File(System.getenv("MODULES"))
    private val rules = modulePolicy(policy)
    private val edges = rules.flatMap { (source, targets) -> targets.map { "$source $it" } }

    @Test fun existingPolicyAndRepresentativeInventory() {
        assertEquals(29, rules.size)
        checkStoryPath(policy, rules.keys, edges)
        for (source in listOf(":kernel", ":engine", ":sim", ":surfaces", ":apps:chat")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                checkStoryPath(policy, rules.keys, edges + "$source :services:core")
            }
            assertTrue(error.message!!.contains("$source -> :services:core"))
        }
    }

    @Test fun newlyPermittedHubEdgeCannotLeakIntoChat() {
        val scratch = File.createTempFile("modules", ".toml")
        try {
            fun add(text: String, module: String, target: String): String {
                val prefix = "[\"$module\"]\nprojects = ["
                require(prefix in text)
                return text.replace(prefix, "$prefix\"$target\", ")
            }
            val hub = add(policy.readText(), ":ui:hub", ":services:core")
            scratch.writeText(hub)
            checkStoryPath(scratch, rules.keys, edges + ":ui:hub :services:core")
            scratch.writeText(add(hub, ":apps:chat", ":ui:hub"))
            val error = assertThrows(IllegalArgumentException::class.java) {
                checkStoryPath(scratch, rules.keys, edges + ":apps:chat :ui:hub")
            }
            assertTrue(error.message!!.contains(":apps:chat reaches :services:core"))
        } finally {
            scratch.delete()
        }
    }
}
