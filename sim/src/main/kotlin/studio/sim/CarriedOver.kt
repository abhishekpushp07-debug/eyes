package studio.sim

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable

/** What becomes of something that an episode wrote down, once its evening is over. */
public enum class Fate {
    /** A later evening of the round asks for it. */
    READ,

    /** Only an evening after the round does. */
    AFTER,

    /** On every road it is written once more before anybody asks for it, so the first time made no difference. */
    OVERWRITTEN,
    NEVER,
}

public enum class Kept { FLAG, PIN, METER }

/** Something that stays when the evening ends, and where it was written first in this [episode], counted from the first. */
public data class Carried(
    val kind: Kept,
    val name: String,
    val episode: Int,
    val line: Int,
)

/** [read] is the first later episode that asks for [what]. */
public data class CarriedFate(
    val what: Carried,
    val fate: Fate,
    val read: Int? = null,
)

/**
 * A question with several ways on, and no later evening of the round knows which of them was taken. [today] says that its
 * own evening does. Some choices are meant to be small, so this is a list for the writer and no mistake.
 */
public data class SmallChoice(
    val episode: Int,
    val line: Int,
    val fate: Fate,
    val today: Boolean,
)

public data class CarriedOver(
    val through: Int,
    val small: List<SmallChoice>,
    val all: List<CarriedFate>,
)

/** Reads the packs and plays nothing. The [episodes] are those of the whole title, because the later ones may ask for much. */
internal fun carriedOver(
    title: TitlePack,
    episodes: List<LoweredEpisode>,
    through: Int,
): CarriedOver {
    val evenings = episodes.mapIndexed { at, episode -> EveningNotes(at.inc(), episode) }
    val season = SeasonNotes(title, evenings)
    val round = evenings.take(through)
    return CarriedOver(
        through,
        round.flatMap { evening -> evening.asked.mapNotNull { season.small(evening, it, through) } },
        round.flatMap { evening -> evening.first().map { season.fate(it, through) } },
    )
}

/** One place that writes something down. */
private class Note(
    val what: Carried,
    val pc: Int,
    /** Nobody gets past this place without writing it. */
    val always: Boolean,
)

/** A question that can be settled in more than one way, with what each way writes down. */
private class Asked(
    val pc: Int,
    val interaction: Int,
    val ways: List<Set<String>>,
) {
    /** What everybody has afterwards says nothing about the way he took. */
    val telling: Set<String> get() = ways.flatten().toSet() - ways.reduce(Set<String>::intersect)
}

