import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Who may stand on whom. An edge that slips through here is found months later, in a build that cannot be parted. */
class CheckModuleGraphTaskTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val rules =
        mapOf(
            ":kernel" to emptyList(),
            ":engine" to listOf(":kernel"),
            ":panel" to listOf(":engine"),
            ":media" to listOf(":kernel"),
            ":media:video" to listOf(":media"),
        )

    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("graph", CheckModuleGraphTask::class.java).get()
    }

    /** What the check says to these [edges], as a module with its inventory brings them, or null when all is well. */
    private fun said(
        rules: Map<String, List<String>>,
        modules: Set<String> = rules.keys,
        edges: List<String> = emptyList(),
        pureOnly: Boolean = false,
    ): String? {
        val policy =
            rules.entries.joinToString("\n") { (module, targets) ->
                "[\"$module\"]\nprojects = [${targets.joinToString { "\"$it\"" }}]\nexternal = []\n"
            }
        task.policy.set(temp.root.resolve("modules.toml").apply { writeText(policy) })
        task.modulePaths.set(modules)
        task.pureOnly.set(pureOnly)
        task.inventories.setFrom(temp.root.resolve("edges.txt").apply { writeText(edges.joinToString("\n")) })
        return runCatching { task.verify() }.exceptionOrNull()?.let { (it as GradleException).message }
    }

    @Test
    fun anEdgeStandsInThePolicyOrIsNamed() {
        assertEquals(null, said(rules, edges = listOf(":media:video :media", ":engine :kernel")))
        assertEquals(":media -> :media:video is not allowed", said(rules, edges = listOf(":media :media:video")))
        assertEquals(":engine -> org.a:b is not allowed", said(rules, edges = listOf(":engine org.a:b")))
        assertEquals(
            ":engine -> :kernel could not be resolved",
            said(rules, edges = listOf(":engine :kernel unresolved")),
        )
    }

    @Test
    fun aModuleWithoutAPolicyAndAPolicyWithoutAModuleAreNamed() {
        assertEquals(":desk has no dependency policy", said(rules, rules.keys + ":desk"))
        assertEquals(":media:video is not a Studio module", said(rules, rules.keys - ":media:video"))
    }

    /** The policy itself cannot allow it: a panel that stands on Android runs in no build without it. */
    @Test
    fun aPureModuleNeverStandsOnAnAndroidOne() {
        assertEquals(":panel -> :media is not allowed", said(rules + (":panel" to listOf(":media"))))
    }

    /** STUDIO_PURE leaves the Android modules out. Their rules wait, and those of the others still hold. */
    @Test
    fun withoutAndroidOnlyTheModulesThatAreHereAreHeldAgainstTheirRules() {
        val pure = setOf(":kernel", ":engine", ":panel")
        assertEquals(null, said(rules, pure, listOf(":engine :kernel"), pureOnly = true))
        assertEquals(
            ":engine -> :panel is not allowed",
            said(rules, pure, listOf(":engine :panel"), pureOnly = true),
        )
    }

    @Test
    fun aWordThatThePolicyDoesNotKnowStopsIt() {
        val policy = temp.root.resolve("modules.toml")
        policy.writeText("[\":kernel\"]\nprojects = []\nexternal = []\nfriends = [\":engine\"]\n")
        task.policy.set(policy)
        task.modulePaths.set(setOf(":kernel"))
        assertThrows(IllegalArgumentException::class.java) { task.verify() }
    }
}
