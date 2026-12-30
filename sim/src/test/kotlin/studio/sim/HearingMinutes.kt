package studio.sim

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.RevealedWorld
import studio.engine.paper.WrittenPaper
import studio.engine.vm.Input
import studio.engine.vm.declared
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.option

/** One line as a second clerk has taken it down, who knows nothing of the first. */
internal data class Minute(
    val by: ContactId?,
    val text: String,
    val mark: String? = null,
    val called: String? = null,
    val struck: Boolean = false,
) {
    constructor(line: WrittenPaper.Line) : this(line.by, line.text, line.mark, line.called, line.struck)
}

/** What has to stand on the record of a road, from the rows of the room and the answers alone. */
internal class HearingMinutes(
    private val pack: EpisodePack,
    private val sitting: Sitting,
    /** How the script calls everybody who has a seat. */
    private val names: Map<String, ContactId>,
    private val paper: (Target) -> String,
) {
    private val player = sitting.seats.first { it.side == Sitting.Side.OURS }
    private val others = sitting.seats.filter { it.side == Sitting.Side.THEIRS || it.side == Sitting.Side.WITNESS }
    private val spoken = Regex("""^(${names.keys.joinToString("|")}): "([^"]*)"""")
    private val moves = sitting.moves.associateBy { move -> (pack.ops[move.at.pc] as Op.Ask).interaction }

    /** The rows of the room from the first line of the sitting to the last one before it is over. */
    fun rows(world: World): List<Item.Narration> {
        val rows = RevealedWorld(world, world.seq).items(OpContext.InScene).filterIsInstance<Item.Narration>()
        val (from, until) = listOf(sitting.from, sitting.until).map { (pack.ops[it.pc] as Op.Narrate).beats }
        return rows.dropWhile { it.beats != from }.takeWhile { it.beats != until }
    }

    /** Between an answer and the next question the other side lays down its paper after everything that is said. */
    fun of(road: Road): List<Minute> {
        val lines = mutableListOf<Minute>()
        val numbers = mutableMapOf<String, MutableList<Target>>()
        val heard = rows(road.step.world)
        val places = road.given.map { it.seq }
        lines += heard.filter { it.seq <= places.first() }.flatMap(::said)
        for ((index, given) in road.given.withIndex()) {
            val next = places.getOrNull(index.inc()) ?: heard.last().seq
            val move = moves.getValue(given.ask)
            val answer = { words: String -> pack.interactions[given.ask].option(words) == given.option }
            if (move.strikes.any(answer)) {
                val last = lines.indexOfLast { line -> line.mark == null && others.any { it.who == line.by } }
                lines[last] = lines[last].copy(struck = true)
            }
            lines += done(given, lines, numbers)
            lines += heard.filter { it.seq in given.seq.inc()..next }.flatMap(::said)
            for (reply in move.answers.filter { answer(it.option) }) {
                val side =
                    sitting.seats
                        .first { it.who == reply.by }
                        .mark
                        .orEmpty()
                lines += Minute(reply.by, paper(reply.item), numbers.number(side, reply.item))
            }
        }
        return lines
    }

    private fun said(row: Item.Narration): List<Minute> =
        row.beats.mapNotNull { spoken.find(it)?.destructured }.map { (name, words) ->
            Minute(names.getValue(name), words, called = name)
        }

    /** Each side counts for itself, and a paper keeps its number. */
    private fun MutableMap<String, MutableList<Target>>.number(
        side: String,
        item: Target,
    ): String {
        val laid = getOrPut(side, ::mutableListOf)
        val whole = (item as? Target.Line)?.let { Target.File(it.file) } ?: item
        if (whole !in laid) laid += whole
        return side + laid.indexOf(whole).inc()
    }

    private fun done(
        given: Given,
        before: List<Minute>,
        numbers: MutableMap<String, MutableList<Target>>,
    ): Minute {
        val move = moves.getValue(given.ask)
        val question = pack.interactions[given.ask]
        val against = laid(given) as? Target.Against
        if (move.kind == Sitting.MoveKind.OBJECTION) {
            val let = move.strikes.none { question.option(it) == given.option }
            return Minute(player.who, if (let) "No objection" else "Objection", "")
        }
        if (against == null) {
            val silent = move.silent.any { question.option(it) == given.option }
            return Minute(player.who, if (silent) "No answer" else question.options[given.option].label, "")
        }
        val items = (against.target as? SetOf)?.items?.toList() ?: listOf(against.target)
        val mark = items.joinToString(" + ") { numbers.number(player.mark.orEmpty(), it) }
        val line = before.last { it.mark == null && quote(given.ask, against) in it.text }.text
        return Minute(player.who, items.joinToString("; ", transform = paper) + " · put to “$line”", mark)
    }

    /** What he laid down. From the list of answers it is the first thing that the option takes. */
    private fun laid(given: Given): Target? =
        when (val input = given.input) {
            is Input.Submit -> {
                (input.target as? Target.Pick)?.let(pack.interactions[given.ask]::declared)
                    ?: input.target
            }

            else -> {
                pack.interactions[given.ask]
                    .options[given.option]
                    .targets
                    .firstOrNull()
            }
        }

    private fun quote(
        ask: Int,
        against: Target.Against,
    ): String {
        val place = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == ask }
        val claims = pack.direction.getValue("choice.$place")["claim"] as JsonArray
        val claim = claims.map { it as JsonObject }.first { (it["id"] as JsonPrimitive).content == against.claim.value }
        return (claim["from"] as JsonPrimitive).content.substringAfter('"').substringBeforeLast('"')
    }
}
