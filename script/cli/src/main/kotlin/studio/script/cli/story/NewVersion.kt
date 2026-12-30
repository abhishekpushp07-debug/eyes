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
    private val stayed = Stayed(before, after)

    /** Lines of the last version that are not in this one, and the other way round. Counted from 1. */
    val gone: List<Int> = before.indices.filterNot { stayed.old[it] }.map { it.inc() }
    val fresh: List<Int> = after.indices.filterNot { stayed.new[it] }.map { it.inc() }

    /** What becomes of a player who is in the middle of this chapter. Unknown until both versions are compiled. */
    var saves: DiffKind? = null

    /**
     * What is bound to a line that is gone, for the block of [binding] that begins at line [from]. The question stands on the
     * nearest line there is now and names the old one beside it. Null when the block speaks of no line that is gone.
     */
    fun lost(
        binding: List<String>,
        from: Int,
    ): Doubt? {
        val block = binding.drop(from.dec())
        val end = block.drop(ONE).indexOfFirst { it.isBlank() || it.startsWith("[[") }
        val old =
            block
                .take(if (end < NONE) block.size else end.inc())
                .flatMap(::words)
                .firstNotNullOfOrNull { word -> gone.find { word in before[it.dec()] } } ?: return null
        return Doubt(LOST, SourceRef(name, nearest(old)), SourceRef(name, old))
    }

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
        val far =
            alike == null || lettersApart(text, after[alike.dec()]) > max(text.length, after[alike.dec()].length) / HALF
        return if (far) stayed.placeOf(old.dec()).coerceAtMost(after.lastIndex).inc() else alike
    }

    companion object {
        const val LOST = "STORY_BINDING_LOST"
        private const val ONE = 1
        private const val NONE = 0
        private const val HALF = 2
        private val quoted = listOf(Regex("""'([^']+)'"""), Regex(""""(.+)""""), Regex(""""([^"]+)""""))
        private val inBrackets = Regex("""\(([^()",]+)\)""")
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

/** What a save in the middle of chapter [name] does with the new version. */
internal fun saveEffect(
    old: TitleSource,
    new: TitleSource,
    compiled: Compilation,
    name: String,
): DiffKind {
    val before = old.packs(Compiler.compile(old))
    val after = new.packs(compiled)
    val number = name.filter(Char::isDigit).toInt()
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
