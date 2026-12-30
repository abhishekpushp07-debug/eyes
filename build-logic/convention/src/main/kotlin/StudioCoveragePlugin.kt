import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

class StudioCoveragePlugin : Plugin<Project> {
    private val minimumLineCoverage =
        mapOf(
            ":kernel" to 90,
            ":script:model" to 85,
            ":script:compiler" to 90,
            ":engine" to 90,
            ":sim" to 70,
        )

    override fun apply(root: Project) {
        root.instrument()
        root.subprojects.forEach { module ->
            module.plugins.withType<StudioQualityPlugin> {
                module.instrument()
                root.dependencies.add("kover", module)
                // A single aggregate HTML report includes Android as well as JVM code.
                module.tasks.matching { it.name == "koverHtmlReport" }.configureEach { enabled = false }
            }
        }
    }

    private fun Project.instrument() {
        pluginManager.apply("org.jetbrains.kotlinx.kover")
        val threshold = minimumLineCoverage[path]
        extensions.configure<KoverProjectExtension> {
            currentProject.instrumentation.disabledForTestTasks.add(CLOCK_TEST)
            // These are asked for by name: before an export, before the gate of a season, before a phone plays it.
            if (path == ":sim") {
                currentProject.instrumentation.disabledForTestTasks
                    .addAll("finalCampaign", "seasonCampaign", "robotSeason")
            }
            reports {
                filters {
                    excludes {
                        classes("*.ModuleKt", "*\$\$serializer", "*\$\$serializer\$*")
                    }
                }
                if (threshold != null) {
                    verify {
                        rule("Minimum line coverage") {
                            minBound(threshold, CoverageUnit.LINE)
                        }
                    }
                }
            }
        }
    }
}
