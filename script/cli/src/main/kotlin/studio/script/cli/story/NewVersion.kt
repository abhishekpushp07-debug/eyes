package studio.script.cli.story

import studio.kernel.SourceRef
import studio.script.cli.Diff
import studio.script.cli.DiffKind
import studio.script.compiler.Compilation
import studio.script.compiler.Compiler
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.lettersApart
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import java.util.BitSet
import kotlin.math.max

/**
 * One chapter that takes the place of another. A line that only moved is the same line. A line that was written anew is not,
 * and whatever is bound to it has to be looked at by somebody.
 */
internal class NewVersion(
    val name: String,
    private val before: List<String>,
    private val after: List<String>,
) {
    /** Blanks at the end of a line are nothing that anybody wrote. */
    private val stayed = Stayed(before.map(String::trimEnd), after.map(String::trimEnd))

    /** Lines of the last version that are not in this one, and the other way round. Counted from 1. */
    val gone: List<Int> = before.indices.filterNot { stayed.old[it] }.map { it.inc() }
    val fresh: List<Int> = after.indices.filterNot { stayed.new[it] }.map { it.inc() }

    /** What becomes of a player who is in the middle of this chapter. Unknown until both versions are compiled. */
    var saves: DiffKind? = null

    /**
     * What is bound to a line that is gone, for the block of [binding] that begins at line [from], by those of its [rows]. The
     * question stands on the nearest line there is now and names the old one beside it. Null when they speak of no line that is gone.
     */
    fun lost(
        binding: List<String>,
        from: Int,
        rows: (String) -> Boolean = { true },
    ): Doubt? {
        val block = binding.drop(from.dec())
        val end = block.drop(ONE).indexOfFirst { it.isBlank() || it.startsWith("[[") }
        val old =
            block
                .take(if (end < NONE) block.size else end.inc())
                .filter(rows)
                .flatMap(::words)
                .firstNotNullOfOrNull { word -> gone.find { word in before[it.dec()] } } ?: return null
        return Doubt(LOST, SourceRef(name, nearest(old)), SourceRef(name, old))
    }

    /**
     * What went over to another line without a fault: the first words of a row in this [binding] stood on a line that is gone, and
     * now they stand on a new one that goes on quite differently.
     */
    fun slipped(binding: List<String>): List<Doubt> =
        binding.filter(::points).mapNotNull { row ->
            val word = words(row).firstOrNull { word -> before.any { word in it } } ?: return@mapNotNull null
            val old = before.indices.filter { word in before[it] }.map { it.inc() }
            val new = fresh.firstOrNull { word in after[it.dec()] }
            if (new == null || !gone.containsAll(old)) return@mapNotNull null
            val (was, now) = listOf(before[old.first().dec()], after[new.dec()]).map { it.from(word) }
            Doubt(SLIPPED, SourceRef(name, new), SourceRef(name, old.first())).takeIf { far(was, now) }
        }

    /** What is said from [word] on. The answer to an option is not what the option is. */
    private fun String.from(word: String) = substring(indexOf(word)).substringBefore(REPLY)

    /** Everything in quotes and in brackets, the longest first: `"message(mira, 23.12, \"The gate\")"` holds three of them. */
    private fun words(row: String): List<String> {
        val plain = row.substringAfter('=').replace("\\\"", "\"")
        return (quoted + inBrackets)
            .flatMap { it.findAll(plain) }
            .map { it.groupValues.last() }
            .filter {
                it.length >
                    ONE
            }.sortedByDescending { it.length }
    }

    /** The new line that needs the fewest letters to be the old one. Where nothing is new, the line that stands there now. */
    private fun nearest(old: Int): Int {
        val text = before[old.dec()]
        val alike = fresh.minByOrNull { lettersApart(text, after[it.dec()]) }
        val lost = alike == null || far(text, after[alike.dec()])
        return if (lost) stayed.placeOf(old.dec()).coerceAtMost(after.lastIndex).inc() else alike
    }

    private fun far(
        one: String,
        other: String,
    ) = lettersApart(one, other) > max(one.length, other.length) / HALF

    companion object {
        const val LOST = "STORY_BINDING_LOST"
        const val SLIPPED = "STORY_BINDING_SLIPPED"
        private const val REPLY = "=>"
        private const val ONE = 1
        private const val NONE = 0
        private const val HALF = 2
        private val quoted = listOf(Regex("""'([^']+)'"""), Regex(""""(.+)""""), Regex(""""([^"]+)""""))
        private val inBrackets = Regex("""\(([^()",]+)\)""")
        private val place = Regex("""^\s*(at|anchor)\s*=|message\(|\banchor\s*=""")

        /** Whether this [row] of a binding names a line of a chapter, and not a kind, a name or a colour. */
        fun points(row: String): Boolean = place.containsMatchIn(row)
    }
}

/** Which lines of two texts are the same ones: the longest row of lines that both have in the same order. */
private class Stayed(
    private val before: List<String>,
    private val after: List<String>,
) {
    val old = BitSet(before.size)
    val new = BitSet(after.size)
    private val head = before.zip(after).takeWhile { (a, b) -> a == b }.size
    private val tail =
        before
            .drop(head)
            .asReversed()
            .zip(after.drop(head).asReversed())
            .takeWhile { (a, b) ->
                a == b
            }.size

    init {
        old.set(START, head)
        new.set(START, head)
        old.set(before.size - tail, before.size)
        new.set(after.size - tail, after.size)
        walk(table())
    }

    /** How many lines two rests of the texts have in common, by the lines at which the rests begin. */
    private fun table(): Array<IntArray> {
        val rows = before.size - tail - head
        val columns = after.size - tail - head
        val common = Array(rows.inc()) { IntArray(columns.inc()) }
        for (i in rows.dec() downTo START) {
            for (j in columns.dec() downTo START) {
                val same = before[head + i] == after[head + j]
                common[i][j] = if (same) common[i.inc()][j.inc()].inc() else max(common[i.inc()][j], common[i][j.inc()])
            }
        }
        return common
    }

    private fun walk(common: Array<IntArray>) {
        var i = START
        var j = START
        while (i < common.lastIndex && j < common.first().lastIndex) {
            when {
                before[head + i] == after[head + j] -> {
                    old.set(head + i++)
                    new.set(head + j++)
                }

                common[i.inc()][j] >= common[i][j.inc()] -> {
                    i++
                }

                else -> {
                    j++
                }
            }
        }
    }

    /** Where a line that is gone would stand now: behind the last one before it that stayed. */
    fun placeOf(line: Int): Int {
        val kept = old.get(START, line).cardinality()
        var place = START
        repeat(kept) { place = new.nextSetBit(place).inc() }
        return place
    }

    private companion object {
        const val START = 0
    }
}

/** What a save in the middle of chapter [number] does with the new version. */
internal fun saveEffect(
    old: TitleSource,
    new: TitleSource,
    compiled: Compilation,
    number: Int,
): DiffKind {
    val before = old.packs(Compiler.compile(old))
    val after = new.packs(compiled)
    return Diff.compare(before[number], after[number], before.filterKeys { it > number }.values)
}

private fun TitleSource.packs(compiled: Compilation): Map<Int, EpisodePack> {
    val season = manifest.seasons.last()
    return season.episodes
        .zip(compiled.packs.takeLast(season.episodes.size))
        .mapNotNull { (episode, bytes) ->
            val expected = PackExpectation(manifest.id, season.id, episode.number, cast)
            PackReader.read(bytes, expected).getOrNull()?.let { episode.number to it }
        }.toMap()
}
