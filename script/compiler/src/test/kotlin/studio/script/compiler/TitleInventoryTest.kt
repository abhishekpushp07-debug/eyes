package studio.script.compiler

import studio.kernel.Compat
import studio.kernel.EngineApi
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TitleInventoryTest {
    @Test
    fun validatesSuppliedTitlesAndWritesTheirInventory() {
        val root = Fixtures.repoRoot()
        val titles = root.resolve("titles")
        val folders = mutableListOf("tareekh", "_fixtures/mini", "_template")
        if (Files.exists(titles.resolve(DEMO), NOFOLLOW_LINKS)) folders.add(DEMO)

        val rows = folders.map { folder -> inventory(titles, folder) }
        val reports = Files.createDirectories(root.resolve("build/reports/titles"))
        Files.writeString(reports.resolve("inventory.tsv"), (listOf(HEADER) + rows).joinToString("\n", postfix = "\n"))
    }

    private fun inventory(
        titles: Path,
        folder: String,
    ): String {
        val result = ManifestReader.read(titles.resolve(folder)).flatMap(ManifestRules::validate)
        assertEquals(emptyList(), result.problemsOrEmpty(), "Manifest validation for $folder")
        val source = assertNotNull(result.getOrNull(), "Loaded manifest for $folder")
        val manifest = source.manifest
        if (folder == DEMO) {
            assertEquals(DEMO, manifest.id.value)
            assertEquals("Demo Scratch", manifest.name)
        }
        return listOf(
            folder,
            manifest.id.value,
            source.cast.contacts.size,
            source.cast.threads.size,
            manifest.apps.size,
            manifest.seasons.sumOf { it.episodes.size },
            manifest.engineApi,
            EngineApi.CURRENT,
            Compat.checkTitle(manifest.engineApi).getOrNull() != null,
            result.problemsOrEmpty().count { it.severity == Severity.WARNING },
            result.problemsOrEmpty().count { it.severity == Severity.ERROR },
        ).joinToString("\t")
    }

    private companion object {
        const val DEMO = "demo-scratch"
        const val HEADER =
            "folder\ttitle_id\tcontacts\tthreads\tapps\tepisodes\trequired_api\tengine_api\tcompatible\twarnings\terrors"
    }
}
