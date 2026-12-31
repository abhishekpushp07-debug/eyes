package studio.script.cli.round

import studio.script.cli.everything
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Whose phone he will hold, and what it looks like, nobody finds in a build before the evening on which he takes it up. */
class LaterPhoneTest {
    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")
    private val picture = fixtures.resolve("box/box-front.webp")

    /** Ivy writes to him on the first evening. In the second he holds her phone. */
    private val title: Path =
        Files.createTempDirectory("round-title-").also { copy ->
            check(fixtures.resolve("three").toFile().copyRecursively(copy.toFile(), overwrite = true))
            val profile = "[phone.profile]\ncarrier = \"Pond Line\"\nwallpaper = \"pond-night\"\n"
            val phone = "\n[[phone]]\nid = \"ivy\"\nowner = \"ivy\"\nfolders = [\"bag\"]\n$profile"
            copy.resolve("book/phones.toml").appendText(phone)
            copy.resolve("title.toml").appendText(FILES)
            copy.resolve("files.toml").writeText(PAPERS)
            copy.resolve("seasons/s1/e1.bind.toml").appendText(MAP)
            Files.copy(picture, Files.createDirectories(copy.resolve("assets/img/e2")).resolve("pond-night.webp"))
            copy.resolve("cast.toml").run {
                writeText(
                    readText().replaceFirst("[[threads]]", "[[contacts]]\nid = \"ivy\"\nname = \"Ivy\"\n\n[[threads]]"),
                )
            }
            val first = copy.resolve("seasons/s1/e1.story")
            val greeting = "@ Ivy\n09:00 Ivy: Good morning.\n@ GROUP"
            first.writeText(first.readText().replaceFirst("@ GROUP", greeting))
            val second = copy.resolve("seasons/s1/e2.story")
            second.writeText(second.readText().replaceFirst("! 06:40", "$TURN! 06:40"))
        }

    /** The words of her map stand in the first evening. That there is a folder with it on her phone is told nowhere yet. */
    private val traces =
        listOf(String(picture.readBytes(), Charsets.ISO_8859_1), "pond-night", "Bag of hers", "Map of it", "Pond Line")

    private fun found(through: String): List<String> {
        val build =
            RoundTitle
                .of(title, through)
                .released.folder
                .everything()
        return traces.filter { it in build }
    }

    @Test
    fun beforeItsEveningNothingOfItIsInTheBuild() {
        assertEquals(emptyList(), found("s1/e1").map { it.take(traces.last().length) })
        assertEquals(traces, found("s1/e2"))
    }

    /** She may write anything on the first evening, also what is by chance the id of a chat on her phone. */
    @Test
    fun aWordInAMessageBringsNothingOfHerPhone() {
        change("seasons/s1/e1.story", "Good morning.", "Look at ivy-kit")
        assertEquals(emptyList(), found("s1/e1").map { it.take(traces.last().length) })
        assertEquals(traces, found("s1/e2"))
    }

    /**
     * The line of the photo may say the first evening. It lies on a phone that he holds in the second, so nobody sees it sooner,
     * and until then neither the picture nor a word of it is in a build.
     */
    @Test
    fun aPhotoOnHerPhoneWaitsForThatPhone() {
        val shot = fixtures.resolve("box/box-back.webp")
        Files.copy(shot, title.resolve("assets/img/e2/reeds-shot.webp"))
        val traces =
            mapOf(
                "the picture" to String(shot.readBytes(), Charsets.ISO_8859_1),
                "its name" to "reeds-shot",
                "its line in Files" to "Reeds at dawn",
            )
        for (gate in listOf(
            "\"always\"",
            "\"P01\"",
            "{ episode = 1, anchor = 'message(ash-kit, \"Did you lock\")' }",
        )) {
            title.resolve("files.toml").writeText("$PAPERS\n$PHOTO\nvisibleFrom = $gate\n")
            for ((through, lies) in listOf("s1/e1" to emptySet(), "s1/e2" to traces.keys)) {
                val build =
                    RoundTitle
                        .of(title, through)
                        .released.folder
                        .everything()
                assertEquals(lies, traces.filterValues { it in build }.keys, "$through $gate")
            }
        }
    }

    /** The words of her map stand in the pack of the first evening, and the writer reads where they belong. */
    @Test
    fun theWordsOfHerPaperBelongIntoTheEveningOfHerPhone() {
        val (line, message) = told().single().let { it.ref?.line to it.message }
        assertEquals(DOC, line)
        assertContains(message, "Move its block into e2.bind.toml")
        change("seasons/s1/e1.bind.toml", MAP, "")
        title.resolve("seasons/s1/e2.bind.toml").writeText(MAP)
        assertEquals(emptyList(), told())
    }

    /** In this season he never holds her phone. The words still belong to the evening whose line opens them. */
    @Test
    fun theWordsOfAPaperThatNobodyGetsAreNotReadSoonerForThat() {
        val gate = "{ episode = 2, anchor = 'message(ash-joe, \"I left my lamp\")' }"
        title.resolve("files.toml").writeText(PAPERS.replace("\"always\"", gate))
        secondSeason()
        change("seasons/s2/e2.story", "I left my lamp", "I lost my lamp")
        assertContains(told().single().message, "Move its block into e2.bind.toml")
    }

