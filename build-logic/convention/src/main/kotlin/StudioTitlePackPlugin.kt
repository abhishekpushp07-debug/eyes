import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.FileTreeElement
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.specs.Spec
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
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
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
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
            val solo = providers.gradleProperty("studio.solo").orNull
            if (solo != null && !Regex("[a-z][a-z0-9_-]*").matches(solo)) {
                throw GradleException("studio.solo requires one title id")
            }
            val selected = solo ?: providers.gradleProperty("studio.titles").orNull
            for (isRelease in listOf(false, true)) {
                val mode = if (isRelease) "Release" else ""
                val output = if (isRelease) "releaseTitles" else "titles"
                val task =
                    tasks.register<CompileTitles>("compile${mode}Titles") {
                        val active = selection(target.file("titles"), selected, isRelease)
                        group = "build"
                        root.set(layout.projectDirectory)
                        compiler.from(cli)
                        release.set(isRelease)
                        paths.set(active)
                        destination.set(layout.buildDirectory.dir(output))
                        if (active.isNotEmpty()) {
                            // A common root keeps the title directory in each relative cache key.
                            inputsForTitle.from(
                                target.fileTree("titles") {
                                    for (folder in active.keys) {
                                        val prefix = folder.removePrefix("titles/")
                                        include(accepted.map { "$prefix/$it" })
                                        exclude(hidden.map { "$prefix/$it" })
                                    }
                                    exclude(UnlistedInput)
                                },
                            )
                        }
                    }
                tasks.register<StudioTitleAssets>("stage${mode}TitleAssets") {
                    compiled.set(task.flatMap { it.destination })
                    assets.set(layout.buildDirectory.dir("generated/$output"))
                    takeSealedTitles(target, isRelease)
                }
            }
        }
    }

    private fun selection(
        directory: File,
        ids: String?,
        release: Boolean,
    ): Map<String, String> {
        if (ids == null && release) return emptyMap()
        val wanted =
            ids
                ?.split(',')
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
                ?.toSet()
        val folders = children(directory) + children(directory.resolve("_fixtures"))
        val selected = sortedMapOf<String, String>()
        for (folder in folders) {
            if (wanted == null && folder.name == "_template") continue
            val manifest = folder.resolve("title.toml")
            if (!Files.isRegularFile(manifest.toPath(), NOFOLLOW_LINKS)) continue
            val id = titleId(manifest)
            if (wanted != null && id !in wanted) continue
            if (id in selected.values) throw GradleException("Duplicate title id: $id")
            selected[folder.relativeTo(directory.parentFile).invariantSeparatorsPath] = id
        }
        val missing = wanted.orEmpty() - selected.values.toSet()
        if (missing.isNotEmpty()) throw GradleException("Unknown title ids: ${missing.sorted().joinToString()}")
        return selected
    }

    private fun children(directory: File): List<File> {
        if (!Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS)) return emptyList()
        return directory
            .listFiles()
            .orEmpty()
            .filter {
                !it.name.startsWith(".") && !it.name.equals("builders", ignoreCase = true) &&
                    Files.isDirectory(it.toPath(), NOFOLLOW_LINKS)
            }.sortedBy { it.name }
    }

    // Read just the root slug. An episode or app id in a later table is never a title id.
    private fun titleId(manifest: File): String =
        manifest.useLines { lines ->
            lines
                .takeWhile { !it.trimStart().startsWith('[') }
                .mapNotNull { idLine.matchEntire(it)?.groupValues?.last() }
                .singleOrNull()
        } ?: throw GradleException("Expected one root title id in ${manifest.parentFile.name}/title.toml")

    private companion object {
        val idLine = Regex("""\s*(?:id|"id"|'id')\s*=\s*["']([a-z0-9]+(?:-[a-z0-9]+)*)["']\s*(?:#.*)?""")
        val hidden = listOf("**/.*", "**/.*/**", "**/_*", "**/_*/**", "**/builders/**")
        val accepted =
            listOf(
                "title.toml",
                "cast.toml",
                "lexicon.toml",
                "files.toml",
                "seeds.toml",
                "rules.toml",
                "clues.toml",
                "sounds.toml",
                "book/*.toml",
                "seasons/*/*.txt",
                "seasons/*/*.story",
                "seasons/*/*.bind.toml",
                "assets/img/e*/*.webp",
                "assets/audio/cue/*.ogg",
                "assets/audio/voice/e*/*.ogg",
                "assets/audio/voice/e*/*.peaks.json",
                "assets/model/*.glb",
                "assets/doc/*.toml",
                "assets/clip/e*/*.mp4",
                "assets/place/*.glb",
                "assets/place/*.json",
                "assets/place/*.webp",
                "assets/audio/bench/e*/*.ogg",
                "assets/audio/bench/e*/*.bench.json",
            )
    }
}

/** Directory links, private folders and non-numeric media folders are outside TitleWalker. */
private object UnlistedInput : Spec<FileTreeElement> {
    private val media = Regex("""(?:^|/)assets/(?:img|audio/voice|audio/bench|clip)/([^/]+)$""")
    private val episode = Regex("""e[0-9]+""")

    override fun isSatisfiedBy(element: FileTreeElement): Boolean {
        if (Files.isSymbolicLink(element.file.toPath())) return true
        if (!element.isDirectory) return false
        if (element.name.equals("builders", ignoreCase = true)) return true
        val match = media.find(element.relativePath.pathString) ?: return false
        return !episode.matches(match.groupValues.last())
    }
}

@CacheableTask
abstract class CompileTitles
    @Inject
    constructor(
        private val workers: WorkerExecutor,
    ) : DefaultTask() {
        @get:Classpath abstract val compiler: ConfigurableFileCollection

        // An id change alters the output directory name. Make it a non-incremental input.
        @get:Input abstract val paths: MapProperty<String, String>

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
            for (folder in paths.get().keys) {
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

    @get:Input @get:Optional
    abstract val sealed: Property<Boolean>

    @get:OutputDirectory abstract val assets: DirectoryProperty

    @TaskAction
    fun stage() {
        if (sealed.getOrElse(false)) requireSealedTitles(compiled.get().asFile)
        files.sync {
            into(assets)
            from(compiled) { into("titles").exclude(KEY_LIST) }
            from(compiled) { into("seal").include(KEY_LIST) }
        }
        // APK archives may omit directory entries, so publish the exact selected title IDs explicitly.
        val root = assets.get().dir("titles").asFile
        val ids =
            root
                .listFiles()
                .orEmpty()
                .filter { it.resolve("index.json").isFile && it.resolve("title.pack").isFile }
                .map { it.name }
                .sorted()
        if (ids.isEmpty()) return
        root.resolve("catalog").bufferedWriter().use { output ->
            for (id in ids) output.append(id).append('\n')
        }
    }
}
