package studio.script.cli.round

import studio.panel.round.PlaceholderYes
import studio.panel.round.Round
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.Refusal
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.copyTo
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A room is a model and eight pictures. The owner looked at all of them, so his yes is one to all of them. */
@Suppress("MagicNumber") // Episodes, and the bits of a picture.
class RoundRoomTest : RoundFixture() {
    private val title by lazy { copy("p68") }
    private val place by lazy { title.resolve("assets/place") }

    private fun copy(name: String): Path =
        temporary.newFolder(name).toPath().also {
            val here = Fixtures.repoRoot().resolve("titles/_fixtures/$name").toFile()
            here.copyRecursively(it.toFile(), overwrite = true)
        }

    private fun exchange(view: String) {
        place.resolve("storeroom-b-round.webp").copyTo(place.resolve(view), overwrite = true)
    }

    private fun round(
        accepted: List<PlaceholderYes>,
        yes: List<PlaceholderYes>,
        title: String = "p68",
    ) = round(through = 1, yes = yes).run { copy(story = story.copy(title = title, accepted = accepted)) }

    /** What the real command asks about in this round. */
    private fun asked(
        accepted: List<PlaceholderYes> = emptyList(),
        yes: List<PlaceholderYes> = emptyList(),
        of: Path = title,
        id: String = "p68",
    ): List<String> {
        folder.resolve(Round.FILE).writeText(round(accepted, yes, id).text())
        val (code, said) = check(of)
        assertEquals(CONTENT_ERROR, code, said)
        assertTrue("later episodes · the writer" !in said || "only told" in said, said)
        return said.lines().filter { it.startsWith("placeholders") && "only told" !in it }
    }

    /** The yes to what lies there now. */
    private fun yes(
        asset: String = "storeroom",
        of: Path = title,
    ) = listOf(
        PlaceholderYes(
            asset,
            RoundTitle
                .of(of, "s1/e1")
                .met
                .map { it.second }
                .single { it.asset == asset }
                .digest
                .orEmpty(),
        ),
    )

    @Test
    fun aViewThatWasExchangedAfterTheYesIsAskedAboutAgain() {
        val yes = yes()
        assertEquals(emptyList(), asked(accepted = yes))
        exchange("storeroom-a.webp")
        val line = asked(accepted = yes).single()
        assertTrue("place storeroom was exchanged since the yes to it" in line, line)
        assertTrue("one for all of storeroom.glb, storeroom-a.webp, storeroom-a-round.webp, " in line, line)
        assertEquals(emptyList(), asked(accepted = yes()))
    }

    @Test
    fun aViewThatIsAStandInIsAskedAboutByItsName() {
        place.resolve("storeroom-a.asset.toml").appendText("stand_in = true\n")
        val line = asked(accepted = yes()).single()
        assertTrue("place storeroom is a stand-in" in line, line)
        assertTrue("storeroom.glb, storeroom-a.webp (a stand-in), storeroom-a-round.webp, " in line, line)
        val yes = yes()
        assertEquals(emptyList(), asked(yes = yes))
        exchange("storeroom-c.webp")
        assertTrue("was exchanged since the yes to it" in asked(yes = yes).single())
    }

    @Test
    fun aRoomIsReleasedOnlyWithTheViewsHeSaidYesTo() {
        fun release(
            accepted: List<PlaceholderYes> = emptyList(),
            yes: List<PlaceholderYes> = emptyList(),
        ) = RoundTitle
            .release(title, round(accepted, yes).story)
            .released.folder.pack

        fun refused(
            accepted: List<PlaceholderYes> = emptyList(),
            yes: List<PlaceholderYes> = emptyList(),
        ) = assertFailsWith<Refusal> { release(accepted, yes) }.message.orEmpty()
        val real = yes()
        assertTrue(release(accepted = real).release)
        exchange("storeroom-d.webp")
        assertTrue("1 things of this round are not ready" in refused(accepted = real))
        place.resolve("storeroom-a.asset.toml").appendText("stand_in = true\n")
        assertTrue("does not compile" in refused())
        val yes = yes()
        assertTrue(release(yes = yes).release)
        exchange("storeroom-a-round.webp")
        assertTrue("does not compile" in refused(yes = yes))
    }

    /** Nobody has to name a depth map: a phone finds it by the name of its photo, and moves the photo by it. */
    @Test
    fun theDepthOfAPhotoIsAPartOfIt() {
        val photos = practice.title.resolve("assets/img/e1")
        val depth = photos.resolve("return-gate.depth.webp")
        depth.writeBytes(photos.resolve("return-gate.webp").readBytes().halved())
        val yes = yes("return-gate", practice.title)
        assertEquals(emptyList(), asked(accepted = yes, of = practice.title, id = "mini"))
        depth.appendBytes(byteArrayOf(0))
        val line = asked(accepted = yes, of = practice.title, id = "mini").single()
        assertTrue("image return-gate was exchanged since the yes to it" in line, line)
        assertTrue(line.endsWith("return-gate.webp, return-gate.depth.webp"), line)
        assertEquals(emptyList(), unused(practice.title), "and nobody is told to throw it away")
    }

    /** What a tester's phone gets and no row names, the owner was never asked about. Only what nothing shows may be left. */
    @Test
    fun everyFileOfAPracticeBuildBelongsToARow() {
        for (name in listOf("p54", "p59", "p62", "p68")) {
            val copy = copy(name)
            // Nothing at all names this one, and with it the title is refused.
            Files.deleteIfExists(copy.resolve("assets/img/e1/slip-line.webp"))
            val round = RoundTitle.of(copy, "s1/e1")
            val rows = round.met.map { it.second }
            val build = round.released.folder.pack.assets.keys
            val nobody = build.filter { id -> rows.none { row -> row.asset == id || "$id.webp" in row.files } }
            assertTrue(build.isNotEmpty(), name)
            assertEquals(emptyList(), nobody.filter { "assets/img/e1/$it.webp" !in unused(copy) }, name)
        }
    }

    private fun unused(title: Path) =
        AssetManifest
            .collect(assertNotNull(ManifestReader.read(title).getOrNull()))
            .problems
            .filter { "Unused asset" in it.message }
            .map { it.ref?.file.orEmpty() }

    private fun Path.appendBytes(more: ByteArray) = writeBytes(readBytes() + more)

    /** A lossless picture keeps its width and height, each less one, in fourteen bits behind the signature. */
    private fun ByteArray.halved(): ByteArray {
        val buffer = ByteBuffer.wrap(copyOf()).order(ByteOrder.LITTLE_ENDIAN)
        val bits = buffer.getInt(21)

        fun half(at: Int) = (((bits ushr at) and 16383) + 1) / 2 - 1
        buffer.putInt(21, half(0) or (half(14) shl 14))
        return buffer.array()
    }
}