    /** What the writer reads of files.toml. */
    private fun told() =
        Emitter.draft(assertNotNull(ManifestReader.read(title).getOrNull())).problemsOrEmpty().filter {
            it.ref?.file == "files.toml"
        }

    /** Every season counts its evenings from one. What lay on a phone that he held in the first one is there in all of the next. */
    @Test
    fun aPhoneOfTheNextSeasonWaitsLongerThanTheWholeFirstOne() {
        Files.copy(fixtures.resolve("box/box-back.webp"), title.resolve("assets/img/e2/reeds-shot.webp"))
        val pond = PHOTO.replace("reeds-shot", "pond-night").replace("reeds", "pond").replace("bag", "shelf")
        val shelf = "[[folder]]\nid = \"shelf\"\nname = \"Shelf\"\n"
        val always = "\nvisibleFrom = \"always\"\n"
        title.resolve("files.toml").writeText("$shelf$PAPERS\n$PHOTO$always$pond$always")
        change("book/phones.toml", "owner = \"kit\"", "owner = \"kit\"\nfolders = [\"shelf\"]")
        secondSeason()
        val seen = named().mapValues { (_, all) -> all.filter { it == "pond-night" || it == "reeds-shot" }.sorted() }
        val old = listOf("pond-night")
        assertEquals(seen.keys.associateWith { old } + ("s2/e02" to listOf("pond-night", "reeds-shot")), seen)
    }

    /** A pin and a line open a file for their own season alone. He holds her phone only in the next one, so he never sees it. */
    @Test
    fun aPhotoThatOpensInASeasonWithoutItsPhoneIsInNoBuildOfThatSeason() {
        Files.copy(fixtures.resolve("box/box-back.webp"), title.resolve("assets/img/e2/reeds-shot.webp"))
        secondSeason()
        change("seasons/s2/e1.story", "P01", "P02")
        change("seasons/s2/e1.story", "Did you lock", "Did you shut")
        for (gate in listOf("\"P01\"", "{ episode = 1, anchor = 'message(ash-kit, \"Did you lock\")' }")) {
            title.resolve("files.toml").writeText("$PAPERS\n$PHOTO\nvisibleFrom = $gate\n")
            assertEquals(emptyList(), named().filterValues { "reeds-shot" in it }.keys.toList(), gate)
            val build =
                RoundTitle
                    .of(title, "s1/e2")
                    .released.folder
                    .everything()
            assertEquals(emptyList(), listOf("reeds-shot", "Reeds at dawn").filter { it in build }, gate)
        }
    }

    /** The same evenings once more. In the first season he does not hold her phone. */
    private fun secondSeason() {
        check(title.resolve("seasons/s1").toFile().copyRecursively(title.resolve("seasons/s2").toFile()))
        change("seasons/s1/e2.story", TURN, "")
        change("seasons/s2/e1.bind.toml", MAP, "")
        val first =
            title
                .resolve("title.toml")
                .readText()
                .substringAfter("[[seasons]]")
                .substringBefore("[vocab]")
        val second = first.replace("\"s1\"", "\"s2\"").replace("{id=\"", "{id=\"late-")
        change("title.toml", first, "$first[[seasons]]$second")
    }

    /** The pictures that the pack of each evening names. */
    private fun named(): Map<String, List<String>> {
        val drafted = Emitter.draft(assertNotNull(ManifestReader.read(title).getOrNull()))
        val files = assertNotNull(drafted.getOrNull(), "${drafted.problemsOrEmpty()}").files
        return listOf("s1/e01", "s1/e02", "s2/e01", "s2/e02").associateWith { evening ->
            val pack = assertNotNull(PackCodec.V1.decode(files.getValue("$evening.pack")).getOrNull())
            pack.header.assetRefs.map { it.id }
        }
    }

    private fun change(
        file: String,
        old: String,
        new: String,
    ) = title.resolve(file).run {
        check(old in readText()) { "$file has no $old" }
        writeText(readText().replaceFirst(old, new))
    }

    private companion object {
        const val DOC = 10
        const val FILES = "\n[[apps]]\nid = \"files\"\nkind = \"files\"\nlabel = \"Files\"\n"
        const val TURN = "# PHONE: Ivy, from 06:35\n@ Kit\n06:36 Kit: Bring the lamp.\n"
        const val PHOTO =
            "[[file]]\nid = \"reeds\"\nfolder = \"bag\"\nname = \"Reeds at dawn\"\nkind = \"image\"\n" +
                "date = \"2 Mar 2030\"\nimage = \"reeds-shot\""
        const val MAP = "\n[[doc]]\nid = \"map\"\ntemplate = \"typed\"\npages = [\"Reeds, bench, gate\"]\n"
        val PAPERS =
            """
            [[folder]]
            id = "bag"
            name = "Bag of hers"
            [[file]]
            id = "pond-map"
            folder = "bag"
            name = "Map of it"
            kind = "document"
            date = "1 Mar 2030"
            doc = "map"
            visibleFrom = "always"
            """.trimIndent()
    }
}
