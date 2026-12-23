package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.VoiceBrief
import studio.script.compiler.resolve.SeasonAssembler
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class VoiceBriefTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    @Suppress("MagicNumber")
    fun exportsAllThreeVoiceNotesWithDirectionsAndTranscripts() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val rows =
            VoiceBrief.write(
                source.manifest.seasons.map {
                    SeasonAssembler.assemble(source, it)
                },
                temporary.root.toPath(),
            )
        assertEquals(listOf(38, 72, 130), rows.map { it.seconds })
        assertEquals(
            3,
            rows.count {
                it.speaker.isNotBlank() && !it.transcript.isNullOrBlank() &&
                    it.direction.isNotBlank()
            },
        )
        assertTrue(Files.exists(temporary.root.toPath().resolve("voice-cast.csv")))
    }
}