private class EveningNotes(
    val number: Int,
    private val episode: LoweredEpisode,
) {
    private val pack: EpisodePack = episode.pack
    val season = pack.header.season
    val notes: List<Note> = pack.ops.indices.flatMap(::notes)
    val asked: List<Asked> = pack.ops.indices.mapNotNull(::asked)

    /** Where each name is asked for: at an operation, or beside them in a table. */
    private val reads: Map<Int, Set<String>> =
        pack.ops.indices
            .associateWith { pack.ops[it].reads() }
            .filterValues { it.isNotEmpty() }
    private val beside: Set<String> =
        (pack.tables.values + pack.direction.values + Json.encodeToJsonElement(pages, pack.infoPages))
            .flatMap { it.names() }
            .toSet()

    fun line(pc: Int): Int = episode.sources.refs[pc].line

    fun first(): List<Carried> = notes.map { it.what }.distinctBy { it.kind to it.name }

    fun reads(
        name: String,
        after: Int = BEFORE,
    ): Boolean = name in beside || reads.any { (pc, names) -> pc > after && name in names }

    private fun Op.reads(): Set<String> =
        when (this) {
            is Op.JumpUnless -> {
                expr.flags.map { it.value }.toSet()
            }

            is Op.Ask -> {
                pack.interactions[interaction]
                    .options
                    .flatMap { it.reads() }
                    .toSet()
            }

            else -> {
                emptySet()
            }
        }

    private fun OptionDef.reads(): List<String> =
        pins.map { it.value } + Json.encodeToJsonElement(things, targets).names()

    private fun notes(pc: Int): List<Note> {
        val open = pack.ops.take(pc).none { it.leaps() > pc }
        return when (val op = pack.ops[pc]) {
            is Op.Grant -> {
                listOf(Note(Carried(Kept.PIN, op.pin.value, number, line(pc)), pc, open))
            }

            is Op.Ask -> {
                val question = pack.interactions[op.interaction]
                val must = question.settling().map { way -> way.writes().map { it.second }.toSet() }
                question.options.flatMap { it.writes() }.distinct().map { (kind, name) ->
                    val always = open && question.resolve != Resolution.OPTIONAL && must.all { name in it }
                    Note(Carried(kind, name, number, line(pc)), pc, always && kind != Kept.METER)
                }
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun Op.leaps(): Int =
        when (this) {
            is Op.Jump -> to
            is Op.JumpUnless -> to
            else -> BEFORE
        }

    private fun asked(pc: Int): Asked? {
        val index = (pack.ops[pc] as? Op.Ask)?.interaction ?: return null
        val ways = pack.interactions[index].settling().map { way -> way.writes().map { it.second }.toSet() }
        return Asked(pc, index, ways).takeIf { ways.size > ONE_WAY }
    }

    private companion object {
        const val BEFORE = -1
        const val ONE_WAY = 1
        val things = ListSerializer(Target.serializer())
        val pages = ListSerializer(InfoPage.serializer())
    }
}

private class SeasonNotes(
    title: TitlePack,
    private val evenings: List<EveningNotes>,
) {
    private val ending = EndingTable.TABLE.of(title)

    /** The phone itself and the tables of the title ask on every evening. */
    private val always: Set<String> =
        (title.tables - EndingTable.TABLE.name)
            .values
            .plus(Json.encodeToJsonElement(TitleManifest.serializer(), title.manifest))
            .flatMap { it.names() }
            .toSet()

    fun fate(
        what: Carried,
        through: Int,
    ): CarriedFate {
        val season = evenings[what.episode.dec()].season
        val later = evenings.drop(what.episode).filter { it.season == season }
        val read = later.firstOrNull { it.reads(what.name) || it.number.asks(what.name) }?.number
        val again =
            later
                .firstOrNull { evening ->
                    evening.notes.any { it.always && it.what.name == what.name }
                }?.number
        val fate =
            when {
                read == null -> Fate.NEVER
                again != null && again < read -> Fate.OVERWRITTEN
                read <= through -> Fate.READ
                else -> Fate.AFTER
            }
        return CarriedFate(what, fate, read)
    }

    private fun Int.asks(name: String): Boolean =
        name in always || (ending?.after == this && ending.flags.any { it.value == name })

    /** Nothing for a choice that a later evening of the round remembers. */
    fun small(
        evening: EveningNotes,
        asked: Asked,
        through: Int,
    ): SmallChoice? {
        val fates =
            evening.notes
                .filter { it.pc == asked.pc && it.what.name in asked.telling }
                .map { fate(it.what, through).fate } + listOfNotNull(chosen(evening.number, asked, through))
        val best = fates.minOrNull() ?: Fate.NEVER
        val today = asked.telling.any { evening.reads(it, after = asked.pc) }
        return SmallChoice(evening.number, evening.line(asked.pc), best, today).takeIf { best != Fate.READ }
    }

    /** An ending can ask for the answer itself, without any flag. */
    private fun chosen(
        episode: Int,
        asked: Asked,
        through: Int,
    ): Fate? {
        val table =
            ending?.takeIf {
                it.chose.any { way ->
                    way.episode == episode &&
                        way.interaction == asked.interaction
                }
            }
        return table?.let { if (it.after <= through) Fate.READ else Fate.AFTER }
    }
}

/** The answers after which a question is over. */
private fun InteractionDef.settling(): List<OptionDef> =
    options.filter { resolve == Resolution.COMMIT || it.result == ChoiceResult.RIGHT }

private fun OptionDef.writes(): List<Pair<Kept, String>> =
    flags.map { Kept.FLAG to it.value } +
        meters.map { Kept.METER to it.meter.value } +
        outcome.filterIsInstance<Op.Grant>().map { Kept.PIN to it.pin.value }

/** Every word of the data that can be a name, alone or in a condition. So a table of a later phase needs no line here. */
private fun JsonElement.names(): List<String> =
    when (this) {
        is JsonObject -> values.flatMap { it.names() }
        is JsonArray -> flatMap { it.names() }
        is JsonPrimitive -> if (isString) listOf(content) + conditions(content) else emptyList()
    }

private fun conditions(text: String): List<String> =
    FlagExpr
        .parse(text)
        .getOrNull()
        ?.flags
        ?.map { it.value }
        .orEmpty()
