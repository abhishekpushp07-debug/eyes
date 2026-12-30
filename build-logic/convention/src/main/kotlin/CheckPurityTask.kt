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
            description = "Keep Android, desktop APIs and unseeded randomness out of pure code."
            root.set(project.layout.projectDirectory)
            project.subprojects.filterNot { it.path in pureModules }.forEach { module ->
                androidSources.from(module.fileTree("src").matching { include("**/*.kt", "**/*.kts", "**/*.java") })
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
            problems.addAll(purityViolations(path, file.readText()))
        }
        for (file in androidSources.files) {
            val path = file.relativeTo(root.get().asFile).invariantSeparatorsPath
            problems.addAll(androidEngineViolations(path, file.readText()))
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }
}

internal fun purityViolations(
    path: String,
    source: String,
): List<String> =
    buildList {
        val code = KotlinCode(source).read()
        for (match in forbiddenImport.findAll(code)) {
            val prefix = match.groupValues[1].filterNot(Char::isWhitespace)
            add("$path:${lineAt(code, match)}: forbidden pure-module import $prefix.")
        }
        val shipped = "/src/main/" in path && ownClock.none(path::startsWith)
        if (shipped || path.startsWith("engine/")) {
            for (match in stillRule(code, shipped).findAll(code)) {
                val usage = match.value.filterNot(Char::isWhitespace)
                add("$path:${lineAt(code, match)}: forbidden in deterministic engine: $usage")
            }
        }
    }

private val forbiddenImport = Regex("""\bimport\s+(androidx?|java\s*\.\s*awt|kotlin\s*\.\s*random)\s*\.""")
private val alias = Regex("""\bimport\s+java\.lang\.(System|Thread)\s+as\s+(\w+)""")

// A person starts the command line, a campaign measures itself, and the testkit is a stopwatch.
private val ownClock = listOf("script/cli/", "sim/", "testkit/")

/** What makes two runs differ. In code that ships also by its full name, for then no import gives it away. */
private fun stillRule(code: String, shipped: Boolean): Regex {
    val names = alias.findAll(code).groupBy({ it.groupValues[1] }, { it.groupValues[2] })

    fun type(name: String) = (listOf(name) + names[name].orEmpty()).joinToString("|", "(?:", ")")
    val access = """\s*(?:\.|::)\s*"""
    val clock = """${type("System")}$access(?:currentTimeMillis|nanoTime)"""
    val sleep = """${type("Thread")}${access}sleep"""
    val now = """(?:Instant|LocalDate|LocalTime|LocalDateTime|ZonedDateTime|Clock)$access(?:now|system\w*)"""
    val chance = """(?<!import\s)kotlin\s*\.\s*random|TimeSource\s*\.\s*Monotonic"""
    val more = if (shipped) "|$now|$chance" else ""
    return Regex("""\b(?:$clock|$sleep|java\s*\.\s*util\s*\.\s*Date$more)\b""")
}

private val codeToken = Regex("""//[^\r\n]*|/\*|`[^`\r\n]*`|'(?:\\.|[^'\\\r\n])'|\$*(?:"{3}|")|[{}]""")
private val commentToken = Regex("""/\*|\*/""")
private val quotedToken = Regex("""\\.|\$+\{|"|[\r\n]""")
private val rawToken = Regex("""\$+\{|"{3,}""")

// Mask only literal text and comments. Each template expression can contain another string or lambda.
private class KotlinCode(
    private val source: String,
) {
    private val code = source.toCharArray()
    private var offset = 0

    fun read(): String {
        expression()
        return code.concatToString().replace("`", "")
    }

    private fun expression() {
        var braces = 0
        while (true) {
            val token = next(codeToken) ?: return
            when (token.value.first()) {
                '{' -> {
                    braces++
                }

                '}' -> {
                    if (braces-- == 0) return
                }

                '`' -> {
                    continue
                }

                '"', '$' -> {
                    string(token)
                }

                else -> {
                    if (token.value == "/*") blockComment()
                    mask(token.range.first)
                }
            }
        }
    }

    private fun string(open: MatchResult) {
        val tokens = if (open.value.endsWith("\"\"\"")) rawToken else quotedToken
        val dollars =
            open.value
                .takeWhile { it == '$' }
                .length
                .coerceAtLeast(1)
        var start = open.range.first
        while (true) {
            val part = next(tokens) ?: break
            if (part.value.first() == '\\') continue
            if (part.value.last() != '{') break
            if (part.value.length > dollars) {
                mask(start)
                expression()
                start = offset - 1
            }
        }
        mask(start)
    }

    private fun blockComment() {
        var depth = 1
        while (depth > 0) {
            val marker = next(commentToken) ?: return
            depth += if (marker.value == "/*") 1 else -1
        }
    }

    private fun next(tokens: Regex): MatchResult? {
        val token = tokens.find(source, offset)
        offset = token?.range?.last?.plus(1) ?: source.length
        return token
    }

    private fun mask(start: Int) {
        for (index in start until offset) {
            if (code[index] != '\n') code[index] = ' '
        }
    }
}

private fun lineAt(
    text: String,
    match: MatchResult,
): Int = text.take(match.range.first).count { it == '\n' } + 1

// Freeze the Android side of API v1. Debug replay tools must not expand the shipping surface.
private val engineName = Regex("""\bstudio\s*\.\s*engine\s*\.\s*(vm|world)\s*\.\s*(\w+|\*)""")
private val packKey = setOf("world.EpisodeKey")
private val replay = packKey + setOf("vm.Block", "vm.Input", "vm.Step", "vm.Vm", "vm.WorldHash", "world.World")

