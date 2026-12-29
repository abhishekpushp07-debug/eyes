import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.build.SeasonPage
import studio.build.installSeasonGate
import studio.build.writesSeasonReport

class SeasonGateTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** The root of the studio with its other gates, and one task that writes a report. */
    private fun studio(vararg asked: String, title: String? = null): Project {
        val root = ProjectBuilder.builder().withProjectDir(temp.root).build()
        root.gradle.startParameter.setTaskNames(asked.toList())
        title?.let { root.gradle.startParameter.projectProperties = mapOf("studio.title" to it) }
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
        // A page about packs of yesterday would say passed for a season that nobody has compiled since.
        assertEquals(setOf("compileTitles"), root.before("seasonPage"))
        for (task in listOf("campaign", "seasonGate").map(root.tasks::getByName)) {
            assertEquals(setOf("seasonPage"), task.finalizedBy.getDependencies(task).map { it.name }.toSet())
        }
    }

    /** A stand-in for season_report.py: it writes down what it was asked and ends as it is told. */
    @Test
    fun theBuildIsGreenOnlyWhenThePageEndsWithZero() {
        val page = studio("seasonGate").tasks.getByName("seasonPage") as SeasonPage
        val tool = temp.newFolder("tools", "book3").resolve("season_report.py")
        val asked = temp.root.resolve("asked")
        val words =
            mapOf(
                0 to "",
                1 to "The season is not finished",
                2 to "The season waits",
                7 to "The season is not finished",
                64 to "There is no compiled title p75",
            )
        for ((code, said) in words) {
            tool.writeText("import sys\nopen('asked', 'w').write(' '.join(sys.argv[1:]))\nsys.exit($code)\n")
            val error = runCatching { page.print() }.exceptionOrNull()
            assertEquals("$code", said, error?.message.orEmpty().substringBefore('.'))
            assertEquals("build/titles/p75", asked.readText())
        }
        val debts = temp.newFolder("build", "reports", "season").resolve("debt.json").apply { writeText("{}") }
        runCatching { page.print() }
        assertEquals("build/titles/p75 ${debts.path}", asked.readText())
    }

    @Test
    fun theTitleFromTheCommandLineIsTheOneThePageIsAbout() {
        assertEquals("mini", (studio(title = "mini").tasks.getByName("seasonPage") as SeasonPage).title.get())
    }

    @Test
    fun aReportAskedForAloneBringsNoPage() {
        val campaign = studio("campaign").tasks.getByName("campaign")
        assertEquals(emptySet<Task>(), campaign.finalizedBy.getDependencies(campaign))
    }
}
