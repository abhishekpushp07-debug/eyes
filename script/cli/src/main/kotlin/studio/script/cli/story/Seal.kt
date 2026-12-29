package studio.script.cli.story

import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.SYNC
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.moveTo
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readLines

/** The chapters a season holds, each with the sum of its bytes. */
internal data class Sealed(
    val sums: Map<String, String>,
)

/**
 * Takes chapters in byte for byte and knows ever after whether one was touched. The new season is made complete beside the
 * old one and then takes its place, so whatever goes wrong the writer has the old state or the new one.
 */
@OptIn(ExperimentalPathApi::class)
internal object Seal {
    const val SUMS: String = "SHA256SUMS"
    private val row = Regex("""([0-9a-f]{64}) [ *](e[0-9]+\.(?:txt|story))""")
    private val chapter = Regex("""e([0-9]+)\.(?:txt|story)""")

    /** A chapter that is sealed already changes only when its number is in [replace]. */
    fun take(
        chapters: List<ChapterFile>,
        into: Path,
        replace: Set<Int> = emptySet(),
    ): Outcome<Sealed> =
        try {
            settle(into)
            val given = chapters.associate { it.name to it.file.bytes() }
            val held =
                chapters.filter {
                    it.number !in replace &&
                        differs(into.resolve(it.name), given.getValue(it.name))
                }
            val faults = broken(into) + held.map(::isSealed)
            if (faults.isEmpty()) Outcome.Ok(write(given, into)) else Outcome.Err(faults)
        } catch (_: IOException) {
            into.beside(NEW).deleteRecursively()
            val message = "The chapters could not be copied. Nothing has changed."
            Outcome.Err(listOf(Problem(ProblemCode.IO_PACK_WRITE, Severity.ERROR, message)))
        }

    /** What no longer is as the writer gave it. A season that never took a sealed chapter has nothing to say. */
    fun broken(season: Path): List<Problem> {
        val list = season.resolve(SUMS)
        if (!list.isPlain()) return emptyList()
        val lines = list.readLines()
        val sums = lines.mapNotNull { row.matchEntire(it)?.destructured }.associate { (sum, name) -> name to sum }
        val unread =
            lines.withIndex().filterNot { row.matches(it.value) }.map { (index) ->
                fault(SUMS, "This line is no sum of a chapter", index.inc())
            }
        val changed =
            sums.mapNotNull { (name, sum) ->
                val file = season.resolve(name)
                when {
                    !file.isPlain() -> fault(name, "This chapter is gone")
                    file.sum() != sum -> fault(name, "This chapter was changed after it was sealed")
                    else -> null
                }
            }
        val strange =
            season.chapters().filter { it.name !in sums }.map {
                fault(
                    it.name,
                    "This chapter was never sealed",
                )
            }
        return unread + changed + strange
    }

    private fun write(
        given: Map<String, ByteArray>,
        into: Path,
    ): Sealed {
        val made = into.beside(NEW).createDirectories()
        if (into.exists()) into.copyToRecursively(made, followLinks = false, overwrite = true)
        for ((name, bytes) in given) made.resolve(name).put(bytes)
        val sums = made.chapters().associate { it.name to it.sum() }
        made.resolve(SUMS).put(sums.entries.joinToString("") { (name, sum) -> "$sum  $name\n" }.encodeToByteArray())
        for ((name, bytes) in given) {
            if (differs(made.resolve(name), bytes)) throw IOException("The disk gave back something else")
        }
        if (into.exists()) into.moveTo(into.beside(OLD), ATOMIC_MOVE)
        made.moveTo(into, ATOMIC_MOVE)
        into.beside(OLD).deleteRecursively()
        return Sealed(sums)
    }

    /** Ends what a power cut left between the two moves. While the old season stood in its place, the new one may be half made. */
    private fun settle(season: Path) {
        val (made, old) = season.beside(NEW) to season.beside(OLD)
        if (!season.exists() && old.exists()) (if (made.exists()) made else old).moveTo(season, ATOMIC_MOVE)
        made.deleteRecursively()
        old.deleteRecursively()
    }

    private fun isSealed(chapter: ChapterFile): Problem {
        val message = "Another version of this chapter is sealed. Say --replace e${chapter.number} to take the new one"
        return Problem(ProblemCode.STORY_CHAPTER_SEALED, Severity.ERROR, message, SourceRef(chapter.name, FIRST))
    }

    private fun fault(
        name: String,
        message: String,
        line: Int = FIRST,
    ) = Problem(ProblemCode.STORY_SEAL_BROKEN, Severity.ERROR, message, SourceRef(name, line))

    private fun Path.beside(ending: String): Path = resolveSibling(".$name$ending")

    private fun Path.chapters(): List<Path> =
        listDirectoryEntries()
            .filter { chapter.matches(it.name) }
            .sortedBy {
                chapter
                    .matchEntire(it.name)
                    ?.groupValues
                    ?.last()
                    ?.toBigInteger()
            }

    private fun differs(
        file: Path,
        bytes: ByteArray,
    ): Boolean = file.exists() && !file.readBytes().contentEquals(bytes)

    private fun Path.sum(): String = Hash.sha256(readBytes()).hex

    private fun Path.isPlain(): Boolean = Files.isRegularFile(this, NOFOLLOW_LINKS)

    private fun Path.bytes(): ByteArray = Files.newInputStream(this, NOFOLLOW_LINKS).use { it.readBytes() }

    private fun Path.put(bytes: ByteArray) {
        Files.write(this, bytes, CREATE, WRITE, TRUNCATE_EXISTING, SYNC)
    }

    private const val NEW = ".seal-new"
    private const val OLD = ".seal-old"
    private const val FIRST = 1
}