// The four apps of Book 3 submit inputs and draw revealed rows. Their tests may replay an episode.
private val book3Screen = setOf("vm.Input", "world.EpisodeKey", "world.Item", "world.PlayerPin")
private val book3Replay =
    replay + book3Screen + setOf("vm.Emit", "vm.Journal", "vm.ReplayResult", "vm.Replayer", "world.Carry")
private val androidNames =
    mapOf(
        // Only revealed rows and verified media reach the phone. Raw replay stays in test fixtures.
        "apps/chat/src/main" to
            setOf(
                "vm.Emit",
                "vm.Input",
                "vm.MediaOrigin",
                "world.EpisodeKey",
                "world.Item",
                "world.PlayerPin",
                "world.World",
            ),
        "apps/chat/src/test" to
            setOf(
                "vm.Block",
                "vm.Emit",
                "vm.Input",
                "vm.Journal",
                "vm.ReplayResult",
                "vm.Replayer",
                "vm.Step",
                "vm.Vm",
                // The independent E1 test compares the mounted outcome to the replay digest.
                "vm.WorldHash",
                "world.Carry",
                "world.EpisodeKey",
                "world.Inventory",
                "world.Item",
                "world.PlayerPin",
                "world.World",
            ),
        "ui/phone/src/main" to setOf("vm.Input", "world.Ctx", "world.EpisodeKey", "world.Item"),
        "ui/phone/src/test" to
            setOf(
                "vm.Block",
                "vm.Emit",
                "vm.Input",
                "vm.Journal",
                "vm.ReplayResult",
                "vm.Replayer",
                "vm.Vm",
                "vm.WorldHash",
                "world.Ctx",
                "world.EpisodeKey",
                "world.Item",
                "world.World",
            ),
        // Only saved messages and held pin identifiers may produce a proof selection.
        "apps/evidence/src/main" to setOf("vm.Input", "world.Item", "world.PlayerPin"),
        // Proof fixtures replay grants and compare the resulting visible inventory.
        "apps/evidence/src/test" to
            setOf(
                "vm.Block",
                "vm.Emit",
                "vm.Input",
                "vm.Vm",
                "world.AttemptState",
                "world.Item",
                "world.PlayerPin",
                "world.World",
            ),
        // Files can submit selections and display only the revealed archive rows.
        "apps/files/src/main" to setOf("vm.Input", "world.Item"),
        // File binding tests check the exact selected input.
        "apps/files/src/test" to setOf("vm.Input"),
        // A visible notebook page signs once and belongs to a single episode.
        "apps/ledger/src/main" to setOf("vm.Input", "world.EpisodeKey"),
        // Only the notebook test replays two prior episodes to verify the signed page and its inline choice.
        "apps/ledger/src/test" to
            setOf(
                "vm.Block",
                "vm.Emit",
                "vm.Input",
                "vm.Step",
                "vm.Vm",
                "world.Carry",
                "world.EpisodeKey",
                "world.World",
            ),
        "apps/calls/src/main" to book3Screen,
        "apps/calls/src/test" to book3Replay,
        "apps/photos/src/main" to book3Screen,
        "apps/photos/src/test" to book3Replay,
        "apps/social/src/main" to book3Screen,
        "apps/social/src/test" to book3Replay,
        "apps/casefile/src/main" to book3Screen,
        "apps/casefile/src/test" to book3Replay,
        // The benchmark scrolls synthetic revealed rows only.
        "surfaces/src/benchmark" to setOf("world.Item"),
        // Tools submit an input against a visible context and its revealed items.
        "surfaces/src/main" to setOf("vm.Input", "world.Ctx", "world.Item"),
        // End-to-end tests compare the visible route with the journal, world and replay digest.
        "surfaces/src/test" to
            setOf(
                "vm.Block",
                "vm.Emit",
                "vm.Input",
                "vm.Journal",
                "vm.ReplayResult",
                "vm.Replayer",
                "vm.Step",
                "vm.Vm",
                "vm.WorldHash",
                "world.CardKey",
                "world.Carry",
                "world.EpisodeKey",
                "world.Item",
                "world.World",
            ),
        "surfaces/src/testDebug" to setOf("vm.Input"),
        "platform/src/main" to packKey,
        "platform/src/test" to packKey,
        "app/src/main" to packKey,
        "app/src/hubTest" to packKey,
        // The robot of the debug build prints the hash of the save, and a save holds the season.
        "app/src/debug" to replay + setOf("vm.Replayer", "vm.ReplayResult", "world.Carry", "world.SeasonState"),
        "app/src/test" to
            replay + setOf("vm.Emit", "world.Item", "world.CardKey", "world.AttemptState") +
            setOf("vm.Journal", "world.Carry", "world.EpisodeResult", "world.SeasonState", "world.Stats") +
            // The walk through the real screens plays the save again and holds both against each other.
            setOf("vm.Replayer", "vm.ReplayResult", "vm.declared"),
        "app/src/testDebug" to packKey + setOf("vm.Vm", "world.World", "world.Status"),
    )

internal fun androidEngineViolations(
    path: String,
    source: String,
): List<String> {
    val code = KotlinCode(source).read()
    val scope = path.substringBefore("/src/") + "/src/" + path.substringAfter("/src/").substringBefore('/')
    val allowed = androidNames[scope].orEmpty()
    return engineName
        .findAll(code)
        .mapNotNull { match ->
            val name = match.groupValues[1] + "." + match.groupValues[2]
            if (name in allowed) {
                null
            } else {
                "$path:${lineAt(code, match)}: engine API v1 does not allow studio.engine.$name"
            }
        }.toList()
}
