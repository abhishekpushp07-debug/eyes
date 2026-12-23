package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.ArtBrief
import studio.script.compiler.resolve.SeasonAssembler
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ArtBriefTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    @Suppress("MagicNumber")
    fun exportsAllNineWrittenBriefsAndMarksUndescribedPhotos() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val seasons = source.manifest.seasons.map { SeasonAssembler.assemble(source, it) }
        val directory = temporary.root.toPath()
        val rows = ArtBrief.write(source, seasons, directory)
        val described = rows.filter { it.description != null }
        assertEquals(9, described.size)
        assertEquals(6, described.count { it.speaker.isEmpty() })
        assertEquals(3, described.count { it.speaker.isNotEmpty() })
        assertTrue(rows.any { it.description == null && it.speaker.isNotEmpty() })
        assertTrue(Files.exists(directory.resolve("art-regions.csv")))
    }
}
