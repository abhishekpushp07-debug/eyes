package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class CompiledInputsTest {
    @get:Rule val output = TemporaryFolder()

    @Test
    fun compilerOutputKeepsTheBoundInstructionsAndRefusesMissingEpisodes() {
        val target = emitMini()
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

    @Test
    fun oversizedInputIsRejectedBeforeHashing() {
        val target = output.newFolder("mini").toPath()
        Files.write(target.resolve("title.pack"), ByteArray(OVERSIZED_BYTES))
        val failure = assertIs<Outcome.Err>(CompiledInputs.read(target) { error("Oversized input was hashed") })
        assertEquals(ProblemCode.PACK_INVARIANT, failure.problems.single().code)
    }

    @Test
    fun validChecksumCannotHideAStaleCatalogVersion() {
        val target = emitMini()
        val title = assertNotNull(CompiledInputs.read(target).getOrNull()).title
        val manifest = title.manifest
        val newer =
            TitleManifest(
                manifest.id,
                manifest.name,
                manifest.version.inc(),
                manifest.engineApi,
                seasons = manifest.seasons,
            )
        val raw = title.copy(manifest = newer).encode()
        assertNotNull(TitlePack.decode(raw).getOrNull())
        Files.write(target.resolve("title.pack"), raw)
        val failure = assertIs<Outcome.Err>(CompiledInputs.read(target))
        assertEquals(ProblemCode.PACK_INVARIANT, failure.problems.single().code)
    }

    @Test
    fun emptySeasonAddsNeitherDirectoryRequirementNorDigest() {
        val target = emitMini()
        val input = assertNotNull(CompiledInputs.read(target).getOrNull())
        // The compiler creates season directories only when it writes an episode.
        val manifest = input.title.manifest
        val empty = SeasonDef(SeasonId("empty"), "Empty", emptyList())
        val extended =
            TitleManifest(
                manifest.id,
                manifest.name,
                manifest.version,
                manifest.engineApi,
                seasons = manifest.seasons + empty,
            )
        val raw = input.title.copy(manifest = extended).encode()
        Files.write(target.resolve("title.pack"), raw)
        val episodeHashes =
            input.episodes.map { pack ->
                val number =
                    pack.header.episode
                        .toString()
                        .padStart(EPISODE_DIGITS, '0')
                val file = target.resolve(pack.header.season.value).resolve("e$number.pack")
                Hash.sha256(Files.readAllBytes(file)).hex
            }
        val digests = mutableListOf<String>()
        val reloaded = assertNotNull(CompiledInputs.read(target, digests::add).getOrNull())
        assertEquals(input.episodes, reloaded.episodes)
        assertEquals(listOf(Hash.sha256(raw).hex) + episodeHashes, digests)
    }

    private fun emitMini(): Path {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val source = assertNotNull(ManifestReader.read(path).getOrNull())
        return assertNotNull(Emitter.emit(source, output.root.toPath()).getOrNull())
    }

    private companion object {
        const val OVERSIZED_BYTES = 4 * 1024 * 1024 + 1
        const val EPISODE_DIGITS = 2
    }
}
