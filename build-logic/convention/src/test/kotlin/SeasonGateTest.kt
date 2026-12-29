import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.build.installSeasonGate
import studio.build.writesSeasonReport

class SeasonGateTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** The root of the studio with its other gates, and one task that writes a report. */
    private fun studio(vararg asked: String): Project {
        val root = ProjectBuilder.builder().withProjectDir(temp.root).build()
        root.gradle.startParameter.setTaskNames(asked.toList())
        root.tasks.register("compileTitles")
        root.installSeasonGate("campaign")
        root.tasks.register("campaign") { writesSeasonReport() }
        for (gate in listOf("gate", "gateFast")) root.tasks.register(gate) { dependsOn("compileTitles") }
        return root
    }

    private fun Project.before(name: String): Set<String> {
        val seen = mutableSetOf<Task>()
        val open = ArrayDeque(listOf(tasks.getByName(name)))
        while (open.isNotEmpty()) {
            val task = open.removeFirst()
            for (next in task.taskDependencies.getDependencies(task)) if (seen.add(next)) open += next
        }
        return seen.map { it.name }.toSet()
    }

    @Test
    fun noOtherGateWaitsForTheSeason() {
        val root = studio("gate")
        for (gate in listOf("gate", "gateFast")) assertFalse(root.before(gate).any { "season" in it || it == "campaign" })
    }

    @Test
    fun theGateStartsTheReportsAndTheirPage() {
        val root = studio(":seasonGate")
        // A page that the gate waited for would not come after a red report.
        assertEquals(setOf("campaign"), root.before("seasonGate"))
        for (task in listOf("campaign", "seasonGate").map(root.tasks::getByName)) {
            assertEquals(setOf("seasonPage"), task.finalizedBy.getDependencies(task).map { it.name }.toSet())
        }
    }

    @Test
    fun aReportAskedForAloneBringsNoPage() {
        val campaign = studio("campaign").tasks.getByName("campaign")
        assertEquals(emptySet<Task>(), campaign.finalizedBy.getDependencies(campaign))
    }
}
