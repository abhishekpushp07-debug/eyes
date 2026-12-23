package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TemplateTitleTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun templateCanBeRenamedWithoutChangingCode() {
        val template = Fixtures.repoRoot().resolve("titles/_template")
        val copy = temporary.newFolder("fresh-start").toPath()
        assertTrue(template.toFile().copyRecursively(copy.toFile()))
        val file = copy.resolve("title.toml")
        val renamed =
            Files
                .readString(file)
                .replaceFirst(Regex("""(?m)^id\s*=\s*"[^"]+""""), """id = "fresh-start"""")
                .replaceFirst(Regex("""(?m)^name\s*=\s*"[^"]+""""), """name = "Fresh Start"""")
        Files.writeString(file, renamed)
        val result = ManifestReader.read(copy).flatMap(ManifestRules::validate)
        assertEquals(emptyList(), result.problemsOrEmpty())
        val manifest = assertNotNull(result.getOrNull()).manifest
        assertEquals("fresh-start", manifest.id.value)
        assertEquals("Fresh Start", manifest.name)
    }
}
