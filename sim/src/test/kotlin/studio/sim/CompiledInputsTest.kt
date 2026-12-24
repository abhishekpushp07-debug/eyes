package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class CompiledInputsTest {
    @get:Rule val output = TemporaryFolder()

    @Test
    fun compilerOutputKeepsTheBoundInstructionsAndRefusesMissingEpisodes() {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val source = assertNotNull(ManifestReader.read(path).getOrNull())
        val target = assertNotNull(Emitter.emit(source, output.root.toPath()).getOrNull())
        val input = assertNotNull(CompiledInputs.read(target).getOrNull())
        assertEquals(LocalPacks.mini.size, input.episodes.size)
        for ((actual, lowered) in input.episodes.zip(LocalPacks.mini)) {
            assertTrue(actual.header.contentHash.isNotEmpty())
            assertTrue(actual.header.title == input.title.manifest.id)
            assertTrue(actual.direction == lowered.pack.direction)
            assertTrue(actual.interactions == lowered.pack.interactions)
            assertTrue(actual.ops.size == lowered.sources.refs.size)
        }
        val folder =
            target.resolve(
                input.episodes
                    .first()
                    .header.season.value,
            )
        Files.delete(folder.resolve("e01.pack"))
        assertIs<Outcome.Err>(CompiledInputs.read(target))
    }
}
