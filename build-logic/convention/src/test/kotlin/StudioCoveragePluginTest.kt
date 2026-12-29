import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StudioCoveragePluginTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun onlyTheSimulatorExcludesItsCampaignsFromCoverage() {
        val root = ProjectBuilder.builder().withProjectDir(temp.root).build()
        val simulator = child(root, "sim")
        val control = child(child(root, "other"), "sim")
        assertEquals(setOf(CLOCK_TEST, "finalCampaign", "seasonCampaign", "robotSeason"), disabledTasks(simulator))
        assertEquals(setOf(CLOCK_TEST), disabledTasks(control))
    }

    private fun child(
        parent: Project,
        name: String,
    ): Project =
        ProjectBuilder
            .builder()
            .withParent(parent)
            .withName(name)
            .build()

    private fun disabledTasks(project: Project): Set<String> {
        StudioCoveragePlugin().apply(project)
        val coverage = project.extensions.getByType(KoverProjectExtension::class.java)
        val disabled = coverage.currentProject.instrumentation.disabledForTestTasks
        return disabled.get()
    }
}
