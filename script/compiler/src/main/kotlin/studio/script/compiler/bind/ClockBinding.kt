package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.parse.OptionResult
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

internal class CheckedChoice(
    val choice: InteractionBinding,
    val targets: Map<Int, List<Target>>,
)

/** Keep disclosure metadata separate from the individual options and their outcomes. */
internal class ClockBinding(
    private val anchors: Anchors,
    private val documents: List<DocBinding>,
) {
    fun resolve(
        choice: InteractionBinding,
        parser: TargetBinding,
    ): Outcome<CheckedChoice> {
        val block = choice.block
        val raw = block["artifact"] ?: return parser.resolve(choice).map { CheckedChoice(choice, it) }
        if (choice.present != Presentation.TOOL || block["tool"] != CLOCK) {
            return Outcome.Err(listOf(invalid(block.ref, "An artifact requires a clock tool presentation")))
        }
        val artifact = artifact(raw.trim()) ?: return outside(block)
        val parsed = parser.resolve(choice)
        if (parsed is Outcome.Err) {
            if (parsed.problems.any { it.code == ProblemCode.BIND_TARGET_SHARED }) return parsed
            return outside(block)
        }
        val targets = checkNotNull(parsed.getOrNull())
        val explicit = targets.values.flatten()
        // Whichever of two he points at, a wrong answer is wrong, and he hears the same of both.
        val counted = targets.filterKeys { choice.item.options[it].result != OptionResult.WRONG }.values.flatten()
        val twice = counted.firstNotNullOfOrNull(artifact::standsTwice)
        if (twice != null) {
            return Outcome.Err(listOf(invalid(block.ref, twice, ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT)))
        }
        if (!explicit.all(artifact::contains)) return outside(block)
        val fields =
            block.data +
                mapOf(
                    "artifact" to JsonPrimitive(artifact.reference),
                    "clockDeduction" to JsonPrimitive(explicit.isEmpty()),
                    "clockRows" to JsonPrimitive(explicit.any { it !is Target.Time }),
                    "clockIntervals" to JsonPrimitive(explicit.any { it is Target.Time }),
                )
        val bound = choice.copy(block = BindingBlock(JsonObject(fields), block.ref))
        // A list-only option must stay selectable even if the original option also grants a pin.
        val complete =
            choice.item.options.indices.associateWith { index ->
                targets[index].orEmpty().ifEmpty { listOf(Target.Pick(index)) }
            }
        return Outcome.Ok(CheckedChoice(bound, complete))
    }

    private fun outside(block: BindingBlock): Outcome.Err {
        val code = ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT
        return Outcome.Err(listOf(invalid(block.ref, "Check the clock artifact, its rows and time span", code)))
    }

    private fun artifact(raw: String): ClockArtifact? {
        val match = REFERENCE.matchEntire(raw) ?: return null
        val (kind, argument) = match.destructured
        val id = argument.trim()
        return when (kind) {
            "info" -> info(id)
            "pins" -> pins(id)
            else -> file(kind, id)
        }
    }

    private fun info(id: String): ClockArtifact? {
        val thread = ThreadId.of(id).getOrNull() ?: return null
        val doc = documents.singleOrNull { it.kind == "info" && it.id == id } ?: return null
        val layout = doc.info ?: return null
        val rows = InfoPages.rows(doc.block)
        val stamps = listOf(layout.created) + layout.members.flatMap { listOf(it.added, it.removed) }
        val times = stamps.filterNot { it.dated }.map { it.at }
        return ClockArtifact("info($id)", times) { target ->
            target is InfoTarget && target.thread == thread && target.row in rows
        }
    }

    private fun pins(argument: String): ClockArtifact? {
        val ids = argument.split(',').map { PinId.of(it.trim()).getOrNull() ?: return null }
        val unique = ids.toSet()
        val known = anchors.tree.pins.pins.keys
        if (unique.size != ids.size || !known.containsAll(unique)) return null
        val reference = ids.joinToString(",", "pins(", ")") { it.value }
        return ClockArtifact(reference) { it is Target.Pin && it.id in unique }
    }

    private fun file(
        kind: String,
        id: String,
    ): ClockArtifact? {
        val asset = AssetId.of(id).getOrNull() ?: return null
        val entry = anchors.directory?.byId?.get(asset) ?: return null
        if (entry.link.key != kind) return null
        val doc = documents.singleOrNull { it.kind == kind && it.id == entry.link.value } ?: return null
        if (kind == "doc") return document(asset, doc.block)
        val clocks =
            doc.block
                .children(
                    "rows",
                ).map { StoryClock.parse(it["time"].orEmpty()).getOrNull() ?: return null }
        val times = clocks.from(entry.details.date)
        return ClockArtifact("log($id)", times, rows = true) { target ->
            target is LogRowTarget && target.file == asset && target.number in FIRST..times.size
        }
    }

    private fun document(
        asset: AssetId,
        block: BindingBlock,
    ): ClockArtifact? {
        val pages = block.strings("pages")
        if (pages.all(String::isBlank)) return null
        val lines = pages.sumOf { it.lineSequence().count() }
        return ClockArtifact("doc(${asset.value})") { target ->
            target is Target.Line && target.file == asset && target.number in FIRST..lines
        }
    }

    private companion object {
        const val FIRST = 1
        const val CLOCK = "clock"
        val REFERENCE = Regex("""(info|pins|log|doc)\(([^()]+)\)""")
    }
}

/** A row holds no date. An hour that runs back is the next day, as on the page itself. */
private fun List<StoryClock>.from(date: StoryDate): List<StoryInstant> =
    drop(ONE).runningFold(StoryInstant(date, firstOrNull() ?: return emptyList())) { last, clock ->
        StoryInstant(last.date, clock).let { if (it < last) it + DAY else it }
    }

private class ClockArtifact(
    val reference: String,
    private val timestamps: List<StoryInstant> = emptyList(),
    /** Whether the times stand under each other, as in a register. */
    private val rows: Boolean = false,
    private val acceptsRow: (Target) -> Boolean,
) {
    /** Two rows under each other and less than a day apart are clear. Any other pair is clear only if the whole page is. */
    fun contains(target: Target): Boolean {
        if (target !is Target.Time) return acceptsRow(target)
        val first = timestamps.minOrNull() ?: return false
        val last = timestamps.maxOrNull() ?: return false
        val neighbours = timestamps.zipWithNext().filter { (from, to) -> to - from in ONE until DAY }
        if (rows && neighbours.any { it.matches(target) }) return true
        if (last - first >= DAY) return false
        val from = timestamps.firstOrNull { it.clock == target.from } ?: return false
        val to = timestamps.firstOrNull { it.clock == target.to } ?: return false
        return from < to
    }

    /** Hours name no night. On a book of two nights he could point at the wrong one and hear that he has found it. */
    fun standsTwice(target: Target): String? {
        if (!rows || target !is Target.Time) return null
        val places = timestamps.zipWithNext().withIndex().filter { (_, two) -> two.matches(target) }
        if (places.size <= ONE) return null
        val where = places.joinToString(" and ") { "rows ${it.index + ONE} to ${it.index + PAIR}" }
        return "time(${target.from},${target.to}) stands on $reference more than once: $where. The player points at " +
            "hours and names no night, so the wrong one would be right too. Ask for hours that stand there once"
    }
}

private fun Pair<StoryInstant, StoryInstant>.matches(target: Target.Time): Boolean =
    first.clock == target.from && second.clock == target.to

private const val ONE = 1
private const val PAIR = 2
private const val DAY = 1_440L
