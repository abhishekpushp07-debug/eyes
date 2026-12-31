package studio.script.compiler.emit

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CompileOptions
import studio.script.compiler.RoundRelease
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.Op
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

/** The practice title is ready for strangers as far as its first evening. Its second one is still in the making. */
@Suppress("MagicNumber") // Episodes count from one.
internal class RoundEndTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        check(fixtures.resolve("mini").toFile().copyRecursively(copy.toFile(), true))
        for (name in listOf("return-gate", "return-slip")) copy.picture("e1", name)
        copy
    }

    private fun Path.picture(
        episode: String,
        name: String,
    ) {
        val folder = Files.createDirectories(resolve("assets/img/$episode"))
        Files.copy(fixtures.resolve("box/box-back.webp"), folder.resolve("$name.webp"))
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\n")
    }

    private fun secondEvening(
        line: String,
        bound: String = "",
    ) {
        val script = root.resolve("seasons/s1/e2.story")
        script.writeText(script.readText().replaceFirst("00:09 Nell:", "$line\n00:09 Nell:"))
        root.resolve("seasons/s1/e2.bind.toml").appendText("\n$bound\n")
    }

    private fun stops(through: Int?): List<Problem> {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val round = if (through == null) RoundRelease() else RoundRelease(SeasonId("s1"), through)
        val options = CompileOptions(release = true, round = round)
        val said = Emitter.emit(source, temporary.newFolder().toPath(), options).problemsOrEmpty()
        return said.filter { it.severity == Severity.ERROR }
    }

    /** What stops the round with the second evening stops the whole title too, and never the round before it. */
    private fun waitsForItsEvening(vararg faults: String) {
        assertEquals(emptyList(), stops(1))
        for (through in listOf(2, null)) {
            val said = stops(through).map { it.message }
            assertTrue(faults.all { fault -> said.any { fault in it } }, "$said")
            assertTrue(said.all { message -> faults.any { it in message } }, "$said")
        }
    }

    @Test
    fun aFilmThatRunsTooLong() {
        secondEvening("00:08 Nell: [video, 1.31] The gate.")
        waitsForItsEvening("runs 91 seconds", "has no file: clip", "has no [[film]]")
    }

    /** Like a photo without a picture: the player would find a bubble that says "Unavailable", or an empty one. */
    @Test
    fun aFilmAndAMovingPictureThatNobodyHasMade() {
        secondEvening("00:08 Nell: [video, 0.31] The gate.\n00:08 Nell: [video loop] The sea.")
        assertEquals(emptyList(), stops(1))
        val said = stops(2).filter { "has no file" in it.message }
        val script = root.resolve("seasons/s1/e2.story").readText().lines()
        val shown = said.map { script[assertNotNull(it.ref).line - 1].substringAfter("Nell: ") }
        assertEquals(listOf("[video, 0.31] The gate.", "[video loop] The sea."), shown)
    }

    /** He would read the tag itself, in its brackets. */
    @Test
    fun aPhotoOfAnOldDay() {
        val told = "in its brackets"
        for ((before, tag) in listOf("[photo]", "[video, 0.10]", "[voice note, 0.04]", "[video loop]").withIndex()) {
            secondEvening("@ ARCHIVE · Returns\n01 Mar 2027 Kit: $tag The key.\n@ Nell")
            waitsForItsEvening(told)
            assertEquals(before.inc(), stops(2).count { told in it.message }, tag)
        }
    }

    /** These messages lie on the phone from the first evening on, so no round can wait with them. */
    @Test
    fun aPhotoAmongTheMessagesFromBefore() {
        val row = "{date=\"1 Jan 2027\", time=\"07:05\", sender=\"nell\", text=\"[photo] The key.\"}"
        root.resolve("seeds.toml").writeText("[[seed]]\nthread = \"old-desk\"\nmessages = [$row]\n")
        val said = stops(1).single()
        assertEquals("seeds.toml", said.ref?.file)
        assertTrue("in its brackets" in said.message, said.message)
    }

    @Test
    fun aMovingPictureReachesItsMessage() {
        root.picture("e2", "sea")
        val shown = "at = 'message(nell,\"[video loop] The sea\")'\nassets = [\"sea\"]\nalt = \"The sea.\""
        secondEvening("00:08 Nell: [video loop] The sea.", "[[art]]\n$shown")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.first())
        val pack = assertNotNull(Placeholders.resolve(source, season, AssetManifest.collect(source)).getOrNull()).last()
        val line = pack.ops.indexOfFirst { ((it as? Op.Say)?.body as? Body.Media)?.kind == "video.loop" }
        val pictures = pack.header.assetRefs.filter { it.op == line && it.kind == "image" }
        assertEquals(listOf("sea" to "The sea."), pictures.map { it.id to it.picture?.alt })
    }

    /** The first evening asks for the file by its name. What only a line of the second one lacks can wait. */
    @Test
    fun aLineOfALaterEveningMayLackItsRowAndItsWords() {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = SeasonId("s1")
        val lacks = Lack.ofItsLine + Lack.FILE + Lack.ROW
        val later = Need(2, "clip", "return-gate", lacks, SourceRef("seasons/s1/e2.story", 9), season)

        fun said(through: Int): List<String> {
            val end = RoundEnd(source, CompileOptions(release = true, round = RoundRelease(season, through)))
            return end.stops(listOf(later), emptyList(), emptyList()).map { it.message }
        }
        assertEquals(listOf("has no file: clip return-gate"), said(through = 1))
        assertEquals(lacks.size, said(through = 2).size)
    }

    @Test
    fun anActionThatNamesNothingToTouch() {
        val question = "What is left to do?"
        secondEvening(
            "? $question\n- [ok] Go back => The gate is open.",
            "[[choice]]\nat = \"$question\"\npresent = \"action\"",
        )
        waitsForItsEvening("Nobody can answer this action")
    }

    @Test
    fun aPlaceOnAPictureThatIsANewOne() {
        root.picture("e2", "attic")
        val photo = "at = 'message(nell,\"[photo] The attic\")'\nassets = [\"attic\"]\nalt = \"The attic.\""
        val drawn = "shape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\ncut = \"00000000\""
        secondEvening(
            "00:08 Nell: [photo] The attic",
            "[[art]]\n$photo\n[[art.regions]]\nid = \"lid\"\naltLabel = \"Lid\"\n$drawn",
        )
        waitsForItsEvening("is a new one")
    }
}
