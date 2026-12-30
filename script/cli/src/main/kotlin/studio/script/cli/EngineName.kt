package studio.script.cli

import studio.kernel.Hash
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes
import kotlin.io.path.walk

/** What plays a title, in the order of `tools/book3/season_reports.py`. */
private val parts = listOf("engine/src/main", "kernel/src/main", "script/model/src/main")

/** The digest of every file of the engine, as `season_reports.py --engine` prints it: a report belongs to one engine. */
internal fun engineOf(root: Path): String {
    val lines =
        parts.flatMap { part ->
            val names =
                root
                    .resolve(part)
                    .walk()
                    .filter {
                        it.isRegularFile()
                    }.map { root.relativize(it).invariantSeparatorsPathString }
            // A folder is sorted by its name alone, before anything that only begins with the same letters.
            names
                .sortedBy {
                    it.replace(
                        '/',
                        Char.MIN_VALUE,
                    )
                }.toList()
                .ifEmpty { throw IOException("No engine in $part") }
        }
    val whole = lines.joinToString("") { "$it ${Hash.sha256(root.resolve(it).readBytes()).hex}\n" }
    return Hash.sha256(whole.encodeToByteArray()).hex
}
