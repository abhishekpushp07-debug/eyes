import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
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
        if (path != ":testkit") {
            dependencies.add("testImplementation", dependencies.project(":testkit"))
        }
        val testJvm = providers.gradleProperty("studio.testJvm")
        val toolchains = extensions.getByType<JavaToolchainService>()
        tasks.withType<Test>().configureEach {
            if (testJvm.isPresent) {
                javaLauncher.set(toolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(testJvm.get())) })
            }
            useJUnit()
            testLogging {
                events("failed")
                exceptionFormat = TestExceptionFormat.FULL
            }
        }
    }
}
