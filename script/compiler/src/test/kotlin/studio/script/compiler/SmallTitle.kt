package studio.script.compiler

import studio.kernel.Problem
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * A title of four people that a test writes in a few lines: the player Ona, her friend Tove, Rask and Runa.
 * Episodes are the lines after the heading. The first of them stands in line 2 of its file.
 */
@Suppress("MagicNumber")
internal class SmallTitle(
    vararg episodes: String,
) {
    private val root: Path = Files.createTempDirectory("small-title").also { it.toFile().deleteOnExit() }

    init {
        val scripts = root.resolve("seasons/s1").also { Files.createDirectories(it) }
        val entries = (1..episodes.size).joinToString { """{id="e$it", number=$it, file="e$it.story", name="Day"}""" }
        Files.writeString(root.resolve("title.toml"), HEAD.replace("EPISODES", entries))
        Files.writeString(root.resolve("cast.toml"), CAST)
        episodes.forEachIndexed { index, text ->
            val number = index + 1
            val head = "= EP $number | Day | $number Mar 2031 | Somebody looks for the key that was under the pot."
            val body = text.trimIndent()
            Files.writeString(scripts.resolve("e$number.story"), "$head\n$body\n! Done\n")
        }
    }

    val source: TitleSource by lazy { assertNotNull(ManifestReader.read(root).getOrNull(), "manifest") }

    val season: SeasonTree by lazy {
        val tree = bindSeason(source, source.manifest.seasons.single(), strict = false)
        assertEquals(emptyList(), tree.problems.filter { it.severity == studio.kernel.Severity.ERROR })
        tree
    }

    val episodes: List<LoweredEpisode> by lazy {
        season.episodes.map {
            val lowered = Lowering.lower(source, season, it)
            assertNotNull(lowered.getOrNull(), lowered.problemsOrEmpty().toString())
        }
    }

    /** The whole season with files of `book/` beside it, checked as `studioc check` does it. */
    fun with(vararg books: Pair<String, String>): CheckedSeason {
        val folder = Files.createDirectories(root.resolve("book"))
        for ((name, text) in books) Files.writeString(folder.resolve("$name.toml"), text.trimIndent())
        val title = assertNotNull(ManifestReader.read(root).getOrNull(), "manifest")
        return checkSeason(title, title.manifest.seasons.single())
    }

    /** Writes `eN.bind.toml` before [source] is first asked for. */
    fun bind(
        episode: Int,
        text: String,
    ): SmallTitle = apply { Files.writeString(root.resolve("seasons/s1/e$episode.bind.toml"), text.trimIndent()) }

    /** Takes an app from the phone, before [source] is first asked for. */
    fun without(app: String): SmallTitle =
        apply {
            val file = root.resolve("title.toml")
            val parts = Files.readString(file).split("[[apps]]\n")
            Files.writeString(file, parts.filterNot { it.startsWith("id = \"$app\"") }.joinToString("[[apps]]\n"))
        }

    private companion object {
        val HEAD =
            """
            id = "small"
            name = "Small"
            version = 1
            engineApi = 1
            locale = "en"
            blurb = "A made-up title for tests."
            [[seasons]]
            id = "s1"
            name = "One"
            episodes = [EPISODES]
            [vocab]
            me = "ME"
            tools = { SEND="channel" }
            [[apps]]
            id = "evidence"
            kind = "evidence"
            label = "Evidence"
            [[apps]]
            id = "chat"
            kind = "chat"
            label = "Chat"
            [[apps]]
            id = "messages"
            kind = "messages"
            label = "Messages"
            """.trimIndent()

        private fun person(
            name: String,
            kind: String = "PERSON",
        ) = "[[contacts]]\nid = \"${name.lowercase()}\"\nname = \"$name\"\nkind = \"$kind\"\n"

        private fun thread(
            id: String,
            written: String,
            kind: String,
            vararg members: String,
        ) = "[[threads]]\nid = \"$id\"\nwritten = \"$written\"\ntitle = \"${written.substringAfter(
            "· ",
        )}\"\nkind = \"$kind\"\n" +
            "host = \"${if (kind == "SMS") "messages" else "chat"}\"\nmembers = [${members.joinToString {
                "\"$it\""
            }}]\n"

        val CAST =
            person("Ona", "ME") + person("Tove") + person("Rask") + person("Runa") +
                thread("tove", "Tove", "CHAT", "ona", "tove") +
                thread("rask", "Rask", "CHAT", "ona", "rask") +
                thread("runa", "Runa", "CHAT", "ona", "runa") +
                thread("sms-tove", "SMS · Tove", "SMS", "ona", "tove") +
                thread("yard", "GROUP · Yard", "GROUP", "ona", "tove", "rask") +
                thread("old", "ARCHIVE · Old", "ARCHIVE", "ona", "tove")
    }
}

/** The faults of a file of `book/`, in its own order. */
internal fun CheckedSeason.bookFaults(): List<Problem> = problems.filter { it.ref?.file?.startsWith("book/") == true }
