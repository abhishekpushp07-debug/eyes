package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class CompiledPackReaderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun appReaderAcceptsAllRealEmittedEpisodes() {
        for (title in listOf("tareekh", "_fixtures/mini")) {
            val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$title")).getOrNull())
            val root = assertNotNull(Emitter.emit(source, folder.root.toPath()).getOrNull())
            val titleBytes = Files.readAllBytes(root.resolve("title.pack"))
            val catalog = assertNotNull(TitlePack.decode(titleBytes).getOrNull())
            assertContentEquals(titleBytes, catalog.encode())
            val days = ByteBuffer.wrap(Files.readAllBytes(root.resolve("catalog.days")))
            assertEquals(catalog.manifest.seasons.sumOf { it.episodes.size } * Int.SIZE_BYTES, days.remaining())
            assertEquals(source.manifest, catalog.manifest)
            for (season in catalog.manifest.seasons) {
                for (episode in season.episodes) {
                    val number = episode.number.toString().padStart(DIGITS, '0')
                    val bytes = Files.readAllBytes(root.resolve("${season.id}/e$number.pack"))
                    val expected = PackExpectation(catalog.manifest.id, season.id, episode.number, catalog.cast)
                    val pack = assertNotNull(PackReader.read(bytes, expected).getOrNull())
                    assertContentEquals(bytes, PackCodec.V1.encode(pack))
                    val date = pack.header.date
                    assertEquals(LocalDate.of(date.year, date.month, date.day).toEpochDay(), days.int.toLong())
                }
            }
        }
    }

    private companion object {
        const val DIGITS = 2
    }
}
