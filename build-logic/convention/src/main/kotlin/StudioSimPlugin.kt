import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.nio.file.Files
import javax.inject.Inject

private const val DEFAULT_CAMPAIGN_RUNS = 400
private const val NO_RUNS = 0
private const val EMPTY_REPORT = 0L

/** Apply at the root with the verified compiler output directory and the local simulator launcher. */
class StudioSimPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.pluginManager.apply("studio.titlepack")
        val compile = target.tasks.named("compileTitles", CompileTitles::class.java)
        val cli = target.configurations.named("studioTitleCompiler")
        target.tasks.register<SimTitles>("simTitles") {
            group = "verification"
            description = "Play every compiled title with the same reproducible campaign seeds."
            dependsOn(compile)
            // The line map and writer-only rules can change while the compiled pack stays byte-identical.
            inputs.files(compile.map { it.inputsForTitle }).withPathSensitivity(PathSensitivity.RELATIVE)
            compiled.set(compile.flatMap { it.destination })
            titles.set(compile.flatMap { it.paths }.map { it.values.sorted() })
            launcher.from(cli)
            entry.convention("studio.script.cli.MainKt")
            runs.convention(
                target.providers
                    .gradleProperty("studio.sim.runs")
                    .map(String::toInt)
                    .orElse(DEFAULT_CAMPAIGN_RUNS),
            )
            reports.convention(target.layout.buildDirectory.dir("reports/sim"))
        }
    }
}

@DisableCachingByDefault(because = "The campaign measures current runner timings")
abstract class SimTitles : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val compiled: DirectoryProperty

    @get:Input
    abstract val titles: ListProperty<String>

    @get:Classpath
    abstract val launcher: ConfigurableFileCollection

    @get:Input
    abstract val entry: Property<String>

    @get:Input
    abstract val runs: Property<Int>

    @get:OutputDirectory
    abstract val reports: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @TaskAction
    fun simulate() {
        val count = runs.get()
        if (count <= NO_RUNS) throw GradleException("studio.sim.runs must be positive")
        // Gradle may retain a directory from a previous selection. Only the current compiler manifest is authoritative.
        val ids = titles.get()
        if (ids.isEmpty()) throw GradleException("No compiled titles to simulate")
        for (id in ids) {
            val root = compiled.dir(id).get().asFile
            if (!root.resolve("title.pack").isFile) throw GradleException("Missing compiled title $id")
            val temp = Files.createTempDirectory(temporaryDir.toPath(), "campaign-").toFile()
            val result =
                exec.javaexec {
                    isIgnoreExitValue = true
                    classpath(launcher)
                    mainClass.set(entry)
                    args("sim", root.absolutePath, "--runs", count.toString(), "--seed", "1")
                    systemProperty("studio.sim.reportDirectory", temp.absolutePath)
                }
            val output = reports.dir(root.name).get().asFile
            output.mkdirs()
            for (name in listOf("index.md", "index.json", "failure.journal")) {
                val source = temp.resolve(name)
                val destination = output.resolve(name)
                if (source.isFile) {
                    source.copyTo(
                        destination,
                        overwrite = true,
                    )
                } else {
                    Files.deleteIfExists(destination.toPath())
                }
            }
            result.assertNormalExitValue()
            val pair = listOf("index.md", "index.json").map(temp::resolve)
            if (pair.any { !it.isFile || it.length() == EMPTY_REPORT }) {
                throw GradleException("Missing campaign report for ${root.name}")
            }
        }
    }
}
