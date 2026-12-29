package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.EpisodeLines
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A small invented title with a feed, a room that goes live and a chat. Each script is the body of one episode. */
internal class FeedFixture(
    vararg scripts: String,
    bindings: Map<Int, String> = emptyMap(),
) {
    val episodes: List<EpisodeLines> =
        titleFolder(scripts.toList(), bindings).let { folder ->
            val source = ManifestReader.read(folder)
            val title = assertNotNull(source.getOrNull(), source.problemsOrEmpty().toString())
            val tree =
                studio.script.compiler.bind.Binder
                    .bind(title, storyTree(title))
            assertTrue(tree.problems.isEmpty(), tree.problems.toString())
            tree.episodes.map { episode ->
                val lowered = Lowering.lower(title, tree, episode)
                val value = assertNotNull(lowered.getOrNull(), lowered.problemsOrEmpty().toString())
                EpisodeLines(title, Anchors(tree, episode), value)
            }
        }

    val first: EpisodeLines get() = episodes.first()

    companion object {
        /** Blocks as the binding file hands them over. A key outside [keys] fails like it does there. */
        fun blocks(
            toml: String,
            keys: Map<String, Set<String>>,
        ): (String) -> List<BindingBlock> {
            val path = Files.createTempFile("feed", ".bind.toml")
            Files.writeString(path, toml)
            val read = TomlSource.read(path)
            Files.delete(path)
            val source = assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
            source.data.forEach { (kind, rows) -> check(kind, rows as JsonArray, keys) }
            return { kind ->
                (source.data[kind] as? JsonArray).orEmpty().mapIndexed { index, row ->
                    BindingBlock(row as JsonObject, SourceRef("e1.bind.toml", source.line("$kind[$index]")))
                }
            }
        }

        private fun check(
            kind: String,
            rows: JsonArray,
            keys: Map<String, Set<String>>,
        ) {
            for (row in rows.filterIsInstance<JsonObject>()) {
                assertTrue(kind in keys && keys.getValue(kind).containsAll(row.keys), "$kind has unknown ${row.keys}")
                row.forEach { (key, value) -> if (value is JsonArray) check("$kind.$key", value, keys) }
            }
        }

        private fun titleFolder(
            scripts: List<String>,
            bindings: Map<Int, String>,
        ): Path {
            val folder = Files.createTempDirectory("feed-title")
            val season = Files.createDirectories(folder.resolve("seasons/s1"))
            val numbers = scripts.indices.map { it.inc() }
            val list = numbers.joinToString { "{id=\"e$it\", number=$it, file=\"e$it.story\", name=\"Part $it\"}" }
            Files.writeString(folder.resolve("title.toml"), "$HEAD\nepisodes = [$list]\n$TITLE")
            Files.writeString(folder.resolve("cast.toml"), CAST)
            scripts.forEachIndexed { index, script ->
                val number = index.inc()
                val head = "= EP $number | Part $number | ${number.plus(FIRST_DAY)} Mar 2031 | An invented evening."
                val body = "${script.trimIndent().trim()}\n! The screen goes dark."
                Files.writeString(season.resolve("e$number.story"), "$head\n$body\n")
                bindings[number]?.let { Files.writeString(season.resolve("e$number.bind.toml"), it) }
            }
            folder.toFile().deleteOnExit()
            return folder
        }

        private const val FIRST_DAY = 6
        private const val HEAD = """id = "feed"
name = "Feed"
version = 1
engineApi = 1
locale = "en"
blurb = "An invented title for the tests of the feed."
[[seasons]]
id = "s1"
name = "One""""
        private const val TITLE = """
[vocab]
appNames = ["Noticeboard"]
[[apps]]
id = "chat"
kind = "chat"
label = "Talk"
[[apps]]
id = "messages"
kind = "messages"
label = "Letters"
[[apps]]
id = "board"
kind = "social"
label = "Noticeboard"
[[apps]]
id = "beam"
kind = "stream"
label = "Beam"
[[eventPatterns]]
kind = "msg.edited"
pattern = '^(?<who>.+) changed it to "(?<text>.*)"$'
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
title = "Ines"
kind = "APP"
host = "board"
members = ["orla", "ines", "bruno"]
[[threads]]
id = "noticeboard"
written = "Noticeboard"
title = "Noticeboard"
kind = "APP"
host = "board"
members = ["orla", "ines"]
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
