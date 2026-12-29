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

class StudioNoWakeLocksPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val check = project.tasks.register("checkNoWakeLocks", CheckNoWakeLocksTask::class.java) {
            group = "verification"
            description = "Forbid explicit wake locks in module sources."
            root.set(project.layout.projectDirectory)
            project.allprojects.forEach { module ->
                sources.from(module.fileTree("src").matching { include("**/*.kt", "**/*.kts", "**/*.java") })
            }
        }
        project.tasks.matching { it.name == "check" || it.name == "gate" }.configureEach { dependsOn(check) }
    }
}

@DisableCachingByDefault(because = "Source verification has no generated output")
abstract class CheckNoWakeLocksTask : DefaultTask() {
    @get:Internal
    abstract val root: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val paths = sources.files.associateBy { it.relativeTo(root.get().asFile).invariantSeparatorsPath }
        val errors = wakeLockErrors(paths.keys) { paths.getValue(it).readText() }
        if (errors.isNotEmpty()) throw GradleException(errors.joinToString("\n"))
    }
}

// Reject the type or factory even if acquisition is deferred, aliased or delegated.
private val wakeApi = Regex("""\b(?:WakeLock|newWakeLock|acquireWakeLock|setWakeMode|startWakefulService)\b""")
private val javaEscape = Regex("""\\u+([0-9a-fA-F]{4})""")
private val javaTrivia = Regex("""//[^\r\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\]++)*"|'(?:\\.|[^'\\]++)*'""")

internal fun wakeLockErrors(paths: Set<String>, read: (String) -> String): List<String> = buildList {
    if (paths.isEmpty()) add("checkNoWakeLocks found no source files")
    for (path in paths.sorted()) {
        val text = read(path)
        val code = if (path.endsWith(".java")) {
            val decoded = javaEscape.replace(text) { it.groupValues[1].toInt(16).toChar().toString() }
            javaTrivia.replace(decoded) { it.value.replace(Regex("[^\n]"), " ") }
        } else {
            KotlinCode(text).read()
        }
        for (match in wakeApi.findAll(code)) {
            add("$path:${lineAt(code, match)}: forbidden ${match.value}. Use the foreground window flag.")
        }
    }
}
