package studio.script.compiler.bind

import studio.kernel.Problem
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A small title in a folder of its own, where a test may change what the writer wrote. */
internal class WrittenTitle(
    fixture: String = "p72",
) {
    private val folder: Path = createTempDirectory("written")

    init {
        val from = Fixtures.repoRoot().resolve("titles/_fixtures/$fixture").toFile()
        from.copyRecursively(folder.toFile(), overwrite = true)
    }

    val source: TitleSource by lazy {
        ManifestReader.read(folder).let { assertNotNull(it.getOrNull(), "${it.problemsOrEmpty()}") }
    }

    /** Every text to change must be there, or the test would prove nothing. */
    fun change(
        file: String,
        vararg changes: Pair<String, String>,
    ): WrittenTitle {
        val path = folder.resolve(file)
        val text =
            changes.fold(Files.readString(path)) { text, (old, new) ->
                assertEquals(ONCE, text.split(old).size.dec(), "$file has to hold once: $old")
                text.replace(old, new)
            }
        Files.writeString(path, text)
        return this
    }

    fun write(
        file: String,
        text: String,
    ): WrittenTitle {
        Files.writeString(folder.resolve(file), text)
        return this
    }

    fun copy(
        from: String,
        to: String,
    ): WrittenTitle {
        Files.createDirectories(folder.resolve(to).parent)
        Files.copy(folder.resolve(from), folder.resolve(to))
        return this
    }

    fun remove(file: String): WrittenTitle {
        Files.delete(folder.resolve(file))
        return this
    }

    fun season(): CheckedSeason = checkSeason(source, source.manifest.seasons.first())

    /** File, line and text of everything that is wrong. That the last evening leads to no next one is no fault here. */
    fun faults(): List<String> = season().problems.map(Problem::shown).filterNot { "Failed hook" in it }
}

internal fun Problem.shown(): String = "${ref?.file?.substringAfterLast('/')}:${ref?.line} $message"

private const val ONCE = 1
