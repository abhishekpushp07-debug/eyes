import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

internal fun Project.configureShots() {
    if (path != ":ui:testkit") {
        dependencies.add("testImplementation", dependencies.project(":ui:testkit"))
    }
    val jvm = androidCatalog.level("robolectricJvm")
    val sdk = androidCatalog.level("robolectricSdk")
    val launcher =
        extensions.getByType<JavaToolchainService>().launcherFor {
            languageVersion.set(JavaLanguageVersion.of(jvm))
        }
    val goldens = fileTree("src/test/snapshots")
    tasks.withType<Test>().configureEach {
        javaLauncher.set(launcher)
        systemProperty("robolectric.graphicsMode", "NATIVE")
        systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        systemProperty("studio.shots.sdk", sdk)
        systemProperty("roborazzi.compare.output.dir", "build/outputs/roborazzi/$name")
        systemProperty("roborazzi.result.dir", "build/test-results/$name/roborazzi")
        if (name != "recordShots") {
            inputs.files(goldens).withPathSensitivity(PathSensitivity.RELATIVE)
            systemProperty("roborazzi.test.verify", true)
        }
    }
    registerShotTasks()
}

private fun Project.registerShotTasks() {
    val tests = tasks
    tasks.register<Test>("recordShots") {
        description = "Records screenshots into this module's src/test/snapshots."
        group = "verification"
        val debug = tests.named<Test>("testDebugUnitTest").get()
        testClassesDirs = debug.testClassesDirs
        classpath = debug.classpath
        jvmArgs(debug.jvmArgs.orEmpty())
        systemProperty("java.awt.headless", true)
        systemProperty("roborazzi.test.record", true)
        doNotTrackState("Explicitly regenerates source-controlled golden files")
    }
    tasks.register("verifyShots") {
        description = "Verifies screenshots against this module's committed goldens."
        group = "verification"
        dependsOn("testDebugUnitTest")
    }
}
