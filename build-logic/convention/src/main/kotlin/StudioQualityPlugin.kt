import com.android.build.api.variant.AndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

// Batch the modules into one process per tool. The CLI jars carry their own Kotlin
// compilers and must never take part in the application's dependency resolution.
class StudioQualityPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val root = target.rootProject
        val update = target.providers.gradleProperty("golden.update").orNull == "true"
        if (update) {
            val requested =
                target.gradle.startParameter.taskNames
                    .map { it.substringAfterLast(':') }
            if (requested.any { it == "gate" || it == "gateFast" }) {
                throw GradleException("Run golden updates separately from the verification gate")
            }
            target.tasks.withType<Test>().configureEach {
                systemProperty("golden.update", "true")
                outputs.upToDateWhen { false }
                outputs.doNotCacheIf("Updates expected files") { true }
            }
        }
        if (target == root) {
            root.qualityTask("detekt", "detekt-cli")
            root.qualityTask("ktlintCheck", "ktlint-cli")
            return
        }
        root.pluginManager.apply(StudioQualityPlugin::class.java)
        // Expose a private outgoing variant so Gradle resolves the classpath in its owning module.
        // Passing another project's live configuration into a root task breaks parallel builds.
        target.configurations.consumable("studioAnalysisElements") {
            outgoing.artifacts(target.providers.provider { target.analysisClasspath().files })
        }
        val dependency =
            root.dependencies.project(
                mapOf(
                    "path" to target.path,
                    "configuration" to "studioAnalysisElements",
                ),
            )
        val analysis = root.configurations.detachedConfiguration(dependency)
        root.tasks.withType<StudioLintTask>().configureEach {
            if (detekt.get() || !root.stagedOnly()) {
                sources.from(target.fileTree("src") { include("**/*.kt", "**/*.kts") })
            }
            if (detekt.get()) {
                libraries.from(analysis)
            }
        }
    }

    private fun Project.stagedOnly(): Boolean =
        gradle.startParameter.taskNames
            .singleOrNull()
            ?.trimStart(':') == "ktlintCheck" &&
            providers.gradleProperty("studio.lintFiles").isPresent

    private fun Project.qualityTask(
        taskName: String,
        alias: String,
    ) {
        val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
        val tool = catalog.findLibrary(alias).get().get()
        val cli = dependencies.create("${tool.module}:${tool.version}:all@jar")
        val files = configurations.detachedConfiguration(cli)
        val rules =
            File(
                StudioQualityPlugin::class.java.protectionDomain.codeSource.location
                    .toURI(),
            )
        val staged = providers.gradleProperty("studio.lintFiles")
        val stagedOnly = stagedOnly()
        tasks.register<StudioLintTask>(taskName) {
            group = "verification"
            detekt.set(alias == "detekt-cli")
            toolClasspath.from(files)
            jvmTarget.set(catalog.findVersion("jvm").get().requiredVersion)
            if (detekt.get()) {
                ruleClasspath.from(rules)
                config.set(layout.projectDirectory.file("config/detekt/detekt.yml"))
            } else {
                config.set(layout.projectDirectory.file(".editorconfig"))
                if (stagedOnly) {
                    sources.from(file(staged.get()).readLines().map { file(it) })
                }
            }
            receipt.set(layout.buildDirectory.file("reports/quality/$taskName.txt"))
        }
    }

    private fun Project.analysisClasspath(): ConfigurableFileCollection {
        val result = objects.fileCollection()
        val pure = pluginManager.hasPlugin("org.jetbrains.kotlin.jvm")
        val classpath = if (pure) "testCompileClasspath" else "debugUnitTestCompileClasspath"
        val external =
            configurations.getByName(classpath).incoming.artifactView {
                componentFilter { it !is ProjectComponentIdentifier }
                if (!pure) attributes.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "android-classes-jar")
            }
        result.from(external.files)
        if (!pure) {
            result.from(extensions.getByType(AndroidComponentsExtension::class.java).sdkComponents.bootClasspath)
        }
        return result
    }
}

@CacheableTask
abstract class StudioLintTask : DefaultTask() {
    @get:Input abstract val detekt: Property<Boolean>

    @get:Input abstract val jvmTarget: Property<String>

    @get:Classpath abstract val toolClasspath: ConfigurableFileCollection

    @get:Classpath abstract val libraries: ConfigurableFileCollection

    @get:Classpath abstract val ruleClasspath: ConfigurableFileCollection

    @get:InputFiles
    @get:SkipWhenEmpty
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val config: RegularFileProperty

    @get:OutputFile abstract val receipt: RegularFileProperty

    @get:Inject abstract val exec: ExecOperations

    @TaskAction
    fun analyze() {
        val paths = sources.files.map { it.absolutePath }.sorted()
        val output = ByteArrayOutputStream()
        val result =
            exec.javaexec {
                classpath(toolClasspath)
                // Detekt resolves the entire joined source graph in one JVM: 4,045 files were full at 3 GiB and it never
                // came to an end. Formatting stays at 1 GiB.
                maxHeapSize = if (detekt.get()) "4g" else "1g"
                if (detekt.get()) {
                    mainClass.set(detektLauncher(paths))
                    args("--config", config.get().asFile)
                    args("--jvm-target", jvmTarget.get(), "--plugins", ruleClasspath.asPath)
                    // Stable detekt needs its matching stdlib first to resolve Kotlin built-ins.
                    args("--classpath", (toolClasspath + libraries).asPath)
                } else {
                    mainClass.set("com.pinterest.ktlint.Main")
                    args("--editorconfig=${config.get().asFile}", *paths.toTypedArray())
                }
                standardOutput = output
                errorOutput = output
                isIgnoreExitValue = true
            }
        val log = output.toString(Charsets.UTF_8)
        if (result.exitValue != 0) {
            logger.error(log)
            val first = log.lineSequence().firstOrNull { ".kt:" in it } ?: log.lineSequence().first()
            throw GradleException("$name failed: $first")
        }
        logger.lifecycle("$name checked ${paths.size} Kotlin file(s)")
        receipt.get().asFile.writeText("Checked ${paths.size} Kotlin files\n")
    }

    // The Java launcher expands @files only before the main class. Detekt's own
    // argument-file reader splits paths at spaces, even when they are quoted.
    private fun detektLauncher(paths: List<String>): String {
        val file = temporaryDir.resolve("detekt.args")
        val input = paths.joinToString(",").replace("\\", "\\\\").replace("\"", "\\\"")
        file.writeText("io.gitlab.arturbosch.detekt.cli.Main\n--input\n\"$input\"\n")
        return "@${file.absolutePath}"
    }
}
