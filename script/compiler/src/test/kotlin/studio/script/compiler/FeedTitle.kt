package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.assertNotNull

/** One evening: the script below its headline, what stands in its binding file, and its [day] in March if it is not the next one. */
internal class Evening(
    val script: String,
    val rows: String = "",
    val day: Int? = null,
)

/** A small invented title with a feed, an app for broadcasts and a chat, read from its files like a real one. */
internal class FeedTitle(
    private vararg val evenings: Evening,
    private val files: Map<String, String> = emptyMap(),
    /** The kind of the app Noticeboard. With any other one the title has no feed. */
    private val board: String = "social",
    /** The language of the script, and of the words that the phone brings itself. */
    private val locale: String = "en",
) {
    val season: CheckedSeason by lazy { read { checkSeason(it, it.manifest.seasons.single()) } }

    /** Its files are on the disk only as long as [use] runs. */
    fun <T> read(use: (TitleSource) -> T): T {
        val root = createTempDirectory("feed-title")
        return try {
            write(root)
            val read = ManifestReader.read(root)
            use(assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString()))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** What the writer reads, behind the file and the line his editor jumps to. */
    val faults: List<String> by lazy {
        season.problems.filter { it.severity == Severity.ERROR }.map { "${it.ref?.file}:${it.ref?.line} ${it.message}" }
    }

    /** What he should look at. Nothing waits for it. */
    val hints: List<String> by lazy {
        season.problems
            .filter { it.severity == Severity.WARNING && it.code == ProblemCode.BIND_STREAM_CUE }
            .map { "${it.ref?.file}:${it.ref?.line} ${it.message}" }
    }

    /** The instruction that came from a line of the script. */
    fun pc(
        line: Int,
        episode: Int = 1,
    ): Int =
        season.episodes[episode.dec()]
            .sources.refs
            .indexOfLast { it.line == line }

    private fun write(root: Path) {
        val folder = root.resolve("seasons/s1").createDirectories()
        val numbers = evenings.indices.map(Int::inc)
        val list = numbers.joinToString { "{id=\"e$it\", number=$it, file=\"e$it.story\", name=\"Part $it\"}" }
        root.resolve("title.toml").writeText(
            "${HEAD.replace("\"en\"", "\"$locale\"")}\nepisodes = [$list]\n${APPS.replace("social", board)}",
        )
        root.resolve("cast.toml").writeText(CAST)
        evenings.forEachIndexed { index, evening ->
            val number = index.inc()
            val day = evening.day ?: (index + FIRST_DAY)
            val head = "= EP $number | Part $number | $day Mar 2031 | An invented evening."
            val script = evening.script.trimIndent().trim()
            folder
                .resolve(
                    "e$number.story",
                ).writeText("$head\n$script\n! The screen goes dark.\n")
            folder.resolve("e$number.bind.toml").writeText(evening.rows)
        }
        files.forEach { (name, text) -> root.resolve(name).apply { parent.createDirectories() }.writeText(text) }
    }

    companion object {
        /** The page is what a writer copies from, so its example is read here word for word. */
        fun example(page: String): String =
            Fixtures.read("docs/bindings/$page.md").substringAfter("```toml\n").substringBefore("```")

        private const val FIRST_DAY = 7
        private const val HEAD = """id = "feed"
name = "Feed"
version = 1
engineApi = 1
locale = "en"
blurb = "An invented title for the tests of the feed."
[[seasons]]
id = "s1"
name = "One""""
        private const val APPS = """
[vocab]
appNames = ["Noticeboard"]
[[apps]]
id = "chat"
kind = "chat"
label = "Talk"
[[apps]]
id = "board"
kind = "social"
label = "Noticeboard"
[[apps]]
id = "beam"
kind = "stream"
label = "Beam"
[[apps]]
id = "files"
kind = "files"
label = "Papers"
[[eventPatterns]]
kind = "msg.edited"
pattern = '^(?<who>.+) changed it to "(?<text>.*)"$'
[[eventPatterns]]
kind = "app.notice"
pattern = '^(?<app>Beam) · (?<text>Bruno is live.*)$'
[phone]
owner = "Orla"
"""
        private const val CAST = """
[[contacts]]
id = "orla"
name = "Orla"
aliases = ["ME"]
kind = "ME"
[[contacts]]
id = "ines"
name = "Ines Holm"
aliases = ["Ines"]
[[contacts]]
id = "bruno"
name = "Bruno"
[[threads]]
id = "page"
written = "Noticeboard · Ines"
title = "Late trains"
kind = "APP"
host = "board"
members = ["orla", "ines", "bruno"]
[[threads]]
id = "bruno"
written = "Bruno"
title = "Bruno"
kind = "CHAT"
host = "chat"
members = ["orla", "bruno"]
"""
    }
}
