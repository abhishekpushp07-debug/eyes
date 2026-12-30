package studio.sim

import org.junit.rules.TemporaryFolder
import studio.engine.world.World
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The practice title of phase 70, compiled like a writer's, from all of its files or from some, as [written] or changed. */
internal fun TemporaryFolder.compilePractice(
    written: (String) -> String = { it },
    files: (Path) -> Boolean = { true },
): CompiledInputs {
    val title = Fixtures.repoRoot().resolve("titles/_fixtures/p70")
    val source = newFolder().toPath()
    Files.walk(title).use { paths ->
        for (file in paths.filter { Files.isRegularFile(it) && files(it) }) {
            val copy = source.resolve(title.relativize(file).toString())
            Files.createDirectories(copy.parent)
            copy.writeText(written(file.readText()))
        }
    }
    val out = newFolder().toPath()
    val loaded = assertNotNull(ManifestReader.read(source).getOrNull())
    val emitted = Emitter.emit(loaded, out)
    assertEquals(emptyList(), emitted.problemsOrEmpty().map { it.message })
    return assertNotNull(CompiledInputs.read(out.resolve(title.name)).getOrNull())
}

/** Two roads that stand at the same place with the same things in hand go on alike, whatever was said before. */
internal fun World.standing(): Any =
    with(pending) {
        val open = (optional + setOfNotNull(interaction)).associateWith { attempt(it).tried to attempt(it).misses }
        listOf(cursor, flags, inventory.pins.keys, status, open)
    }
