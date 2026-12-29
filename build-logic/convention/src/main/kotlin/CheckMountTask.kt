import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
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

@DisableCachingByDefault(because = "Source verification has no generated output")
abstract class CheckMountTask : DefaultTask() {
    @get:Internal
    abstract val sourceRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val allow: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val wiring: ConfigurableFileCollection

    @TaskAction
    fun verify() {
        val directory = sourceRoot.get().asFile
        val main = sources.files.associate { it.relativeTo(directory).invariantSeparatorsPath to it.readText() }
        val allowed = mountExceptions(allow.get().asFile.readLines())
        val unused = unmountedFiles(main, wiring.files.asSequence().map { it.readText() }, emptySet())
        val unmounted = unused - allowed

        logger.lifecycle("${unmounted.size} main files are named by no other main file (of ${main.size})")
        (allowed - unused.keys).forEach { logger.warn("config/unmounted-allow.txt: $it is in use or gone, take its line out") }
        if (unmounted.isNotEmpty()) {
            throw GradleException(
                unmounted.entries.joinToString("\n") { (path, names) -> "$path (${names.take(4).joinToString()})" },
            )
        }
    }
}

private val mountTools = listOf("testkit/", "ui/testkit/", "benchmark/", "build-logic/")
private const val MOUNT_WORD = """[\p{L}\p{N}_]"""
private const val MOUNT_SPACE = """[\s\p{Z}\u0085\u001C-\u001F]"""
private val mountWords = Regex("$MOUNT_WORD+")

// Keep the planner's scanner semantics: raw words, column-one declarations and file-level references.
private val mountDeclaration =
    Regex(
        """^(?:@[\p{L}\p{N}_.]+(?:\([^)]*\))?$MOUNT_SPACE*)*""" +
            """((?:(?:public|internal|private|data|sealed|value|enum|abstract|open|inline|suspend|const|actual|""" +
            """expect|annotation|fun)$MOUNT_SPACE+)*)""" +
            """(?:fun|class|object|interface|val|var|typealias)$MOUNT_SPACE+(?:<[^>]+>$MOUNT_SPACE*)?""" +
            """(?:[\p{L}\p{N}_ .<>?,]+\.)?($MOUNT_WORD+)""",
        setOf(RegexOption.MULTILINE, RegexOption.UNIX_LINES),
    )

internal fun mountExceptions(lines: List<String>): Set<String> =
    lines
        .mapIndexedNotNull { index, line ->
            if (line.isBlank()) return@mapIndexedNotNull null
            val path = line.substringBefore(' ')
            if (path.isEmpty() || line.substringAfter(' ', "").isBlank()) {
                throw GradleException("config/unmounted-allow.txt:${index + 1}: expected a path followed by a reason")
            }
            path
        }.toSet()

internal fun unmountedFiles(
    sources: Map<String, String>,
    wiring: Sequence<String>,
    allowed: Set<String>,
): Map<String, List<String>> {
    val referenced = wiring.flatMap { mountWords.findAll(it).map { match -> match.value } }.toMutableSet()
    val seen = mutableSetOf<String>()
    for (text in sources.values) {
        for (name in mountWords.findAll(text).map { it.value }.distinct()) {
            if (!seen.add(name)) referenced.add(name)
        }
    }

    val unmounted = sortedMapOf<String, List<String>>()
    for ((path, text) in sources) {
        if (path in allowed || mountTools.any { path.startsWith(it) }) continue
        val source = text.replace("\r\n", "\n").replace('\r', '\n')
        val names =
            mountDeclaration
                .findAll(source)
                .filter { "private" !in it.groupValues[1] }
                .map { it.groupValues[2] }
                .toList()
        if (names.isNotEmpty() && names.none(referenced::contains)) unmounted[path] = names
    }
    return unmounted
}
