package studio.script.compiler.report

import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.check.privateRows
import studio.script.compiler.check.privateString
import studio.script.compiler.emit.SpoilerScan
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** One pin of a season as its chapters have it. */
@Suppress("LongParameterList")
public class Clue internal constructor(
    public val pin: PinId,
    /** The line that gives it, or null when none does. */
    public val found: SourceRef?,
    /** The questions it is a right answer to. */
    public val needed: List<SourceRef>,
    /** The answers that ask for it while no line has given it yet. */
    public val early: List<SourceRef>,
    internal val claims: String,
    internal val truth: String,
) {
    /** Something only the writer can say. */
    public val open: Boolean get() = found == null || early.isNotEmpty()

    /** Its truth is so short that nobody would notice it in a pack. */
    public val unwatched: Boolean get() = truth.isNotBlank() && !SpoilerScan.watches(truth)
}

/**
 * The clue ledger: what every pin claims, where it is found and what it is needed for. The writer may keep what is really true
 * beside it, in the rows of clues.toml that name a `pin`. That is for this page alone and goes into no pack.
 */
public object Clues {
    private const val FILE = "clues.toml"

    public fun of(
        source: TitleSource,
        seasons: List<SeasonTree>,
    ): List<Clue> {
        val truths = truths(source.titleDir.resolve(FILE))
        val clues = seasons.flatMap { it.clues(truths) }
        // A truth about a pin that is in no chapter is a question too.
        val lost = truths - clues.map { it.pin }.toSet()
        return clues + lost.map { (pin, truth) -> Clue(pin, null, emptyList(), emptyList(), "", truth) }
    }

    private fun SeasonTree.clues(truths: Map<PinId, String>): List<Clue> {
        val given = pins.pins
        val asks = asks().groupBy { it.pin }
        return (given.keys + asks.keys).sortedBy { it.value }.map { pin ->
            val record = given[pin]
            val found = record?.let { Place(it.episode, it.pin.ref) }
            val asked = asks[pin].orEmpty()
            Clue(
                pin,
                found?.ref,
                asked.filter { it.right }.map { it.question }.distinct(),
                asked.filter { found == null || it.at < found }.map { it.at.ref }.distinct(),
                record?.pin?.run { "$title: $description" }.orEmpty(),
                truths[pin].orEmpty(),
            )
        }
    }

    /** Without [words] the page holds pins, lines and counts and no sentence of the story, so it can be passed on. */
    public fun markdown(
        clues: List<Clue>,
        words: Boolean = false,
    ): String =
        buildString {
            val open = clues.filter { it.open }
            appendLine("# The clue ledger").appendLine()
            appendLine("Pins: ${clues.size}. Questions for the writer: ${open.size}.").appendLine()
            open.forEach { appendLine("- ${it.asks()}") }
            if (open.isNotEmpty()) appendLine()
            val short = clues.filter { it.unwatched }.joinToString { it.pin.value }
            if (short.isNotEmpty()) {
                appendLine(
                    "Too short to be watched, so keep it out of the chapters yourself: the truth about $short.",
                ).appendLine()
            }
            val more = if (words) listOf("What it claims", "What is true") else emptyList()
            row(listOf("Pin", "Found", "Needed for") + more)
            row(List(HEADS + more.size) { "---" })
            for (clue in clues) {
                val needed = clue.needed.places().ifEmpty { "nothing yet" }
                val told = if (words) listOf(clue.claims, clue.truth) else emptyList()
                row(listOf(clue.pin.value, listOfNotNull(clue.found).places(), needed) + told)
            }
        }

    public fun write(
        source: TitleSource,
        seasons: List<SeasonTree>,
        directory: Path,
        words: Boolean = false,
    ): List<Clue> {
        val clues = of(source, seasons)
        Files.createDirectories(directory)
        Files.writeString(directory.resolve("clues.md"), markdown(clues, words))
        return clues
    }

    private fun Clue.asks(): String {
        val answers = if (early.isEmpty()) "" else " The answer at ${early.places()} asks for it."
        return when (found) {
            null -> "No line gives ${pin.value}.$answers Which line gives it?"
            else -> "${pin.value} is given at ${listOf(found).places()}.$answers Can the player have it by then?"
        }
    }

    private fun List<SourceRef>.places() = joinToString("; ") { "${it.file.substringAfterLast('/')}, line ${it.line}" }

    private fun StringBuilder.row(cells: List<String>) {
        appendLine(cells.joinToString(" | ", "| ", " |") { it.trim().replace(BREAK, " ").replace("|", "\\|") })
    }

    private fun truths(file: Path): Map<PinId, String> {
        if (!Files.exists(file)) return emptyMap()
        val rows = privateRows(file, "clues") ?: throw IOException("$FILE cannot be read")
        return rows
            .mapNotNull { row -> row.privateString("pin")?.let { PinId(it) to row.privateString("truth").orEmpty() } }
            .toMap()
    }

    private const val HEADS = 3
    private val BREAK = Regex("""\s*\R\s*""")
}

private class Place(
    val episode: Int,
    val ref: SourceRef,
) : Comparable<Place> {
    override fun compareTo(other: Place) = compareValuesBy(this, other, { it.episode }, { it.ref.line })
}

private class Ask(
    val pin: PinId,
    val question: SourceRef,
    val at: Place,
    val right: Boolean,
)

/** Every answer that wants a pin, by its own words or by its binding. */
private fun SeasonTree.asks(): List<Ask> =
    episodes.flatMap { episode ->
        val bound = episode.bindings.overrides.targets
        episode.ast?.items.orEmpty().filterIsInstance<Item.Choice>().flatMap { question ->
            question.options.flatMap { option ->
                (option.pins + bound[option.ref].orEmpty().flatMap { it.pins() }).distinct().map {
                    Ask(it, question.ref, Place(episode.number, option.ref), option.result == OptionResult.RIGHT)
                }
            }
        }
    }

private fun Target.pins(): List<PinId> = if (this is Target.Pin) listOf(id) else parts().flatMap { it.pins() }
