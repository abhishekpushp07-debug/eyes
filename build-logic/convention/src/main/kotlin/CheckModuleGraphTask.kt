import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Dependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ModuleComponentSelector
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentSelector
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

internal val pureModules = setOf(
    ":kernel", ":script:model", ":script:compiler", ":script:cli", ":engine", ":sim", ":testkit",
    ":desk", ":panel",
)

/** A module has a build file. It may also be the parent of another module, as :media is of :media:video. */
internal fun Project.studioModules(): List<Project> = subprojects.filter { it.buildFile.exists() }

/** The deepest module wins: media/video/src belongs to :media:video, not to :media. */
internal fun owningModule(
    file: String,
    modules: Collection<String>,
): String? = modules.filter { file.startsWith(it.drop(1).replace(':', '/') + "/") }.maxByOrNull { it.length }

class StudioModuleGraphPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val check = project.tasks.register("checkModuleGraph", CheckModuleGraphTask::class.java) {
            group = "verification"
            description = "Verify direct project and library dependencies against the module policy."
            policy.set(project.layout.projectDirectory.file("docs/architecture/modules.toml"))
            pureOnly.set(project.providers.environmentVariable("STUDIO_PURE").isPresent)
        }

        // api and implementation are declaration buckets. Resolve through their production
        // compile classpaths, including the variants created by the Android plugin.
        project.studioModules().forEach { module ->
            val path = module.path
            val inventory = module.tasks.register("studioModuleEdges", ModuleEdgesTask::class.java) {
                output.set(module.layout.buildDirectory.file("reports/graph/dependencies.txt"))
                val declared = module.directDependencies()
                edges.addAll(declared.map { "$path $it" })
                module.configurations.filter { it.isProductionClasspath() }.forEach { configuration ->
                    edges.addAll(
                        configuration.incoming.resolutionResult.rootComponent.map { root ->
                            root.edgesFor(path, declared)
                        },
                    )
                }
            }
            check.configure {
                modulePaths.add(path)
                inventories.from(inventory.flatMap { it.output })
            }
        }
    }
}

// Resolve each variant in its owning project. The root reads only relocatable reports.
@CacheableTask
abstract class ModuleEdgesTask : DefaultTask() {
    @get:Input
    abstract val edges: ListProperty<String>

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun collect() {
        output.get().asFile.writeText(edges.get().toSortedSet().joinToString("\n"))
    }
}

private fun Project.directDependencies(): Set<String> =
    listOf("api", "implementation").flatMap { bucket ->
        configurations.findByName(bucket)?.allDependencies.orEmpty().map(Dependency::coordinate)
    }.toSet()

private fun Dependency.coordinate(): String = if (this is ProjectDependency) path else "$group:$name"

private fun org.gradle.api.artifacts.Configuration.isProductionClasspath(): Boolean =
    isCanBeResolved && (name == "compileClasspath" || name.endsWith("CompileClasspath")) &&
        !name.contains("test", ignoreCase = true)

private fun ResolvedComponentResult.edgesFor(path: String, declared: Set<String>): List<String> =
    dependencies.mapNotNull { edge ->
        val request = when (val selector = edge.requested) {
            is ModuleComponentSelector -> "${selector.group}:${selector.module}"
            is ProjectComponentSelector -> selector.projectPath
            else -> return@mapNotNull null
        }
        if (edge.isConstraint || request !in declared) return@mapNotNull null
        if (edge !is ResolvedDependencyResult) return@mapNotNull "$path $request unresolved"
        val selected = when (val id = edge.selected.id) {
            is ProjectComponentIdentifier -> id.projectPath
            is ModuleComponentIdentifier -> "${id.group}:${id.module}"
            else -> id.displayName
        }
        "$path $selected"
    }

@DisableCachingByDefault(because = "Policy verification has no generated output")
abstract class CheckModuleGraphTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val policy: RegularFileProperty

    @get:Input
    abstract val modulePaths: ListProperty<String>

    /** The Android modules are absent from this build. Check the edges of those that are here. */
    @get:Input
    @get:Optional
    abstract val pureOnly: Property<Boolean>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val inventories: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val modules = modulePaths.get().toSet()
        val rules = modulePolicy(policy.get().asFile).filterKeys { !pureOnly.getOrElse(false) || it in modules }
        val problems = sortedSetOf<String>()
        (modules - rules.keys).forEach { problems.add("$it has no dependency policy") }
        (rules.keys - modules).forEach { problems.add("$it is not a Studio module") }
        rules.forEach { (source, targets) ->
            targets.filter { forbidden(source, it, modules) }.forEach { problems.add("$source -> $it is not allowed") }
        }
        inventories.files.flatMap { it.readLines() }.forEach { entry ->
            val (source, target) = entry.split(" ", limit = 3)
            when {
                target !in rules[source].orEmpty() -> problems.add("$source -> $target is not allowed")
                entry.endsWith(" unresolved") -> problems.add("$source -> $target could not be resolved")
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
        logger.lifecycle("Module graph verified for ${modules.size} modules")
    }
}

private fun forbidden(source: String, target: String, modules: Set<String>): Boolean =
    when {
        source == target -> true
        target.startsWith(":") && target !in modules -> true
        source == ":kernel" -> target != "org.jetbrains.kotlin:kotlin-stdlib"
        source in pureModules && target.startsWith(":") -> target !in pureModules
        source in pureModules -> target.startsWith("android") || target.startsWith("com.android.")
        source == ":ui:kit" && target == ":engine" -> true
        source.startsWith(":apps:") || source == ":surfaces" ->
            target.startsWith(":apps:") || target == ":surfaces" || material(target)
        else -> material(target)
    }

private fun material(target: String): Boolean =
    target.startsWith("androidx.compose.material") || target.startsWith("com.google.android.material:")

// This policy uses only quoted module headers and arrays of coordinates. Reject malformed
// entries instead of silently dropping an unknown key or treating it as a new permission.
private fun modulePolicy(file: File): Map<String, Set<String>> {
    val text = file.readLines().joinToString("\n") { it.substringBefore('#') }.trim()
    val header = Regex("""(?m)^\["(:[\w:-]+)"]""")
    val array = Regex("""(projects|external)\s*=\s*\[([^]]*)]""")
    val coordinate = Regex(""""([\w.:-]+)"""")
    val result = mutableMapOf<String, Set<String>>()
    val headers = header.findAll(text).toList()
    require(headers.firstOrNull()?.range?.first == 0) { "Invalid module header in ${file.name}" }
    headers.forEachIndexed { index, entry ->
        val source = entry.groupValues[1]
        val section = text.substring(entry.range.last + 1, headers.getOrNull(index + 1)?.range?.first ?: text.length)
        val arrays = array.findAll(section).toList()
        require(arrays.map { it.groupValues[1] }.sorted() == listOf("external", "projects") &&
            array.replace(section, "").isBlank() && source !in result) { "Invalid policy for $source" }
        result[source] = arrays.flatMap { field ->
            val values = field.groupValues[2].trim().removeSuffix(",")
            if (values.isBlank()) return@flatMap emptyList()
            values.split(',').map { item ->
                val value = coordinate.matchEntire(item.trim())?.groupValues?.get(1)
                require(value != null && value.startsWith(":") == (field.groupValues[1] == "projects")) {
                    "Invalid coordinate in $source"
                }
                value
            }
        }.toSet()
    }
    return result
}
