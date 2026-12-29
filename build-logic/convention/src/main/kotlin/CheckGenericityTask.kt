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
            grammar.set(root.file("config/genericity/hinglish.txt"))
            manifests.from(project.fileTree("titles").matching {
                include("*/title.toml", "*/cast.toml")
            })
            project.studioModules().forEach { module ->
                sources.from(module.fileTree("src").matching {
                    include(
                        "main/**", "**/*.kt", "**/*.kts", "**/res/**", "**/resources/**", "**/assets/**",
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

    /** Said words of a title that the interface needs too. They pass in the word files and nowhere else. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val grammar: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val manifests: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val forbidden = forbiddenTitleWords(seed.get().asFile, allow.get().asFile, manifests.files)
        logger.lifecycle("checkGenericity: ${forbidden.size} forbidden words")
        if (forbidden.isEmpty()) return
        val words = forbiddenPattern(forbidden)
        val said = explainedWords(grammar.get().asFile)
        val spoken = forbidden - forbiddenTitleWords(seed.get().asFile, allow.get().asFile, manifests.files, said)
        val problems = sortedSetOf<String>()
        for (file in sources.files) {
            val path = file.relativeTo(root.get().asFile).invariantSeparatorsPath
            if (file.inputStream().use { it.readNBytes(4096).contains(0) }) continue
            val kotlin = file.extension == "kt" || file.extension == "kts"
            val passing = if (wordFile.matches(path)) spoken else emptySet()
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    // Treat Kotlin escapes as separators so a newline cannot hide or create a match.
                    val text = if (kotlin) escapedSpace.replace(line, " ") else line
                    words.findAll(text).filterNot { it.value.lowercase() in passing }.forEach {
                        problems.add("$path:${index + 1}: forbidden title word '${it.value}'")
                    }
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }
}

private val escapedSpace = Regex("""\\[nrt]""")
private val wordFile = Regex("""script/model/src/main/kotlin/studio/script/model/words/P[^/]*Words\.kt""")

internal fun forbiddenPattern(forbidden: Set<String>): Regex {
    val alternatives = forbidden.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    return Regex("""(?<![\p{L}\p{M}\p{N}_])(?:$alternatives)(?![\p{L}\p{M}\p{N}_])""", RegexOption.IGNORE_CASE)
}

internal fun explainedWords(list: File): Set<String> =
    list.readLines().mapIndexedNotNull { index, raw ->
        val word = raw.substringBefore('#').trim()
        if (word.isBlank()) return@mapIndexedNotNull null
        require(raw.substringAfter('#', "").isNotBlank()) { "${list.name}:${index + 1}: use word # reason" }
        word.lowercase()
    }.toSet()

/** [said] stays out where a title lists it as a said word. The same word as a name or a tool is still forbidden. */
internal fun forbiddenTitleWords(
    seed: File,
    allow: File,
    manifests: Set<File>,
    said: Set<String> = emptySet(),
): Set<String> {
    val floor = seed.readLines().map { it.substringBefore('#') }
    val values = floor + manifests.flatMap { it.manifestWords(said) }
    return values.map { it.trim().lowercase() }.filter(String::isNotBlank).toSet() - explainedWords(allow)
}

// A small field scanner, independent of the compiler. The enclosing key is inherited
// by array elements (including across lines) and by fields inside inline tables.
private val token = Regex(""""(?:\\.|[^"\\])*"|'[^']*'|#.*|[A-Za-z0-9_-]+|[.,=\[\]{}]""")
private val titleKeys = setOf("id", "name", "title.id", "title.name", "titleid", "title_id")
private val contactKeys = setOf("display_name", "display-name", "displayname", "display", "name")

private fun File.manifestWords(said: Set<String>): List<String> {
    val cast = name == "cast.toml"
    val words = mutableListOf<String>()
    val parents = ArrayDeque<String>()
    var table = ""
    for (line in readLines()) {
        val parts = token.findAll(line).map { it.value }.takeWhile { !it.startsWith('#') }.toList()
        if (parents.isEmpty() && parts.firstOrNull() == "[") {
            table = parts.filterNot { it == "[" || it == "]" }.joinToString("") { it.unquote() }.lowercase()
            continue
        }
        var field = parents.lastOrNull() ?: table
        for ((i, part) in parts.withIndex()) {
            when {
                part == "[" || part == "{" -> parents.addLast(field)
                part == "]" || part == "}" -> parents.removeLastOrNull()
                part == "," -> field = parents.lastOrNull() ?: table
                parts.getOrNull(i + 1) == "=" || parts.getOrNull(i + 1) == "." -> {
                    val key = part.unquote()
                    // Tool keywords are writer-facing text as well as table keys.
                    if (!cast && field == "vocab.tools") words.add(key)
                    field = if (field.isEmpty()) key.lowercase() else "$field.${key.lowercase()}"
                }
                part.startsWith('"') || part.startsWith('\'') -> {
                    val value = part.unquote()
                    when {
                        cast && field.removePrefix("contacts.") in contactKeys -> firstName(value)?.let(words::add)
                        field == "vocab.saidwords" && value.trim().lowercase() in said -> Unit
                        !cast && (field in titleKeys || field.startsWith("vocab.") || field == "apps.label") ->
                            words.add(value)
                    }
                }
            }
        }
    }
    return words
}

private val givenName = Regex(
    """^\s*(?:(?:Mr|Mrs|Ms|Dr|Prof|Insp|Sister|Rev|Capt)\.?\s+)*([\p{L}\p{M}]+(?:['’\-][\p{L}\p{M}]+)*)""",
    RegexOption.IGNORE_CASE,
)

private fun firstName(value: String): String? =
    givenName.find(value)?.groupValues?.get(1)?.takeIf { it.codePoints().filter(Character::isLetter).count() > 3 }

private val unicode = Regex("""\\(?:u([a-fA-F0-9]{4})|U([a-fA-F0-9]{8}))""")

private fun String.unquote(): String {
    if (startsWith('\'')) return substring(1, length - 1)
    if (!startsWith('"')) return this
    return unicode.replace(substring(1, length - 1)) {
        String(Character.toChars((it.groupValues[1] + it.groupValues[2]).toInt(16)))
    }.replace("\\\"", "\"").replace("\\\\", "\\")
}
