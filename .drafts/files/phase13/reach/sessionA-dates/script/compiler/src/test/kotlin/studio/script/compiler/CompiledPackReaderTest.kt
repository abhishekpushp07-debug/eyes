package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class CompiledPackReaderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun appReaderAcceptsAllRealEmittedEpisodes() {
        for (title in listOf("tareekh", "_fixtures/mini")) {
            val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$title")).getOrNull())
            val root = assertNotNull(Emitter.emit(source, folder.root.toPath()).getOrNull())
            val catalog = assertNotNull(TitlePack.decode(Files.readAllBytes(root.resolve("title.pack"))).getOrNull())
            assertEquals(source.manifest, catalog.manifest)
            for (season in catalog.manifest.seasons) {
                for (episode in season.episodes) {
                    val number = episode.number.toString().padStart(DIGITS, '0')
                    val bytes = Files.readAllBytes(root.resolve("${season.id}/e$number.pack"))
                    val expected = PackExpectation(catalog.manifest.id, season.id, episode.number, catalog.cast)
                    val loaded = assertNotNull(PackReader.read(bytes, expected).getOrNull())
                    assertEquals(loaded.header.date, catalog.catalog.episodeDates[episode.id])
                }
            }
        }
    }

    private companion object {
        const val DIGITS = 2
    }
}
