package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Exact Ogg offsets for the header-only fixture and peak envelope boundary cases.
internal class VoiceSidecarsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val full = List(64) { it }.joinToString(",")

    @Test
    fun optionalEnvelopeAugmentsTheMatchingClipWithoutEnteringTheMediaSet() {
        val source = source()
        val before = AssetManifest.collect(source).files.single()
        assertNull(before.facts.waveform)
        val companion = sidecar(source)
        Files.writeString(companion, envelope(full))
        Files.writeString(companion.resolveSibling("absent.peaks.json"), envelope(full))
        val manifest = AssetManifest.collect(source)
        val result = manifest.files.single()
        assertEquals(before.sha256, result.sha256)
        assertEquals(before.size, result.size)
        val waveform = assertNotNull(result.facts.waveform)
        assertEquals(1000L, waveform.durationMs)
        assertEquals(List(64) { it }, waveform.peaks)
        assertTrue(
            manifest.problems.any { it.code == ProblemCode.ASSET_UNUSED && it.message == "No matching voice clip" },
        )
        Files.writeString(companion, envelope(full, 1001L))
        val rounded =
            AssetManifest
                .collect(source)
                .files
                .single()
                .facts.waveform
        assertEquals(1001L, assertNotNull(rounded).durationMs)
    }

    @Test
    fun invalidEnvelopesProduceOneWarningAndPreserveTheAudio() {
        val source = source()
        val companion = sidecar(source)
        val bad =
            listOf(
                "{",
                envelope("0"),
                envelope(full + ",0"),
                envelope(full.replaceFirst("0,", "256,")),
                envelope(full.replaceFirst("0,", "-1,")),
                envelope(full.replaceFirst("0,", "\"0\",")),
                envelope(full, 30L),
                envelope(full).dropLast(1) + ""","extra":"unused"}""",
                envelope(full) + " ".repeat(2048),
            )
        for (value in bad) {
            Files.writeString(companion, value)
            val manifest = AssetManifest.collect(source)
            val issue = manifest.problems.single { it.code == ProblemCode.ASSET_INVALID }
            assertEquals(Severity.WARNING, issue.severity)
            assertNull(
                manifest.files
                    .single()
                    .facts.waveform,
            )
        }
    }

    private fun source(): TitleSource {
        val root = temporary.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        for (file in listOf("title.toml", "cast.toml")) Files.copy(mini.resolve(file), root.resolve(file))
        val folder = Files.createDirectories(root.resolve("assets/audio/voice/e1"))
        Files.write(folder.resolve("tone.ogg"), oggHeader())
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun sidecar(source: TitleSource): Path = source.titleDir.resolve("assets/audio/voice/e1/tone.peaks.json")

    private fun envelope(
        levels: String,
        ms: Long = 1000L,
    ): String = """{"durationMs":$ms,"peaks":[$levels]}"""

    // The header reader only inspects granules, channel count and packet size. No external decoder is required.
    private fun oggHeader(): ByteArray {
        val bytes = ByteBuffer.allocate(47).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("OggS".encodeToByteArray())
        bytes.putLong(6, 48_000L)
        bytes.put(26, 1)
        bytes.put(27, 19)
        bytes.position(28)
        bytes.put("OpusHead".encodeToByteArray())
        bytes.put(37, 1)
        return bytes.array()
    }
}
