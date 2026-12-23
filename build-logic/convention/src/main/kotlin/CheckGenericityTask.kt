import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

class StudioGenericityPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.tasks.register("checkGenericity", CheckGenericityTask::class.java) {
            group = "verification"
            description = "Keep title names, contacts and vocabulary out of reusable code and resources."
            root.set(project.layout.projectDirectory)
            seed.set(root.file("config/genericity/seed.txt"))
            allow.set(root.file("config/genericity/allow.txt"))
            manifests.from(project.fileTree("titles").matching {
                include("*/title.toml", "*/cast.toml")
            })
            project.subprojects.filter { it.childProjects.isEmpty() }.forEach { module ->
                sources.from(module.fileTree("src").matching {
                    include(
                        "**/*.kt", "**/*.kts", "**/res/**", "**/resources/**", "**/assets/**",
                        "**/AndroidManifest.xml",
                    )
                    if (module.path in setOf(":script:compiler", ":sim")) exclude("test/**")
                })
            }
        }
    }
}

@DisableCachingByDefault(because = "Source verification has no generated output")
abstract class CheckGenericityTask : DefaultTask() {
    @get:Internal
    abstract val root: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val seed: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val allow: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val manifests: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val forbidden = titleWords() - exceptions()
        if (forbidden.isEmpty()) return
        val alternatives = forbidden.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        val words = Regex("""(?<![\p{L}\p{M}\p{N}_])(?:$alternatives)(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
        val problems = sortedSetOf<String>()
        for (file in sources.files) {
            val path = file.relativeTo(root.get().asFile).invariantSeparatorsPath
            if (file.inputStream().use { it.readNBytes(4096).contains(0) }) continue
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    words.findAll(line).forEach {
                        problems.add("$path:${index + 1}: forbidden title word '${it.value}'")
                    }
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }

    private fun titleWords(): Set<String> {
        val titles = manifests.files.filter { it.name == "title.toml" }
        val values = if (titles.isEmpty()) {
            seed.get().asFile.readLines().map { it.substringBefore('#') }
        } else {
            val directories = titles.map { it.parentFile }.toSet()
            manifests.files.filter { it.parentFile in directories }.flatMap { it.manifestWords() }
        }
        return values.map { it.trim().lowercase() }.filter(String::isNotBlank).toSet()
    }

    private fun exceptions(): Set<String> = allow.get().asFile.readLines().mapIndexedNotNull { index, raw ->
        val line = raw.trim()
        if (line.isBlank() || line.startsWith('#')) return@mapIndexedNotNull null
        val (word, reason) = line.substringBefore('#').trim() to line.substringAfter('#', "").trim()
        require(reason.isNotEmpty()) { "allow.txt:${index + 1}: use word # reason" }
        word.lowercase()
    }.toSet()
}

// Only quoted strings in the manifest fields below contribute title vocabulary.
// Ignore comments and keys, including keys inside inline tables and arrays of contacts.
private val quoted = Regex(""""(?:\\.|[^"\\])*"|'[^']*'|#.*""")
private val section = Regex("""^\[{1,2}([^\]]+)]{1,2}\s*(?:#.*)?$""")
private val contactKey = Regex("""(?:^|[,{])\s*["']?(?:display[_-]?name|display|name)["']?\s*=\s*$""",
    RegexOption.IGNORE_CASE,
)
private val unicode = Regex("""\\(?:u([a-fA-F0-9]{4})|U([a-fA-F0-9]{8}))""")

private fun File.manifestWords(): List<String> {
    val cast = name == "cast.toml"
    var table = ""
    val words = mutableListOf<String>()
    for (raw in readLines()) {
        val line = raw.trim()
        val header = section.matchEntire(line)
        if (header != null) {
            table = header.groupValues[1].trim('"', '\'').lowercase()
            continue
        }
        val key = line.substringBefore('=').trim().trim('"', '\'').lowercase()
        val identity = (table == "" || table == "title") &&
            key in setOf("id", "name", "title.id", "title.name", "titleid", "title_id")
        val vocab = table.substringBefore('.') == "vocab" || key.startsWith("vocab.") || key == "vocab"
        for (value in quoted.findAll(line)) {
            if (value.value.startsWith('#')) break
            if (line.substring(value.range.last + 1).trimStart().startsWith('=')) continue
            val contact = cast && contactKey.containsMatchIn(line.take(value.range.first))
            if (contact || (!cast && (identity || vocab))) words.add(value.value.unquote())
        }
    }
    return words
}

private fun String.unquote(): String {
    val content = substring(1, length - 1)
    if (startsWith('\'')) return content
    return unicode.replace(content) {
        String(Character.toChars((it.groupValues[1] + it.groupValues[2]).toInt(16)))
    }.replace("\\\"", "\"").replace("\\\\", "\\")
}
