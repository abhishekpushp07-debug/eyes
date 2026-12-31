package studio.script.compiler.emit

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.FilmText
import studio.script.compiler.FilmTitle
import studio.script.compiler.RoundRelease
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Everything the evening names lies in its folder with a licence, and still the player would find nothing there. */
@Suppress("MagicNumber") // Episodes count from one.
internal class GreenForNothingTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        check(fixtures.resolve("mini").toFile().copyRecursively(copy.toFile(), true))
        for (name in listOf("return-gate", "return-slip")) copy.picture("e1", name)
        copy
    }

    /** `Social.film` finds a reel by its row alone. Without one the page is a poster with words. */
    @Test
    fun aReelWithoutItsRowNeverRuns() {
        reel()
        asksForItsRow("counter")
    }

    /** The page asks every evening of the season so far, so a film that he has seen in a chat needs no second row. */
    @Test
    fun aReelPlaysTheFilmOfAnEveningBeforeIt() {
        reel()
        val row =
            "[[film]]\nid = \"counter\"\nsize = { frames = 150, fps = 15 }\nposter = \"counter-still\"\n" +
                "strip = { sheet = \"counter-strip\", columns = 4, rows = 3, count = 12 }\n" +
                "[[art]]\nat = 'message(nell, 00:01, \"[video\")'\nassets = [\"counter\"]"
        evening("e1", "! 00:02", "@ Nell\n00:01 Nell: [video, 0.10] The counter.", row)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val film = Emitter.prepare(source, CompileOptions()).needs.filter { it.kind == "clip" && it.id == "counter" }
        assertTrue(film.isNotEmpty() && film.none { Lack.ROW in it.lacks }, "the list says $film")
    }

    private fun reel() {
        app("board", "social", "Board")
        root.resolve("cast.toml").appendText(
            "\n[[threads]]\nid = \"page\"\nwritten = \"Board · Corner\"\ntitle = \"Corner\"\n" +
                "kind = \"APP\"\nhost = \"board\"\nmembers = [\"ash\", \"nell\"]\n",
        )
        root.film("e2", "counter")
        root.picture("e2", "counter-still")
        secondEvening(
            "@ Board · Corner\n00:09 Nell: The counter.",
            "[[reel]]\nid = \"counter\"\nat = 'message(page, \"The counter\")'\nclip = \"counter\"\n" +
                "poster = \"counter-still\"\nwords = \"Hands count coins.\"",
        )
    }

    /** `SessionState.film` gives a call its clip by the same row. Without one the call is a still. */
    @Test
    fun aFilmedCallWithoutItsRowIsAStill() {
        app("phone", "calls", "Phone")
        val cast = root.resolve("cast.toml")
        cast.writeText(cast.readText().replaceFirst("name = \"Nell\"", "name = \"Nell\"\nfilmed = true"))
        root.film("e2", "nell-waits")
        root.picture("e2", "nell-still")
        val ring = "at = 'event(\"Incoming video\")'"
        secondEvening(
            "* Incoming video call · Nell\n@ CALL · Nell\n00:09 Nell: Can you see me?\n" +
                "* Video call ended · Nell · 0 min 12 sec\n@ Nell\n00:10 Nell: Go home.",
            "[[call]]\n$ring\nstill = \"nell-still\"\nalt = \"Nell at the gate.\"\n" +
                "[[call.piece]]\n$ring\nclip = \"nell-waits\"\nloop = true",
        )
        // No release has the call app yet, so the list has to say it.
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val film = Emitter.prepare(source, CompileOptions()).needs.filter { it.id == "nell-waits" }
        assertTrue(film.any { Lack.ROW in it.lacks }, "the list says $film")
    }

    @Test
    fun aBroadcastWithoutItsRowIsAnEmptyFrame() {
        app("beam", "stream", "Beam")
        root.film("e2", "walk")
        secondEvening(
            "* 00:09 · Beam · Nell is live\n* Nell holds up a key\n* Beam · The broadcast has ended",
            "[[stream]]\napp = \"beam\"\nopen = 'event(\"00:09 · Beam · Nell is live\")'\n" +
                "captions = ['event(\"Nell holds up a key\")']\n" +
                "clip = \"walk\"\nend = 'event(\"Beam · The broadcast has ended\")'",
        )
        asksForItsRow("walk")
    }

    /** What is said on an old day goes into the pack as its words, so a film there is the words of its own tag. */
    @Test
    fun aFilmAndAPictureOfAnOldDay() {
        val day = "01 Mar 2027 Kit:"
        secondEvening("@ ARCHIVE · Returns\n$day [video, 0.10] The hatch.\n$day [photo] The key.")
        val built = release(2)
        val pack = built.getOrNull()?.resolve("title.pack")?.let(Files::readAllBytes)
        val seeds = pack?.let { TitlePack.decode(it).getOrNull() }?.seeds
        val shown =
            seeds
                ?.entries
                .orEmpty()
                .map { it.text }
                .filter { '[' in it }
        val said = built.errors()
        val held = said.any { "video" in it || "photo" in it }
        assertTrue(held || shown.isEmpty(), "he reads $shown, and the release says $said")
    }

    /** Only a line of its own is read for tags. In what somebody says to an answer the brackets stay words. */
    @Test
    fun aFilmAndAPictureInTheWordsOfAnAnswer() {
        val film = "- [ok] The gate? => Nell: \"[video, 0.10] The gate.\""
        val picture = "- [ok] The key? => Nell: \"[photo] The key.\""
        secondEvening("@ Nell\n? What was there?\n$film\n$picture")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val pack = checkSeason(source, source.manifest.seasons.first()).episodes.last().pack
        val shown = pack.ops.mapNotNull { ((it as? Op.Say)?.body as? Body.Text)?.text }.filter { '[' in it }
        // Any other fault of the release would say nothing about these two.
        val said = release(2).errors().filter { "in its brackets" in it }
        assertEquals(shown.size, said.size, "he reads $shown, and the release says $said")
    }

    /** The second tag of a line begins to count again, so it shows the picture of the first. */
    @Test
    fun aPhotoAndAMovingPictureOfOneLineAreTwoPictures() {
        root.picture("e2", "gate")
        root.picture("e2", "sea")
        val shown = "at = 'message(nell, \"[photo] [video loop]\")'\nassets = [\"gate\", \"sea\"]\nalt = \"The sea.\""
        secondEvening("@ Nell\n00:09 Nell: [photo] [video loop] The sea.", "[[art]]\n$shown")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.first())
        val pack = assertNotNull(Placeholders.resolve(source, season, AssetManifest.collect(source)).getOrNull()).last()
        val pictures =
            pack.header.assetRefs
                .filter { it.op != null && it.kind == "image" }
                .map { it.id }
        val said = release(2).errors()
        val both = pictures == listOf("gate", "sea")
        assertTrue(both || said.isNotEmpty(), "he sees $pictures, and the release says $said")
    }

    /**
     * `LoopMetadata` of the chat takes a WebP whose frames last 1 to 6000 ms in 2,000,000 bytes. Of any other file the
     * bubble says that it is unavailable, and a photo lasts 0 ms.
     */
    @Test
    fun aMovingPictureThatDoesNotMove() {
        root.picture("e2", "sea")
        val shown = "at = 'message(nell, \"[video loop] The sea\")'\nassets = [\"sea\"]\nalt = \"The sea.\""
        secondEvening("@ Nell\n00:09 Nell: [video loop] The sea.", "[[art]]\n$shown")
        val said = release(2).errors()
        assertTrue(said.any { "sea" in it }, "a photo stands for the moving picture, and the release says $said")
    }

    /** A film line opens the first of its films that has a row. Nobody asks for the others, or sees them. */
    @Test
    fun aSecondFilmOfOneLineIsAskedForToo() {
        val both = "assets = [\"gate\"]" to "assets = [\"gate\", \"roof\"]"
        val title = FilmTitle(FilmText.STORY, FilmText.bind()).change(both.first, both.second)
        val shelf = AssetManifest.collect(title.source)
        val packs = assertNotNull(Placeholders.resolve(title.source, title.season(), shelf).getOrNull())
        val good = AssetRecord("CC0", standIn = false)
        val asked = Missing(shelf) { good }.needs(listOf(title.season()), packs).map { it.id }
        assertTrue("roof" in asked || title.faults().isNotEmpty(), "the list knows only $asked")
    }

    /** What no block names is called by its evening and its line, and every season has a first evening. */
    @Test
    fun oneRecordingIsNotTheVoiceOfTwoSeasons() {
        fun evening(words: String) = "17:14 Brae: [voice note, 0.04]\n17:14 Brae: \"$words\"\n"
        val folder = FilmTitle("@ Brae\n${evening("I was here.")}", "").source.titleDir
        val manifest = folder.resolve("title.toml")
        val again = "episodes = [{id=\"l1\", number=1, file=\"e1.story\", name=\"Later\"}]"
        val more = "[[seasons]]\nid = \"s2\"\nname = \"Later\"\n$again"
        manifest.writeText(manifest.readText().replace("[vocab]", "$more\n[vocab]"))
        val second = Files.createDirectories(folder.resolve("seasons/s2")).resolve("e1.story")
        val first = folder.resolve("seasons/s1/e1.story").readText()
        second.writeText(first.replace("I was here.", "I was never here."))
        val source = assertNotNull(ManifestReader.read(folder).getOrNull())
        val shelf = AssetManifest(emptyList(), emptySet(), emptyList())
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        val packs = seasons.flatMap { assertNotNull(Placeholders.resolve(source, it, shelf).getOrNull()) }
        val needs = Missing(shelf) { null }.needs(seasons, packs).filter { it.kind == "voice" }
        assertEquals(2, needs.size, "one file answers for both: $needs")
    }

    private fun asksForItsRow(film: String) {
        val said = release(2).errors()
        assertTrue(said.any { "has no [[film]]" in it && film in it }, "the release says only $said")
        assertEquals(emptyList(), release(1).errors())
    }

    private fun app(
        id: String,
        kind: String,
        label: String,
    ) = root.resolve("title.toml").run {
        writeText(readText().replace("\"Recorder\"]", "\"Recorder\", \"$label\"]"))
        val row = "[[apps]]\nid = \"$id\"\nkind = \"$kind\"\nlabel = \"$label\"\n"
        writeText(readText().replaceFirst("[[apps]]", "$row[[apps]]"))
    }

    private fun Path.picture(
        episode: String,
        name: String,
    ) {
        val folder = Files.createDirectories(resolve("assets/img/$episode"))
        Files.copy(fixtures.resolve("box/box-back.webp"), folder.resolve("$name.webp"))
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\n")
    }

    private fun Path.film(
        episode: String,
        name: String,
    ) {
        val folder = Files.createDirectories(resolve("assets/clip/$episode"))
        Files.write(folder.resolve("$name.mp4"), FilmTitle.film("plain.mp4"))
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\n")
    }

    private fun secondEvening(
        lines: String,
        bound: String = "",
    ) = evening("e2", "! 00:10", lines, bound)

    private fun evening(
        episode: String,
        before: String,
        lines: String,
        bound: String,
    ) {
        val script = root.resolve("seasons/s1/$episode.story")
        check(before in script.readText())
        script.writeText(script.readText().replaceFirst(before, "$lines\n$before"))
        root.resolve("seasons/s1/$episode.bind.toml").appendText("\n$bound\n")
    }

    private fun release(through: Int): Outcome<Path> {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val round = RoundRelease(SeasonId("s1"), through)
        return Emitter.emit(source, temporary.newFolder().toPath(), CompileOptions(release = true, round = round))
    }

    private fun Outcome<Path>.errors(): List<String> =
        problemsOrEmpty().filter { it.severity == Severity.ERROR }.map { it.message }
}
