package studio.script.cli.story

import studio.kernel.SourceRef
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

/** Where the files of the title in [folder] are. Two seasons may both have an `e1.txt`: its name alone is the one of [season]. */
internal class Places(
    private val folder: Path,
    var season: String = "s1",
) {
    /** The rows of the file, or nothing where there is none. What an old program saved is read as well as it can be. */
    fun rows(ref: SourceRef): List<String>? = of(ref)?.readText()?.lines()

    /** The text a question stands on, wherever its file is by now. */
    fun line(ref: SourceRef): String? = rows(ref)?.getOrNull(ref.line.dec())

    /** What the other files of the title hang on a line of chapter [number], whose binding is [own]. */
    fun elsewhere(
        number: Int,
        own: SourceRef,
    ): List<Bound> {
        val binding = of(own)?.toFile()
        val files = folder.toFile().walk().filter { it.name.endsWith(".toml") && it != binding }
        return files.flatMap { Bound.of(it.readText().lines(), season, number) }.toList()
    }

    private fun of(ref: SourceRef): Path? {
        val seasons = folder.resolve("seasons")
        val others =
            seasons
                .toFile()
                .listFiles()
                .orEmpty()
                .map { it.toPath() }
        return (
            listOf(
                folder,
                seasons.resolve(season),
            ) + others
        ).map { it.resolve(ref.file) }.firstOrNull { it.exists() }
    }
}
