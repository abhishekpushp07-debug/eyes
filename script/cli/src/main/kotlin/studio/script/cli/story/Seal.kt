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
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readLines

/** The chapters a season holds, each with the sum of its bytes. */
internal data class Sealed(
    val sums: Map<String, String>,
)

/** Takes chapters in byte for byte and knows ever after whether one was touched. */
internal object Seal {
    const val SUMS: String = "SHA256SUMS"

    /** The writer's own list of sums and her chapters are not of one mind. */
    const val UNLIKE: String = "STORY_CHAPTER_SUM"
    private val row = Regex("""([0-9a-f]{64}) [ *]([^/\\]+\.(?:txt|story))""")
    private val hers = Regex("""([0-9a-fA-F]{64}) [ *](.+)""")
    private val chapter = Regex("""e([0-9]{1,9})\.(?:txt|story)""")

    /**
     * A chapter that is sealed already changes only when its number is in [replace], and so does one whose seal is broken.
     * Which files the title has for its chapters, by any name, stands in [played].
     */
    fun take(
        chapters: List<ChapterFile>,
        into: Path,
        replace: Set<Int> = emptySet(),
        disk: Disk = Disk(),
        played: Collection<String> = emptySet(),
    ): Outcome<Sealed> =
        try {
            Exchange(into, disk).settle()
            val given = chapters.associate { it.name to it.file.bytes() }
            val faults = refused(chapters, replace.intersect(chapters.map { it.number }.toSet()), given, into, played)
            if (faults.isEmpty()) Outcome.Ok(write(given, into, disk, played)) else Outcome.Err(faults)
        } catch (_: IOException) {
            Exchange(into).drop()
            val message = "The chapters could not be copied. Nothing has changed."
            Outcome.Err(listOf(Problem(ProblemCode.IO_PACK_WRITE, Severity.ERROR, message)))
        }

    private fun refused(
        chapters: List<ChapterFile>,
        replace: Set<Int>,
        given: Map<String, ByteArray>,
        into: Path,
        played: Collection<String>,
    ): List<Problem> {
        val sums = into.sums()
        val kept = chapters.filter { it.number !in replace }
        val lost = sums.keys.filterNot { into.resolve(it).exists() }.toSet()
        // What is replaced needs no seal any more, by its name of today and by the one it had. What is lost comes back.
        val whole = given.keys - kept.map { it.name }.toSet() + lost.filter { it in given || number(it) in replace }
        val broken = broken(into, played).filterNot { it.ref?.file in whole }
        val named = broken.mapNotNull { it.ref?.file }.toSet()
        val held =
            kept.filter {
                val bytes = given.getValue(it.name)
                if (it.name in
                    lost
                ) {
                    bytes.sum() != sums[it.name]
                } else {
                    it.name !in named && differs(into.resolve(it.name), bytes)
                }
            }
        return broken + held.map(::isSealed)
    }

    /**
     * The files that say they are a chapter, by its number: what title.toml has for it in [rows], and what lies in the [season].
     * More than one are a question, for only one of them is played.
     */
    fun held(
        season: Path,
        rows: Map<Int, String> = emptyMap(),
    ): Map<Int, List<String>> {
        val lying = if (season.exists()) season.chapters() - rows.values.toSet() else emptyMap()
        return (rows.map { (number, name) -> name to number } + lying.toList())
            .groupBy({ (_, number) -> number }, { (name) -> name })
    }

    /** What no longer is as the writer gave it. A season that never took a sealed chapter has nothing to say. */
    fun broken(
        season: Path,
        played: Collection<String> = emptySet(),
    ): List<Problem> {
        val list = season.resolve(SUMS)
        if (!list.isPlain()) return emptyList()
        val sums = list.rows()
        val unread =
            list.readLines().withIndex().filterNot { row.matches(it.value) }.map { (index) ->
                fault(SUMS, "This line is no sum of a chapter", index.inc())
            }
        val renamed = season.renamed(sums, played)
        val changed =
            (sums - renamed.keys).mapNotNull { (name, sum) ->
                val file = season.resolve(name)
                when {
                    !file.isPlain() -> fault(name, "This chapter is gone", code = ProblemCode.STORY_CHAPTER_GONE)
                    file.readBytes().sum() != sum -> fault(name, "This chapter was changed after it was sealed")
                    else -> null
                }
            }
        val strange = (season.chapters() - sums.keys - renamed.values.toSet()).map { (name) -> fault(name, STRANGE) }
        return unread + changed + strange
    }

