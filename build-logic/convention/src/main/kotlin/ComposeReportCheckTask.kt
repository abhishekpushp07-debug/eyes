import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.io.File

internal fun Project.installComposeCheck() {
    val check =
        tasks.register<ComposeReportCheckTask>("composeReportCheck") {
            group = "verification"
            exceptions.set(layout.projectDirectory.file("config/compose-allow.txt"))
        }
    subprojects.forEach { module ->
        module.pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
            val reports = module.layout.buildDirectory.dir("compose-reports")
            val variant = if (module.providers.gradleProperty("studio.solo").isPresent) "solo" else "hub"
            val code = module.fileTree("src") { include("main/**/*.kt", "debug/**/*.kt", "$variant/**/*.kt") }
            check.configure {
                dependsOn(module.tasks.matching { it.name == "compileDebugKotlin" })
                sources.from(code)
                directories.from(reports)
            }
        }
    }
}

@DisableCachingByDefault(because = "Read small compiler reports and print the current inventory")
abstract class ComposeReportCheckTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directories: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val exceptions: RegularFileProperty

    @TaskAction
    fun inspect() {
        val allowed =
            exceptions
                .get()
                .asFile
                .readLines()
                .map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { line ->
                    val name = line.substringBefore(" | ")
                    require(line.substringAfter(" | ", "").isNotBlank()) { "Expected symbol | reason for $name" }
                    name
                }.toSet()
        val failures = sortedSetOf<String>()
        val code = sources.files
        for (dir in directories.files.sortedBy { it.path }) {
            val module = dir.parentFile.parentFile
            val src = code.filter { it.startsWith(module) }.joinToString("\n") { it.readText() }
            val reports = dir.walkTopDown().filter { it.name.endsWith("-composables.txt") }.toList()
            val main =
                reports.filterNot {
                    it.path.contains("UnitTest", ignoreCase = true) ||
                        it.path.contains("AndroidTest", ignoreCase = true)
                }
            val entries = main.flatMap(::parseComposeReport).filterNot { it.privateOnly(src) }
            if (main.all { it.length() == EMPTY_REPORT_BYTES } && composableDeclaration.containsMatchIn(src)) {
                failures.add("${module.name} has no composable report")
            }
            for (item in entries) item.check(module.name, allowed, failures)
            val skipped = entries.count { it.skippable }
            val unstable = entries.sumOf { it.unstable.size }
            logger.lifecycle("Compose ${module.name} composables=${entries.size} skippable=$skipped unstable=$unstable")
        }
        if (failures.isNotEmpty()) throw GradleException(failures.joinToString("\n"))
    }
}

private data class Component(
    val name: String,
    val skippable: Boolean,
    val unstable: List<String>,
) {
    fun check(
        module: String,
        allowed: Set<String>,
        failures: MutableSet<String>,
    ) {
        val key = "$module.$name"
        if (key in allowed && unstable.isEmpty()) return
        for (parameter in unstable) failures.add("$key unstable parameter $parameter")
        if (!skippable) failures.add("$key cannot be skipped")
    }

    fun privateOnly(source: String): Boolean {
        val symbol = Regex.escape(name.substringAfterLast('.'))
        val visible = Regex("""(?m)^\s*(?:public |internal )?fun (?:[\w.<>]+\.)?$symbol\s*\(""")
        val hidden = Regex("""\bprivate fun (?:[\w.<>]+\.)?$symbol\s*\(""")
        return hidden.containsMatchIn(source) && !visible.containsMatchIn(source)
    }
}

private val composableDeclaration = Regex("""@Composable\s+(?:[\w@.<>]+\s+)*fun\s+""")
private const val EMPTY_REPORT_BYTES = 0L
private const val DECLARATION_FLAGS = 1
private val declaration = Regex("""(?m)^([^\n]*?\bfun\s+)([\w.<>-]+)\(""")

// Kotlin 2.5 can omit the label. Only an explicit stable parameter may pass, even as reports evolve.
private val parameter = Regex("""(?m)^[ \t]+((?:[^:\s]+[ \t]+)*)([\w$<>-]+)[ \t]*:""")
private val stableFlags = Regex("""(?:unused[ \t]+)?stable[ \t]+""")

private fun parseComposeReport(file: File): List<Component> {
    val text = file.readText()
    val starts = declaration.findAll(text).toList()
    return starts.mapIndexed { index, match ->
        val end = starts.getOrNull(index.inc())?.range?.first ?: text.length
        val arguments = text.substring(match.range.last, end)
        val names =
            parameter
                .findAll(arguments)
                .mapNotNull {
                    val (flags, name) = it.destructured
                    if (stableFlags.matches(flags)) null else name
                }.toList()
        Component(match.groupValues.last(), "skippable" in match.groupValues[DECLARATION_FLAGS], names)
    }
}
