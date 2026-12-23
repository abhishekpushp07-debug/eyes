import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.Incremental
import org.gradle.work.InputChanges
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import org.gradle.workers.WorkerExecutor
import java.io.File
import javax.inject.Inject

class StudioTitlePackPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("base")
            val cli =
                configurations.create("studioTitleCompiler") {
                    isCanBeConsumed = false
                    isCanBeResolved = true
                }
            dependencies.add(
                cli.name,
                dependencies.project(
                    mapOf(
                        "path" to ":script:cli",
                        "configuration" to "runtimeElements",
                    ),
                ),
            )
            val selected = providers.gradleProperty("studio.titles").orNull
            val folders = availableTitles(file("titles"))
            for (isRelease in listOf(false, true)) {
                val active = selection(folders, selected, isRelease)
                val mode = if (isRelease) "Release" else ""
                val output = if (isRelease) "releaseTitles" else "titles"
                val task =
                    tasks.register<CompileTitles>("compile${mode}Titles") {
                        group = "build"
                        root.set(layout.projectDirectory)
                        compiler.from(cli)
                        release.set(isRelease)
                        paths.set(active)
                        destination.set(layout.buildDirectory.dir(output))
                        for (folder in active) {
                            inputsForTitle.from(
                                fileTree(folder) {
                                    include(accepted)
                                    exclude("**/.*", "**/.*/**", "**/_*", "**/_*/**", "**/builders/**")
                                },
                            )
                        }
                    }
                tasks.register<StudioTitleAssets>("stage${mode}TitleAssets") {
                    compiled.set(task.flatMap { it.destination })
                    assets.set(layout.buildDirectory.dir("generated/$output"))
                }
            }
        }
    }

    private fun availableTitles(directory: File): List<String> {
        val children = directory.listFiles().orEmpty().toList() + directory.resolve("_fixtures").listFiles().orEmpty()
        return children
            .filter { it.resolve("title.toml").isFile && !it.name.startsWith(".") }
            .map { it.relativeTo(directory.parentFile).invariantSeparatorsPath }
            .sorted()
    }

    private fun selection(
        all: List<String>,
        ids: String?,
        release: Boolean,
    ): List<String> {
        if (ids == null) return if (release) emptyList() else all.filterNot { it.endsWith("/_template") }
        return ids
            .split(',')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .map { id ->
                all.singleOrNull { it.substringAfterLast('/') == id }
                    ?: throw GradleException("Unknown or ambiguous title folder: $id")
            }.sorted()
    }

    private companion object {
        val accepted =
            listOf(
                "title.toml",
                "cast.toml",
                "lexicon.toml",
                "rules.toml",
                "clues.toml",
                "seasons/s*/e*.txt",
                "seasons/s*/e*.story",
                "seasons/s*/e*.bind.toml",
                "assets/img/e*/*.webp",
                "assets/audio/cue/*.ogg",
                "assets/audio/voice/e*/*.ogg",
                "assets/model/*.glb",
                "assets/doc/*.toml",
            )
    }
}

@CacheableTask
abstract class CompileTitles
    @Inject
    constructor(
        private val workers: WorkerExecutor,
    ) : DefaultTask() {
        @get:Classpath abstract val compiler: ConfigurableFileCollection

        @get:Input abstract val paths: ListProperty<String>

        @get:Input abstract val release: Property<Boolean>

        @get:Internal abstract val root: DirectoryProperty

        @get:Incremental
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val inputsForTitle: ConfigurableFileCollection

        @get:OutputDirectory abstract val destination: DirectoryProperty

        @TaskAction
        fun compile(changes: InputChanges) {
            val directory = root.get().asFile
            val changed =
                changes
                    .getFileChanges(
                        inputsForTitle,
                    ).map { it.file.relativeTo(directory).invariantSeparatorsPath }
            val queue = workers.noIsolation()
            for (folder in paths.get()) {
                if (changes.isIncremental && changed.none { it.startsWith("$folder/") }) continue
                queue.submit(TitleCompileWork::class.java) {
                    runtime.from(compiler)
                    working.set(root)
                    output.set(destination)
                    source.set(folder)
                    strict.set(release)
                }
            }
            queue.await()
        }
    }

interface TitleCompileParameters : WorkParameters {
    val runtime: ConfigurableFileCollection
    val working: DirectoryProperty
    val output: DirectoryProperty
    val source: Property<String>
    val strict: Property<Boolean>
}

/** Launch each title in a separate JVM so the compiler cannot retain state in the Gradle daemon. */
abstract class TitleCompileWork : WorkAction<TitleCompileParameters> {
    @get:Inject abstract val process: ExecOperations

    override fun execute() {
        process
            .javaexec {
                mainClass.set("studio.script.cli.MainKt")
                classpath(parameters.runtime)
                workingDir(parameters.working.get().asFile)
                maxHeapSize = "384m"
                args(
                    "compile",
                    parameters.source.get(),
                    "--out",
                    parameters.output
                        .get()
                        .asFile.absolutePath,
                )
                if (parameters.strict.get()) args("--release", "--strict")
            }.assertNormalExitValue()
    }
}

@CacheableTask
abstract class StudioTitleAssets : DefaultTask() {
    @get:Inject abstract val files: FileSystemOperations

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val compiled: DirectoryProperty

    @get:OutputDirectory abstract val assets: DirectoryProperty

    @TaskAction
    fun stage() {
        files.sync {
            into(assets)
            from(compiled) { into("titles") }
        }
    }
}
