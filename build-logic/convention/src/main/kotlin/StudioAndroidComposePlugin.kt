import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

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
    extensions.configure<ComposeCompilerGradlePluginExtension> {
        stabilityConfigurationFiles.add(stability)
    }
    // Reports from different compilations have identical filenames. Assign one producer
    // per output directory so running tests cannot replace the production inventory.
    val reportRoot = layout.buildDirectory.dir("compose-reports")
    tasks.withType<KotlinCompile>().configureEach {
        if (name == "compileDebugKotlin") {
            // Kotlin resets this flag during task registration. Set it just before compilation
            // so every changed module emits a complete report and Gradle can still reuse it.
            doFirst { (this as KotlinCompile).incremental = false }
            inputs.property("studio.composeReport", "full-module-v2")
            val directory = reportRoot.get().asFile
            val plugin = "plugin:androidx.compose.compiler.plugins.kotlin"
            compilerOptions.freeCompilerArgs.addAll(
                "-P",
                "$plugin:reportsDestination=$directory",
                "-P",
                "$plugin:metricsDestination=$directory",
            )
            outputs.dir(directory)
        }
    }
}
