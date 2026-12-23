import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.inject.Inject

class StudioSecretsPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.tasks.register("checkSecrets", CheckSecretsTask::class.java) {
            group = "verification"
            description = "Scan Git files for credentials without logging any matched values."
            root.set(project.layout.projectDirectory)
        }
    }
}

@DisableCachingByDefault(because = "Always verify current Git contents without persisting secrets")
abstract class CheckSecretsTask : DefaultTask() {
    @get:Inject
    abstract val exec: ExecOperations

    @get:Internal
    abstract val root: DirectoryProperty

    @TaskAction
    fun verify() {
        val paths = ByteArrayOutputStream()
        exec.exec {
            workingDir(root.get().asFile)
            commandLine("git", "ls-files", "--cached", "--others", "--exclude-standard", "-z")
            standardOutput = paths
        }
        val problems = sortedSetOf<String>()
        for (path in paths.toString(Charsets.UTF_8).split('\u0000')) {
            val file = root.get().asFile.resolve(path)
            if (!file.isFile || Files.isSymbolicLink(file.toPath())) continue
            file.inputStream().buffered().use { input ->
                input.mark(8192)
                if (input.readNBytes(8192).contains(0)) return@use
                input.reset()
                input.reader(Charsets.UTF_8).useLines { lines ->
                    lines.forEachIndexed { index, line ->
                        if (patterns.any { it.containsMatchIn(line) }) {
                            problems.add("$path:${index + 1}: possible credential")
                        }
                    }
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }
}

private val patterns = listOf(
    Regex("""-----BEGIN (?:[A-Z0-9-]+ )*PRIVATE KEY(?: BLOCK)?-----"""),
    Regex("""\b(?:AKIA|AIza)[A-Za-z0-9_-]+"""),
    Regex("""(?i)\b(?:password|secret)\s*=\s*(?:"[^"$\s][^"]*"|'[^'$\s][^']*'|(?<==)[\w+/@!%.-]+|[\w+/@!%.-]+(?=\s*(?:$|[;,#]|//)))"""),
)
