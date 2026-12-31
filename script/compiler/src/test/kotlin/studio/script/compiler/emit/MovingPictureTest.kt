package studio.script.compiler.emit

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.RoundRelease
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A line with `[video loop]` promises a picture that moves. The chat plays a WebP of 1 to 6,000 ms, nothing else. */
@Suppress("MagicNumber") // Offsets of the WebP container and lengths of frames.
internal class MovingPictureTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        check(fixtures.resolve("mini").toFile().copyRecursively(copy.toFile(), true))
        val photo = Files.readAllBytes(fixtures.resolve("box/box-back.webp"))
        for (name in listOf("return-gate", "return-slip")) copy.picture("e1", name, photo)
        val script = copy.resolve("seasons/s1/e2.story")
        val line = "00:09 Nell: [video loop] The sea."
        script.writeText(script.readText().replaceFirst("00:09 Nell:", "$line\n00:09 Nell:"))
        val shown = "at = 'message(nell, \"[video loop] The sea\")'\nassets = [\"sea\"]\nalt = \"The sea.\""
        copy.resolve("seasons/s1/e2.bind.toml").appendText("\n[[art]]\n$shown\n")
        copy
    }

    @Test
    fun whatMovesLongEnoughMayShip() {
        for (frames in listOf(intArrayOf(1), intArrayOf(400, 400), intArrayOf(3_000, 3_000))) {
            assertEquals(emptyList(), said(moving(*frames)), frames.joinToString())
        }
    }

    @Test
    fun whatTheChatWouldNotPlayIsNamed() {
        val torn = moving(400, 400).copyOf(moving(400, 400).size - 2)
        val unopened = moving(400).also { it[ANIM] = 'X'.code.toByte() }
        for (file in listOf(moving(), moving(0), moving(3_000, 3_001), torn, unopened)) {
            val said = said(file)
            assertTrue(said.any { "promises a moving picture: image sea" in it }, "${file.size} bytes: $said")
        }
    }

    @Test
    fun aLengthIsReadAsTheChatReadsIt() {
        fun length(file: ByteArray) = AssetHeaders.inspect("image", file).durationMs
        assertEquals(listOf(0L, 400L, 6_001L), listOf(moving(), moving(400), moving(3_000, 3_001)).map(::length))
        assertEquals(0L, length(Files.readAllBytes(fixtures.resolve("box/box-back.webp"))))
    }

    /** What the release of both evenings says of the picture. The first evening never waits for it. */
    private fun said(picture: ByteArray): List<String> {
        root.picture("e2", "sea", picture)
        assertEquals(emptyList(), faults(1))
        return faults(2)
    }

    private fun faults(through: Int): List<String> {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val options = CompileOptions(release = true, round = RoundRelease(SeasonId("s1"), through))
        val said = Emitter.emit(source, temporary.newFolder().toPath(), options).problemsOrEmpty()
        return said.filter { it.severity == Severity.ERROR }.map { it.message }
    }

    private fun Path.picture(
        episode: String,
        name: String,
        bytes: ByteArray,
    ) {
        val folder = Files.createDirectories(resolve("assets/img/$episode"))
        folder.resolve("$name.webp").writeBytes(bytes)
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\n")
    }

    /** The container of a picture of 320 x 240 whose frames stand for these times. There is nothing in the frames. */
    private fun moving(vararg frames: Int): ByteArray {
        val size = 30 + 14 + frames.size * 24
        val file = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        file.put("RIFF".toByteArray()).putInt(size - 8).put("WEBPVP8X".toByteArray())
        file.putInt(10).putInt(2)
        file
            .putShort(319)
            .put(0)
            .putShort(239)
            .put(0)
        file.put("ANIM".toByteArray()).putInt(6).put(ByteArray(6))
        for (time in frames) {
            file
                .put("ANMF".toByteArray())
                .putInt(16)
                .put(ByteArray(12))
                .putInt(time)
        }
        return file.array()
    }

    private companion object {
        /** Where the head of the animation stands in [moving]. */
        const val ANIM = 30
    }
}
