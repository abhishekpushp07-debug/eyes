package studio.script.cli.round

import studio.panel.round.StandIn
import studio.script.cli.EpisodeFile
import studio.script.cli.TitleFolder
import studio.script.cli.releasedThrough
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.io.path.appendText
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Episodes count from one.
class RoundStandInsTest {
    private val title = Files.createTempDirectory("round-title-")

    private val names = setOf("wall", "lobby", "attic", "return-slip", "cellar")

    /**
     * The practice title. Its wallpaper is a stand-in that somebody sends as a photo in the second episode, and two
     * pictures of bindings have no file: `return-slip` in the first episode, `cellar` in the second. The view out of a
     * place is called `lobby` like a photo that has no file either.
     */
    private fun standIns(through: String): List<StandIn> {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        mini.toFile().copyRecursively(title.toFile(), overwrite = true)
        picture("box-back", "wall")
        picture("box-front", "attic")
        picture("box-front", "lobby", folder = "place")
        change("title.toml", "[phone]", "[phone]\nwallpaper = \"wall\"")
        photos("e1", "23:50 Nell", "lobby")
        photos("e2", "00:05 Nell", "wall", "attic")
        bind("e2", "pin(P04)", "cellar")
        val read = ManifestReader.read(title)
        val source = assertNotNull(read.getOrNull(), "${read.problemsOrEmpty()}")
        val emitted = Emitter.emit(source, Files.createTempDirectory("round-build-"))
        val folder = TitleFolder.read(assertNotNull(emitted.getOrNull(), "${emitted.problemsOrEmpty()}"))
        val needs = assertNotNull(Emitter.needs(source).getOrNull())
        val files = AssetManifest.collect(source).files
        return folder.releasedThrough(through).standIns(EpisodeFile.all(folder), needs, files)
    }

    private fun picture(
        from: String,
        name: String,
        folder: String = "img/e2",
    ) {
        val folder = Files.createDirectories(title.resolve("assets/$folder"))
        folder.resolve("$name.webp").writeBytes(title.resolve("assets/models/$from.webp").readBytes())
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\nstand_in = true\n")
    }

    private fun photos(
        episode: String,
        after: String,
        vararg names: String,
    ) {
        val file = "seasons/s1/$episode.story"
        val line =
            title
                .resolve(file)
                .readText()
                .lines()
                .first { it.startsWith(after) }
        change(file, "$line\n", "$line\n" + names.joinToString("") { "$after: [photo] The $it\n" })
        for (name in names) bind(episode, "message(nell,\"[photo] The $name\")", name)
    }

    private fun bind(
        episode: String,
        at: String,
        name: String,
    ) = title
        .resolve("seasons/s1/$episode.bind.toml")
        .appendText("\n[[art]]\nat = '$at'\nassets = [\"$name\"]\n")

    private fun change(
        file: String,
        old: String,
        new: String,
    ) {
        val path = title.resolve(file)
        val text = path.readText()
        assertTrue(old in text, "$file has no $old")
        path.writeText(text.replaceFirst(old, new))
    }

    @Test
    fun theBuildSaysWhereAThingBelongs() {
        val all = standIns("s1/e01").filter { it.asset in names }
        val places = mapOf("wall" to 0, "lobby" to 1, "return-slip" to 1, "attic" to 2, "cellar" to 2)
        assertEquals(places, all.associate { it.asset to it.episode })
        assertEquals(
            setOf("wall", "attic"),
            all
                .filter {
                    it.digest != null
                }.map { it.asset }
                .toSet(),
            "nobody says yes to another file",
        )
    }
}
