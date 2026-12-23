import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

class StudioAndroidComposePlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("studio.android.library")
            configureCompose()
        }
}

internal fun Project.configureCompose() {
    configureShots()
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
    extensions.getByType<CommonExtension>().buildFeatures.compose = true
    val catalog = androidCatalog
    dependencies.add("implementation", dependencies.platform(catalog.findLibrary("compose-bom").get()))
    for (artifact in listOf("runtime", "ui", "foundation", "animation")) {
        dependencies.add("implementation", catalog.findLibrary("compose-$artifact").get())
    }
    val stability = rootProject.layout.projectDirectory.file("config/compose_stability.conf")
    val metrics = layout.buildDirectory.dir("compose-metrics")
    val collectMetrics = providers.gradleProperty("studio.composeMetrics").orNull.toBoolean()
    extensions.configure<ComposeCompilerGradlePluginExtension> {
        stabilityConfigurationFiles.add(stability)
        if (collectMetrics) {
            metricsDestination.set(metrics)
            reportsDestination.set(metrics)
        }
    }
}
