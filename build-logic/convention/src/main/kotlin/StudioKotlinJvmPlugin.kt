import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

class StudioKotlinJvmPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("java-library")
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        pluginManager.apply("studio.quality")
        val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
        extensions.configure<KotlinJvmProjectExtension> {
            jvmToolchain(catalog.findVersion("jvm").get().requiredVersion.toInt())
            explicitApi()
            compilerOptions {
                allWarningsAsErrors.set(true)
                progressiveMode.set(true)
                freeCompilerArgs.add("-Xjsr305=strict")
            }
        }
        for (alias in listOf("junit", "kotlin-test")) {
            dependencies.add("testImplementation", catalog.findLibrary(alias).get())
        }
        tasks.withType<Test>().configureEach {
            useJUnit()
            testLogging {
                events("failed")
                exceptionFormat = TestExceptionFormat.FULL
            }
        }
    }
}
