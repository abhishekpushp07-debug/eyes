import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

class StudioPurityPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.tasks.register("checkPurity", CheckPurityTask::class.java) {
            group = "verification"
            description = "Guard pure modules and restrict Android access to engine internals."
            root.set(project.layout.projectDirectory)
            project.subprojects.filter { it.path !in pureModules && it.childProjects.isEmpty() }.forEach { module ->
                androidSources.from(
                    module.fileTree("src").matching {
                        include("**/*.kt", "**/*.kts", "**/*.java")
                    },
                )
            }
            pureModules.forEach { path ->
                sources.from(
                    project.project(path).fileTree("src").matching {
                        include("**/*.kt", "**/*.kts")
                    },
                )
            }
        }
    }
}

@DisableCachingByDefault(because = "Source verification has no generated output")
abstract class CheckPurityTask : DefaultTask() {
    @get:Internal
    abstract val root: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val androidSources: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val problems = sortedSetOf<String>()
        for (file in sources.files) {
            val path = file.relativeTo(root.get().asFile).invariantSeparatorsPath
            val code = kotlinCode(file.readText())
            for (match in forbiddenImport.findAll(code)) {
                val prefix = match.groupValues[1].filterNot(Char::isWhitespace)
                problems.add("$path:${lineAt(code, match)}: forbidden pure-module import $prefix.")
            }
            if (path.startsWith("engine/")) {
                for (match in engineRule(code).findAll(code)) {
                    val usage = match.value.filterNot(Char::isWhitespace)
                    problems.add("$path:${lineAt(code, match)}: forbidden in deterministic engine: $usage")
                }
            }
        }
        for (file in androidSources.files) {
            val path = file.relativeTo(root.get().asFile).invariantSeparatorsPath
            problems.addAll(forbiddenEngineReferences(path, file.readText()))
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }
}

private val forbiddenImport = Regex("""\bimport\s+(androidx?|java\s*\.\s*awt|kotlin\s*\.\s*random)\s*\.""")
private val alias = Regex("""\bimport\s+java\.lang\.(System|Thread)\s+as\s+(\w+)""")

private fun engineRule(code: String): Regex {
    val names = alias.findAll(code).groupBy({ it.groupValues[1] }, { it.groupValues[2] })

    fun type(name: String) = (listOf(name) + names[name].orEmpty()).joinToString("|", "(?:", ")")
    val access = """\s*(?:\.|::)\s*"""
    val clock = """${type("System")}$access(?:currentTimeMillis|nanoTime)"""
    val sleep = """${type("Thread")}${access}sleep"""
    return Regex("""\b(?:$clock|$sleep|java\s*\.\s*util\s*\.\s*Date)\b""")
}

// Keep line numbers intact while ignoring comments and non-interpolated string contents.
private val trivia =
    Regex(
        """//[^\n]*|/\*[\s\S]*?\*/|""" + "\"\"\"[^$]*?\"\"\"" + """|"(?:[^"\\$\n]|\\.)*"|'(?:[^'\\\n]|\\.)'""",
    )

private fun kotlinCode(text: String): String =
    trivia.replace(text) { token -> token.value.map { if (it == '\n') it else ' ' }.joinToString("") }.replace("`", "")

private fun lineAt(
    text: String,
    match: MatchResult,
): Int = text.take(match.range.first).count { it == '\n' } + 1

// ADR-0015 documents the reason for each additional name. Keep the exceptions out of release code.
private val androidTypes = setOf("Emit", "Input", "MediaOrigin", "Ctx", "EpisodeKey", "Item", "PlayerPin", "World")
private const val DEBUG_PATH = "app/src/debug/kotlin/studio/app/debug/"
private val diagnosticTypes =
    mapOf(
        "${DEBUG_PATH}WorldProbe.kt" to setOf("vm.Block", "vm.Step", "vm.Vm", "vm.WorldHash", "world.Carry"),
        "${DEBUG_PATH}StartProbe.kt" to setOf("vm.ReplayResult", "vm.Replayer", "vm.WorldHash"),
        "${DEBUG_PATH}Robot.kt" to setOf("vm.WorldHash"),
        "app/src/test/kotlin/studio/app/SavedBootBudgetTest.kt" to
            setOf("vm.Block", "vm.Journal", "vm.Step", "vm.Vm", "vm.WorldHash"),
        "app/src/testDebug/kotlin/studio/app/debug/DebugRobotTest.kt" to setOf("vm.Vm", "world.Status"),
    )

private val engineAccess = Regex("""\bstudio\s*\.\s*engine\s*\.\s*(vm|world)\b(?:\s*\.\s*(\*|[\w$]+))?""")

internal fun forbiddenEngineReferences(
    path: String,
    source: String,
): List<String> {
    val code = kotlinCode(source)
    val exceptions = diagnosticTypes[path].orEmpty()
    return engineAccess
        .findAll(code)
        .mapNotNull { match ->
            val (area, name) = match.destructured
            if (name in androidTypes || "$area.$name" in exceptions) return@mapNotNull null
            "$path:${lineAt(code, match)}: Android cannot use ${match.value.trim()}. See ADR-0015."
        }.toList()
}
