package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class CompilerShapeTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun emptyEpisodeProducesNeitherDataNorDiagnosticsWithEmptyStages() {
        val dir = temporary.root.toPath()
        val template = Fixtures.repoRoot().resolve("titles/_template")
        for (name in listOf("title.toml", "cast.toml")) {
            Files.copy(template.resolve(name), dir.resolve(name))
        }
        val season = Files.createDirectories(dir.resolve("seasons/s1"))
        Files.createFile(season.resolve("e1.story"))
        val title = assertNotNull(ManifestReader.read(dir).getOrNull())
        val result = Compiler.compileWith(title, CompileOptions(), EmptyStages)
        assertTrue(result.packs.isEmpty())
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun invalidBytesDoNotStopIndependentEpisodes() {
        val input = ScriptBytes("bad.story", byteArrayOf(INVALID))
        assertEquals(
            ProblemCode.PARSE_TEXT_UTF8,
            EmptyStages
                .run(input)
                .problemsOrEmpty()
                .single()
                .code,
        )
        assertTrue(assertNotNull(EmptyStages.run(ScriptBytes("next.story", byteArrayOf())).getOrNull()).isEmpty())
    }

    private companion object {
        const val INVALID: Byte = -1
    }
}