    /**
     * The writer may lay a list of sums beside her chapters, as `sha256sum *.txt > SHA256SUMS` writes it. Then only these
     * letters come in. Named are a chapter with other ones or without a sum, a row whose chapter is gone and a row nobody can read.
     */
    fun unlike(
        folder: Path,
        chapters: List<ChapterFile>,
    ): List<Doubt> {
        val list = folder.resolve(SUMS).takeIf { Files.exists(it, NOFOLLOW_LINKS) } ?: return emptyList()
        val text = list.bytes().decodeToString().removePrefix("\uFEFF")
        val lines = text.lines().map { it.trim() }
        val sums =
            lines.mapNotNull(hers::matchEntire).associate { row ->
                val (sum, name) = row.destructured
                folder.file(name) to sum.lowercase()
            }
        val other = chapters.filter { sums[it.file.normalize()] != it.file.bytes().sum() }
        val lost = lines.indices.filter { lines[it].isNotEmpty() && !folder.has(hers.matchEntire(lines[it])) }
        val places = other.map { SourceRef(it.name, FIRST) } + lost.map { SourceRef(SUMS, it.inc()) }
        return places.map { Doubt(UNLIKE, it) }
    }

    private fun Path.file(name: String): Path = resolve(name.replace('\\', '/')).normalize()

    /** Whether the chapter of this [row] is there. Any other file that she has listed is her own business. */
    private fun Path.has(row: MatchResult?): Boolean {
        val file = file(row?.groupValues?.last() ?: return false)
        return file.extension.lowercase() !in ChapterFiles.scripts || file.exists()
    }

    private fun write(
        given: Map<String, ByteArray>,
        into: Path,
        disk: Disk,
        played: Collection<String>,
    ): Sealed {
        val exchange = Exchange(into, disk)
        val made = exchange.open()
        for ((name, bytes) in given) disk.write(made.resolve(name), bytes)
        for ((name, bytes) in given) {
            if (differs(made.resolve(name), bytes)) throw IOException("The disk gave back something else")
        }
        val list = made.resolve(SUMS)
        val numbers = made.chapters()
        val renamed = made.renamed(made.sums(), played)
        val names = (numbers.keys + given.keys + made.sums().keys + renamed.values).filter { made.resolve(it).exists() }
        val sums = names.sortedBy { numbers[it] ?: NONE }.associateWith { made.resolve(it).readBytes().sum() }
        disk.write(list, sums.entries.joinToString("") { (name, sum) -> "$sum  $name\n" }.encodeToByteArray())
        exchange.take()
        return Sealed(sums)
    }

    private fun isSealed(chapter: ChapterFile): Problem {
        val message = "Another version of this chapter is sealed. Say --replace e${chapter.number} to take the new one"
        return Problem(ProblemCode.STORY_CHAPTER_SEALED, Severity.ERROR, message, SourceRef(chapter.name, FIRST))
    }

    private fun fault(
        name: String,
        message: String,
        line: Int = FIRST,
        code: ProblemCode = ProblemCode.STORY_SEAL_BROKEN,
    ) = Problem(code, Severity.ERROR, message, SourceRef(name, line))

    /**
     * Chapters under another name by now, letter for letter the same. A name with another number is another chapter. Of two
     * with these letters it is the one that is [played]: the other is the writer's own copy, and she may do with it what she likes.
     */
    private fun Path.renamed(
        sums: Map<String, String>,
        played: Collection<String>,
    ): Map<String, String> {
        val gone = sums.filterKeys { !resolve(it).exists() }.ifEmpty { return emptyMap() }
        val others =
            listDirectoryEntries()
                .filter { it.name !in sums && it.extension in ChapterFiles.scripts && it.isPlain() }
                .sortedWith(compareBy({ it.name in played }, { it.name }))
                .associateBy({ it.readBytes().sum() }, { it.name })
        return gone
            .mapNotNull { (name, sum) -> others[sum]?.let { name to it } }
            .filter { (old, new) -> number(new) == null || number(new) == number(old) }
            .toMap()
    }

    private fun number(name: String): Int? =
        chapter
            .matchEntire(name)
            ?.groupValues
            ?.last()
            ?.toInt()

    private fun Path.sums(): Map<String, String> = resolve(SUMS).let { if (it.isPlain()) it.rows() else emptyMap() }

    /** By name, without the lines that are no row. */
    private fun Path.rows(): Map<String, String> =
        readLines().mapNotNull { row.matchEntire(it)?.destructured }.associate { (sum, name) -> name to sum }

    /** The number of each chapter by the name of its file. */
    private fun Path.chapters(): Map<String, Int> =
        listDirectoryEntries().sorted().mapNotNull { chapter.matchEntire(it.name) }.associate { found ->
            found.value to found.groupValues.last().toInt()
        }

    private fun differs(
        file: Path,
        bytes: ByteArray,
    ): Boolean = file.exists() && !file.readBytes().contentEquals(bytes)

    private fun ByteArray.sum(): String = Hash.sha256(this).hex

    private fun Path.isPlain(): Boolean = Files.isRegularFile(this, NOFOLLOW_LINKS)

    private fun Path.bytes(): ByteArray = Files.newInputStream(this, NOFOLLOW_LINKS).use { it.readBytes() }

    private const val STRANGE = "This chapter was never sealed"
    private const val FIRST = 1
    private const val NONE = 0
}
